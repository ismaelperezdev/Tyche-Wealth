import type { HttpApiError } from "./HttpApiError";

const CSRF_URL = "/api/csrf";
const REFRESH_URL = "/api/auth/refresh";

interface ApiFetchOptions {
  authenticated?: boolean;
  csrf?: boolean;
}

interface CsrfToken {
  token: string;
  headerName: string;
}

let refreshInFlight: Promise<boolean> | null = null;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

async function isCurrentPasswordInvalid(response: Response): Promise<boolean> {
  try {
    const body: unknown = await response.clone().json();
    return (
      isRecord(body) &&
      (body.type === "USER_CURRENT_PASSWORD_INVALID" ||
        body.code === "USER_CURRENT_PASSWORD_INVALID" ||
        body.code === "TYCHE-202")
    );
  } catch {
    return false;
  }
}
export function toHttpApiError(status: number, body: unknown): HttpApiError {
  if (!isRecord(body)) return { status, body: {} };
  return {
    status,
    body: {
      code: typeof body.code === "string" ? body.code : undefined,
      type: typeof body.type === "string" ? body.type : undefined,
      description: typeof body.description === "string" ? body.description : undefined,
    },
  };
}

export function isAbortError(error: unknown, signal?: AbortSignal): boolean {
  return (
    signal?.aborted === true ||
    (error instanceof DOMException && error.name === "AbortError")
  );
}

function networkError(): HttpApiError {
  return {
    status: 0,
    body: { description: "Unable to connect. Check your connection and try again." },
  };
}

async function csrfToken(signal?: AbortSignal): Promise<CsrfToken> {
  let response: Response;
  try {
    response = await fetch(CSRF_URL, {
      credentials: "include",
      cache: "no-store",
      signal,
    });
  } catch (error: unknown) {
    if (isAbortError(error, signal)) throw error;
    throw networkError();
  }

  let payload: unknown;
  try {
    payload = await response.json();
  } catch {
    payload = undefined;
  }
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    !isRecord(payload) ||
    typeof payload.token !== "string" ||
    payload.token.trim().length === 0 ||
    typeof payload.headerName !== "string" ||
    payload.headerName.trim().length === 0
  ) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  return { token: payload.token, headerName: payload.headerName };
}

function isPublicAuthEndpoint(url: string): boolean {
  return /^\/api\/auth\/(?:login|register|forgot-password|reset-password|resend-verification|verify-registration|verify-login-device)(?:\/|$)/.test(
    url,
  );
}

async function performRefresh(): Promise<boolean> {
  try {
    const csrf = await csrfToken();
    const response = await fetch(REFRESH_URL, {
      method: "POST",
      credentials: "include",
      cache: "no-store",
      headers: { [csrf.headerName]: csrf.token },
    });
    return response.status === 200;
  } catch (error: unknown) {
    if (isAbortError(error)) throw error;
    return false;
  }
}

function abortError(): DOMException {
  return new DOMException("The operation was aborted.", "AbortError");
}

function throwIfAborted(signal?: AbortSignal): void {
  if (signal?.aborted) throw abortError();
}

function waitForRefresh(refresh: Promise<boolean>, signal?: AbortSignal): Promise<boolean> {
  if (!signal) return refresh;
  throwIfAborted(signal);

  return new Promise((resolve, reject) => {
    const cleanup = () => signal.removeEventListener("abort", onAbort);
    const onAbort = () => {
      cleanup();
      reject(abortError());
    };
    signal.addEventListener("abort", onAbort, { once: true });
    refresh.then(
      (refreshed) => {
        cleanup();
        if (signal.aborted) reject(abortError());
        else resolve(refreshed);
      },
      (error: unknown) => {
        cleanup();
        if (signal.aborted) reject(abortError());
        else reject(error);
      },
    );
  });
}

function refreshSession(): Promise<boolean> {
  if (!refreshInFlight) {
    refreshInFlight = performRefresh().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

async function fetchWithCredentials(
  url: string,
  init: RequestInit,
  csrf: boolean,
): Promise<Response> {
  const headers = new Headers(init.headers);
  if (csrf) {
    const token = await csrfToken(init.signal ?? undefined);
    headers.set(token.headerName, token.token);
  }
  try {
    return await fetch(url, {
      ...init,
      headers,
      credentials: "include",
      cache: init.cache ?? "no-store",
    });
  } catch (error: unknown) {
    if (isAbortError(error, init.signal ?? undefined)) throw error;
    throw networkError();
  }
}

export async function apiFetch(
  url: string,
  init: RequestInit = {},
  options: ApiFetchOptions = {},
): Promise<Response> {
  const authenticated = options.authenticated ?? !isPublicAuthEndpoint(url);
  const response = await fetchWithCredentials(url, init, options.csrf ?? false);
  if (response.status !== 401 || !authenticated || isPublicAuthEndpoint(url)) {
    return response;
  }

  const signal = init.signal ?? undefined;
  throwIfAborted(signal);
  if (await isCurrentPasswordInvalid(response)) {
    throwIfAborted(signal);
    return response;
  }
  throwIfAborted(signal);
  const refreshed = await waitForRefresh(refreshSession(), signal);
  throwIfAborted(signal);
  if (!refreshed) return response;
  return fetchWithCredentials(url, init, options.csrf ?? false);
}

export async function responsePayload(response: Response): Promise<unknown> {
  try {
    return await response.json();
  } catch {
    return undefined;
  }
}
