import type { HttpApiError } from "../../../shared/api/HttpApiError";

const REGISTER_URL = "/api/auth/register";
const RESEND_VERIFICATION_URL = "/api/auth/resend-verification";
const VERIFY_REGISTRATION_URL = "/api/auth/verify-registration";
const VERIFY_LOGIN_DEVICE_URL = "/api/auth/verify-login-device";
const LOGIN_URL = "/api/auth/login";

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  user: {
    id: number;
    email: string;
    username: string;
    createdAt: string;
  };
}

export interface RegisterRequest {
  email: string;
  username: string;
  password: string;
}

export interface VerificationTokenRequest {
  token: string;
}

export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
  confirmNewPassword: string;
}

export interface ForgotPasswordRequest {
  email: string;
}

export interface ResendVerificationEmailRequest {
  email: string;
}

// This is the public response DTO returned by the BFF after registration.
export interface RegisterResponse {
  id: number;
  email: string;
  username: string;
  createdAt: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isRegisterResponse(value: unknown): value is RegisterResponse {
  return (
    isRecord(value) &&
    typeof value.id === "number" &&
    typeof value.email === "string" &&
    typeof value.username === "string" &&
    typeof value.createdAt === "string"
  );
}

function toHttpApiError(status: number, body: unknown): HttpApiError {
  if (!isRecord(body)) return { status, body: {} };

  return {
    status,
    body: {
      code: typeof body.code === "string" ? body.code : undefined,
      type: typeof body.type === "string" ? body.type : undefined,
      description:
        typeof body.description === "string" ? body.description : undefined,
    },
  };
}

function isLoginResponse(value: unknown): value is LoginResponse {
  if (!isRecord(value) || !isRecord(value.user)) return false;
  const user = value.user;
  return (
    typeof user.id === "number" &&
    typeof user.email === "string" &&
    typeof user.username === "string" &&
    typeof user.createdAt === "string"
  );
}

function networkError(): HttpApiError {
  return {
    status: 0,
    body: { description: "Unable to connect. Check your connection and try again." },
  };
}

async function responsePayload(response: Response): Promise<unknown> {
  try {
    return await response.json();
  } catch {
    return undefined;
  }
}

async function getCsrfToken(): Promise<{ token: string; headerName: string }> {
  let response: Response;
  try {
    response = await fetch("/api/csrf", {
      credentials: "include",
      cache: "no-store",
    });
  } catch {
    throw networkError();
  }

  if (!response.ok) {
    throw toHttpApiError(response.status, await responsePayload(response));
  }

  const payload: unknown = await responsePayload(response);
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

async function postJson(url: string, body: unknown): Promise<Response> {
  const csrf = await getCsrfToken();
  try {
    return await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify(body),
      credentials: "include",
    });
  } catch {
    throw networkError();
  }
}

async function postVerificationToken(
  url: string,
  request: VerificationTokenRequest,
): Promise<void> {
  const response = await postJson(url, request);
  if (response.status === 204) return;
  const payload = await responsePayload(response);
  if (response.ok) throw { status: 502, body: {} } satisfies HttpApiError;
  throw toHttpApiError(response.status, payload);
}

export function verifyRegistration(request: VerificationTokenRequest): Promise<void> {
  return postVerificationToken(VERIFY_REGISTRATION_URL, request);
}

export function verifyLoginDevice(request: VerificationTokenRequest): Promise<void> {
  return postVerificationToken(VERIFY_LOGIN_DEVICE_URL, request);
}

export async function login(request: LoginRequest): Promise<LoginResponse> {
  const response = await postJson(LOGIN_URL, request);
  const payload = await responsePayload(response);

  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== 200 || !isLoginResponse(payload)) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }

  return {
    user: {
      id: payload.user.id,
      email: payload.user.email,
      username: payload.user.username,
      createdAt: payload.user.createdAt,
    },
  };
}

export async function requestPasswordReset(request: ForgotPasswordRequest): Promise<void> {
  const response = await postJson("/api/auth/forgot-password", request);
  if (response.status === 204) return;
  const payload = await responsePayload(response);
  if (response.ok) throw { status: 502, body: {} } satisfies HttpApiError;
  throw toHttpApiError(response.status, payload);
}

export async function resendVerificationEmail(
  request: ResendVerificationEmailRequest,
): Promise<void> {
  const response = await postJson(RESEND_VERIFICATION_URL, request);
  if (response.status === 204) return;
  const payload = await responsePayload(response);
  if (response.ok) throw { status: 502, body: {} } satisfies HttpApiError;
  throw toHttpApiError(response.status, payload);
}

export async function resetPassword(request: ResetPasswordRequest): Promise<void> {
  const response = await postJson("/api/auth/reset-password", request);

  if (response.status === 204) return;
  const payload = await responsePayload(response);

  if (response.ok) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  throw toHttpApiError(response.status, payload);
}

export async function registerAccount(
  request: RegisterRequest,
): Promise<RegisterResponse> {
  const response = await postJson(REGISTER_URL, request);

  const payload = await responsePayload(response);

  if (response.status !== 201) {
    if (response.ok) throw { status: 502, body: {} } satisfies HttpApiError;
    throw toHttpApiError(response.status, payload);
  }

  if (!isRegisterResponse(payload)) {
    // Don't pass unexpected response data to the UI.
    throw {
      status: 502,
      body: {},
    } satisfies HttpApiError;
  }

  return payload;
}
