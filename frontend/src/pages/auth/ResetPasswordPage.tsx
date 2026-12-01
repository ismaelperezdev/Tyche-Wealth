import { useLayoutEffect, useRef, useState, type FormEvent } from "react";
import { resetPassword } from "../../features/auth/api/authApi";
import AuthActionLayout from "../../features/auth/components/AuthActionLayout";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import ErrorDialog from "../../shared/ui/ErrorDialog";

type PageStatus = "idle" | "pending" | "success" | "failure";

function isHttpApiError(value: unknown): value is HttpApiError {
  return typeof value === "object" && value !== null && "status" in value &&
    typeof value.status === "number" && "body" in value &&
    typeof value.body === "object" && value.body !== null;
}

function passwordValidationMessage(password: string): string | null {
  if (password.length < 8) return "Use at least 8 characters.";
  if (
    !/[a-z]/.test(password) ||
    !/[A-Z]/.test(password) ||
    !/\d/.test(password) ||
    !/[^\w\s]/.test(password)
  ) {
    return "Include at least one lowercase letter, uppercase letter, number, and symbol.";
  }
  if (new TextEncoder().encode(password).length > 72) {
    return "Your password must be no more than 72 bytes when encoded as UTF-8.";
  }
  return null;
}

function removeQueryFromUrl() {
  window.history.replaceState(
    window.history.state,
    "",
    window.location.pathname + window.location.hash,
  );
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

export default function ResetPasswordPage() {
  const [token, setToken] = useState<string | null>(null);
  const memoryToken = useRef<string | null>(null);
  const pendingRef = useRef(false);
  const [status, setStatus] = useState<PageStatus>("idle");
  const [error, setError] = useState<HttpApiError | null>(null);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [confirmationError, setConfirmationError] = useState<string | null>(null);

  useLayoutEffect(() => {
    const tokenStorageKey = "tyche.auth.reset-password-token";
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
  }, []);

  function clearToken() {
    memoryToken.current = null;
    try {
      window.sessionStorage.removeItem("tyche.auth.reset-password-token");
    } catch {
      // Storage may be disabled; clearing the in-memory token is sufficient.
    }
    setToken(null);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!token || pendingRef.current) return;

    const formData = new FormData(event.currentTarget);
    const newPassword = String(formData.get("newPassword") ?? "");
    const confirmNewPassword = String(formData.get("confirmNewPassword") ?? "");
    const nextPasswordError = passwordValidationMessage(newPassword);
    const nextConfirmationError =
      newPassword === confirmNewPassword ? null : "Passwords do not match.";
    setPasswordError(nextPasswordError);
    setConfirmationError(nextConfirmationError);
    if (nextPasswordError || nextConfirmationError) return;

    pendingRef.current = true;
    setStatus("pending");
    setError(null);
    try {
      await resetPassword({ token, newPassword, confirmNewPassword });
      clearToken();
      setStatus("success");
    } catch (reason: unknown) {
      const requestError = isHttpApiError(reason) ? reason : { status: 0, body: {} };
      if (requestError.status === 401) {
        clearToken();
        setError(null);
      } else {
        setError(requestError);
      }
      setStatus("failure");
    } finally {
      pendingRef.current = false;
    }
  }

  const serverError = error !== null && error.status >= 500;
  const errorReference = [error?.body.type, error?.body.code].filter(Boolean).join(" · ");

  return (
    <>
      <ErrorDialog
        open={serverError}
        error={error}
        onContinue={() => setError(null)}
        actionLabel="I get it"
        dismissible
      />
      <AuthActionLayout
        title="Reset password"
        description="Choose a new password for your account."
      >
        <div className="auth-action-content">
          {status === "success" ? (
            <>
              <p className="auth-action-message" role="status" aria-live="polite">
                Your password has been reset. You can now sign in with your new password.
              </p>
              <a className="auth-action-button" href="/" style={{ display: "block", textAlign: "center", textDecoration: "none", paddingTop: 14 }}>
                Back to sign in
              </a>
            </>
          ) : !token ? (
            <p className="auth-action-error" role="alert">
              This link is missing a token or is invalid. Request a new reset link and try again.
            </p>
          ) : (
            <>
              <p>
                Use at least 8 characters, including a lowercase letter, uppercase letter,
                number, and symbol. Passwords are limited to 72 UTF-8 bytes.
              </p>
              {status === "failure" && (
                <div className="auth-action-error" role="alert">
                  <p>
                    {error && !serverError
                      ? error.body.description ??
                        (error.status === 0
                          ? "Unable to connect. Check your connection and try again."
                          : "Your password could not be reset. Check the details and try again.")
                      : "Your password could not be reset. Please try again."}
                  </p>
                  {errorReference && !serverError && (
                    <p className="auth-action-reference">{errorReference}</p>
                  )}
                </div>
              )}
              <form onSubmit={handleSubmit}>
                <label htmlFor="new-password">
                  New password
                  <input
                    id="new-password"
                    name="newPassword"
                    type="password"
                    autoComplete="new-password"
                    minLength={8}
                    required
                    aria-invalid={Boolean(passwordError)}
                    aria-describedby={passwordError ? "new-password-error" : undefined}
                    onChange={() => setPasswordError(null)}
                  />
                </label>
                {passwordError && (
                  <p className="auth-action-error" id="new-password-error" role="alert">
                    {passwordError}
                  </p>
                )}
                <label htmlFor="confirm-password">
                  Confirm new password
                  <input
                    id="confirm-password"
                    name="confirmNewPassword"
                    type="password"
                    autoComplete="new-password"
                    minLength={8}
                    required
                    aria-invalid={Boolean(confirmationError)}
                    aria-describedby={confirmationError ? "confirm-password-error" : undefined}
                    onChange={() => setConfirmationError(null)}
                  />
                </label>
                {confirmationError && (
                  <p className="auth-action-error" id="confirm-password-error" role="alert">
                    {confirmationError}
                  </p>
                )}
                <button className="auth-action-button" type="submit" disabled={status === "pending"}>
                  {status === "pending" ? "Resetting password…" : "Reset password"}
                </button>
              </form>
              <a className="auth-action-home" href="/">Back to sign in</a>
            </>
          )}
        </div>
      </AuthActionLayout>
    </>
  );
}
