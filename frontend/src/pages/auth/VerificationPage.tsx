import { useLayoutEffect, useRef, useState } from "react";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import ErrorDialog from "../../shared/ui/ErrorDialog";
import AuthActionLayout from "../../features/auth/components/AuthActionLayout";

interface VerificationPageProps {
  tokenStorageKey: string;
  title: string;
  description: string;
  successMessage: string;
  verify: (request: { token: string }) => Promise<void>;
}

function readExpiration(token: string): number | null {
  try {
    const payload = token.split(".")[1];
    if (!payload) return null;
    const base64 = payload.replace(/-/g, "+").replace(/_/g, "/");
    const claims: unknown = JSON.parse(window.atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, "=")));
    if (typeof claims !== "object" || claims === null || !("exp" in claims)) return null;
    return typeof claims.exp === "number" && Number.isFinite(claims.exp)
      ? claims.exp * 1000
      : null;
  } catch {
    return null;
  }
}

function removeQueryFromUrl() {
  window.history.replaceState(
    window.history.state,
    "",
    window.location.pathname + window.location.hash,
  );
}

function isHttpApiError(value: unknown): value is HttpApiError {
  return typeof value === "object" && value !== null && "status" in value &&
    typeof value.status === "number" && "body" in value &&
    typeof value.body === "object" && value.body !== null;
}

export default function VerificationPage({
  tokenStorageKey,
  title,
  description,
  successMessage,
  verify,
}: VerificationPageProps) {
  const [token, setToken] = useState<string | null>(null);
  const memoryToken = useRef<string | null>(null);
  const [pending, setPending] = useState(false);
  const [complete, setComplete] = useState(false);
  const [error, setError] = useState<HttpApiError | null>(null);

  useLayoutEffect(() => {
    const queryToken = new URLSearchParams(window.location.search).get("token")?.trim() || null;
    removeQueryFromUrl();

    let activeToken = queryToken;
    try {
      if (activeToken) {
        window.sessionStorage.setItem(tokenStorageKey, activeToken);
      } else {
        activeToken = window.sessionStorage.getItem(tokenStorageKey)?.trim() || null;
      }
    } catch {
      activeToken = activeToken || memoryToken.current;
    }
    memoryToken.current = activeToken;
    setToken(activeToken);

    if (!activeToken) return;
    const expiration = readExpiration(activeToken);
    if (expiration === null) return;
    let timeout: number;
    const clearAtExpiration = () => {
      const remaining = expiration - Date.now();
      if (remaining > 0) {
        timeout = window.setTimeout(clearAtExpiration, Math.min(remaining, 2_147_483_647));
        return;
      }
      memoryToken.current = null;
      try {
        window.sessionStorage.removeItem(tokenStorageKey);
      } catch {
        // The in-memory token is still cleared when storage is unavailable.
      }
      setToken(null);
    };
    clearAtExpiration();
    return () => window.clearTimeout(timeout);
  }, [tokenStorageKey]);

  function clearToken() {
    memoryToken.current = null;
    try {
      window.sessionStorage.removeItem(tokenStorageKey);
    } catch {
      // Storage may be disabled; clearing the in-memory token is sufficient.
    }
    setToken(null);
  }

  async function handleVerify() {
    if (!token || pending) return;
    setPending(true);
    setError(null);
    try {
      await verify({ token });
      clearToken();
      setComplete(true);
    } catch (reason: unknown) {
      const requestError = isHttpApiError(reason) ? reason : { status: 0, body: {} };
      if (requestError.status === 401) {
        clearToken();
        setError(null);
      } else {
        setError(requestError);
      }
    } finally {
      setPending(false);
    }
  }

  const serverError = error !== null && error.status >= 500;
  const contractDescription = error?.body.description ??
    (error?.status === 0
      ? "Unable to connect. Check your connection and try again."
      : "The verification could not be completed.");
  const reference = [error?.body.type, error?.body.code].filter(Boolean).join(" · ");

  return (
    <>
      <ErrorDialog
        open={serverError}
        error={error}
        onContinue={() => setError(null)}
        actionLabel="I get it"
        dismissible
      />
      <AuthActionLayout title={title} description={description}>
        <div className="auth-action-content">
          {complete ? (
            <p className="auth-action-message" role="status">{successMessage}</p>
          ) : !token ? (
            <p className="auth-action-error" role="alert">
              This link is missing a token or is invalid. Request a new link and try again.
            </p>
          ) : (
            <>
              <p>Continue only if you requested this action.</p>
              {error && !serverError && (
                <div className="auth-action-error" role="alert">
                  <p>{contractDescription}</p>
                  {reference && <p className="auth-action-reference">{reference}</p>}
                </div>
              )}
              <button
                className="auth-action-button"
                type="button"
                onClick={handleVerify}
                disabled={pending}
              >
                {pending ? "Checking…" : error ? "Try again" : "Confirm"}
              </button>
            </>
          )}
          <a className="auth-action-home" href="/">Back to sign in</a>
        </div>
      </AuthActionLayout>
    </>
  );
}
