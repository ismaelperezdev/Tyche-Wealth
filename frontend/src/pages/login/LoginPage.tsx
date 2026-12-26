import { useRef, useState, type FormEvent } from "react";
import {
  login,
  registerAccount,
  requestPasswordReset,
  resendVerificationEmail,
  type LoginResponse,
} from "../../features/auth/api/authApi";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import ErrorDialog from "../../shared/ui/ErrorDialog";
import "./login.css";

type Panel = "login" | "register" | "recovery";

const panelTitle: Record<Panel, string> = {
  login: "Sign in",
  register: "Create account",
  recovery: "Reset password",
};

function isHttpApiError(value: unknown): value is HttpApiError {
  if (typeof value !== "object" || value === null || !("status" in value)) {
    return false;
  }

  const candidate = value as { status: unknown; body?: unknown };
  return (
    typeof candidate.status === "number" &&
    typeof candidate.body === "object" &&
    candidate.body !== null
  );
}

function LoginPage() {
  const [panel, setPanel] = useState<Panel>("login");
  const [formError, setFormError] = useState<HttpApiError | null>(null);
  const [isSigningIn, setIsSigningIn] = useState(false);
  const [signedInUser, setSignedInUser] = useState<LoginResponse["user"] | null>(null);
  const [isRegistering, setIsRegistering] = useState(false);
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null);
  const [isResendingVerification, setIsResendingVerification] = useState(false);
  const [verificationResendRequested, setVerificationResendRequested] = useState(false);
  const resendVerificationInFlight = useRef(false);
  const [isRequestingReset, setIsRequestingReset] = useState(false);
  const [recoveryRequested, setRecoveryRequested] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);

    const formData = new FormData(event.currentTarget);

    if (panel === "login") {
      const email = String(formData.get("email") ?? "");
      const password = String(formData.get("password") ?? "");
      setIsSigningIn(true);
      try {
        const response = await login({ email, password });
        setSignedInUser(response.user);
      } catch (error: unknown) {
        if (
          isHttpApiError(error) &&
          error.status === 403 &&
          error.body.type === "AUTH_LOGIN_DEVICE_VERIFICATION_REQUIRED"
        ) {
          setFormError({
            ...error,
            body: {
              ...error.body,
              description:
                "We sent a device verification link. Open it in the same browser profile where you started signing in. If it opens elsewhere, do not confirm it there; open the email link in the original browser. Then return here and sign in again.",
            },
          });
        } else {
          setFormError(isHttpApiError(error) ? error : { status: 0, body: {} });
        }
      } finally {
        setIsSigningIn(false);
      }
      return;
    }

    const email = String(formData.get("email") ?? "");

    if (panel === "recovery") {
      setIsRequestingReset(true);
      try {
        await requestPasswordReset({ email });
        setRecoveryRequested(true);
      } catch (error: unknown) {
        setFormError(
          isHttpApiError(error)
            ? error
            : { status: 0, body: {} },
        );
      } finally {
        setIsRequestingReset(false);
      }
      return;
    }

    const username = String(formData.get("username") ?? "");
    const password = String(formData.get("password") ?? "");

    setIsRegistering(true);
    try {
      const createdUser = await registerAccount({ email, username, password });
      setRegisteredEmail(createdUser.email);
    } catch (error: unknown) {
      setFormError(
        isHttpApiError(error)
          ? error
          : { status: 0, body: {} },
      );
    } finally {
      setIsRegistering(false);
    }
  }

  async function handleResendVerification() {
    if (registeredEmail === null || resendVerificationInFlight.current) return;

    resendVerificationInFlight.current = true;
    setIsResendingVerification(true);
    setFormError(null);
    try {
      await resendVerificationEmail({ email: registeredEmail });
      setVerificationResendRequested(true);
    } catch (error: unknown) {
      setFormError(
        isHttpApiError(error)
          ? error
          : { status: 0, body: {} },
      );
    } finally {
      resendVerificationInFlight.current = false;
      setIsResendingVerification(false);
    }
  }

  function returnToSignIn() {
    setRegisteredEmail(null);
    setPanel("login");
  }

  return (
    <main className="login-page">
      <ErrorDialog
        open={formError !== null}
        error={formError}
        onContinue={() => setFormError(null)}
        actionLabel="I get it"
        dismissible
      />
      <section className="access-column" aria-labelledby="form-title">
        <div className="login-brand">
          <img src="/tyche-wealth-logo.png" alt="" />
          <span>TYCHE <i aria-hidden="true">/</i> WEALTH</span>
        </div>
        <figure className="login-animation-frame">
          <img
            className="login-animation"
            src="https://media1.tenor.com/m/Z1fL8IWPJ8cAAAAC/money.gif"
            alt="Animated banknotes in motion"
            width="498"
            height="360"
            loading="lazy"
            decoding="async"
          />
        </figure>

        <div className="login-card">
          <div className="login-card-content">
            <header className="form-heading">
              <h1 className="form-title" id="form-title">{panelTitle[panel]}</h1>
            </header>

            {panel !== "recovery" && registeredEmail === null && (
              <div className="panel-switch" role="group" aria-label="Sign-in options">
                <button
                  type="button"
                  className={panel === "login" ? "selected" : ""}
                  aria-pressed={panel === "login"}
                  disabled={isSigningIn}
                  onClick={() => {
                    setSignedInUser(null);
                    setPanel("login");
                  }}
                >Sign in</button>
                <button
                  type="button"
                  className={panel === "register" ? "selected" : ""}
                  aria-pressed={panel === "register"}
                  disabled={isSigningIn}
                  onClick={() => {
                    setSignedInUser(null);
                    setPanel("register");
                  }}
                >Create account</button>
              </div>
            )}

            {signedInUser !== null ? (
              <div className="registration-success" role="status" aria-live="polite">
                <p>Welcome, {signedInUser.username}.</p>
                <p>Sign-in completed for this account. This confirms the request only; it does not track session changes in other tabs.</p>
              </div>
            ) : registeredEmail !== null ? (
              <div className="registration-success" role="status" aria-live="polite">
                <p>Your account has been created for {registeredEmail}.</p>
                <p>Check your inbox for the email verification link before signing in.</p>
                <button
                  className="back-link"
                  type="button"
                  onClick={handleResendVerification}
                  disabled={isResendingVerification}
                >
                  {isResendingVerification
                    ? "Sending…"
                    : "Resend verification email"}
                </button>
                {verificationResendRequested && (
                  <p role="status" aria-live="polite">
                    If your account still needs verification, a new link will be sent shortly.
                  </p>
                )}
                <button className="back-link" type="button" onClick={returnToSignIn}>
                  Back to sign in
                </button>
              </div>
            ) : recoveryRequested ? (
              <div className="registration-success" role="status" aria-live="polite">
                <p>If an account exists for that email, we’ll send a password reset link shortly.</p>
                <button
                  className="back-link"
                  type="button"
                  onClick={() => {
                    setRecoveryRequested(false);
                    setPanel("login");
                  }}
                >
                  Back to sign in
                </button>
              </div>
            ) : (
              <form className="auth-form" onSubmit={handleSubmit}>
                {panel === "register" && (
                  <label className="field-label" htmlFor="username">
                    Username
                    <input
                      id="username"
                      name="username"
                      type="text"
                      autoComplete="username"
                      minLength={3}
                      maxLength={30}
                      required
                      placeholder="Your username"
                    />
                  </label>
                )}

                <label className="field-label" htmlFor="email">
                  Email address
                  <input
                    id="email"
                    name="email"
                    type="email"
                    autoComplete="email"
                    maxLength={254}
                    required
                    placeholder="name@example.com"
                  />
                </label>

                {panel !== "recovery" && (
                  <label className="field-label" htmlFor="password">
                    Password
                    <input
                      id="password"
                      name="password"
                      type="password"
                      autoComplete={panel === "register" ? "new-password" : "current-password"}
                      minLength={8}
                      required
                      placeholder="••••••••••"
                    />
                  </label>
                )}

                {panel === "login" && (
                  <div className="form-options">
                    <label className="remember-option">
                      <input type="checkbox" name="remember" />
                      <span>Remember me</span>
                    </label>
                    <button
                      className="link-button"
                      type="button"
                      disabled={isSigningIn}
                      onClick={() => setPanel("recovery")}
                    >
                      Forgot your password?
                    </button>
                  </div>
                )}

                <button
                  className="submit-button"
                  type="submit"
                  disabled={isSigningIn || isRegistering || isRequestingReset}
                  aria-busy={isSigningIn || isRegistering || isRequestingReset}
                >
                  {isSigningIn
                    ? "Signing in…"
                    : isRegistering
                    ? "Creating account…"
                    : isRequestingReset
                      ? "Sending…"
                      : panel === "login"
                        ? "Sign in"
                        : panel === "register"
                          ? "Create account"
                          : "Continue"}
                </button>
              </form>
            )}

            {panel === "recovery" && !recoveryRequested && (
              <button
                className="back-link"
                type="button"
                onClick={() => setPanel("login")}
                disabled={isRequestingReset}
              >
                Back to sign in
              </button>
            )}
          </div>
        </div>
      </section>
    </main>
  );
}

export default LoginPage;


