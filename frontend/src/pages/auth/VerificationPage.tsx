import { useLayoutEffect, useRef, useState } from "react";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import ErrorDialog from "../../shared/ui/ErrorDialog";
import AuthActionLayout from "../../features/auth/components/AuthActionLayout";

interface VerificationPageProps {
  title: string;
  description: string;
  successMessage: string;
  verify: (request: { token: string }) => Promise<void>;
}

function readToken(): string | null {
  return new URLSearchParams(window.location.search).get("token")?.trim() || null;
}

function removeQueryFromUrl() {
  window.history.replaceState(null, "", window.location.pathname);
}

function isHttpApiError(value: unknown): value is HttpApiError {
  return typeof value === "object" && value !== null && "status" in value &&
    typeof value.status === "number" && "body" in value &&
    typeof value.body === "object" && value.body !== null;
}

export default function VerificationPage({
  title,
  description,
  successMessage,
  verify,
}: VerificationPageProps) {
  const tokenRef = useRef(readToken());
  const token = tokenRef.current;
  useLayoutEffect(removeQueryFromUrl, []);
  const [pending, setPending] = useState(false);
  const [complete, setComplete] = useState(false);
  const [error, setError] = useState<HttpApiError | null>(null);

  async function handleVerify() {
    if (!token || pending) return;
    setPending(true);
    setError(null);
    try {
      await verify({ token });
      setComplete(true);
    } catch (reason: unknown) {
      setError(isHttpApiError(reason) ? reason : { status: 0, body: {} });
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
