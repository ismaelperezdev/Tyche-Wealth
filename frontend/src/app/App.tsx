import LoginPage from "../pages/login/LoginPage";
import VerifyRegistrationPage from "../pages/auth/VerifyRegistrationPage";
import VerifyLoginDevicePage from "../pages/auth/VerifyLoginDevicePage";
import ResetPasswordPage from "../pages/auth/ResetPasswordPage";

export default function App() {
  const path = window.location.pathname.replace(/\/+$/, "") || "/";
  if (path === "/verify-registration") return <VerifyRegistrationPage />;
  if (path === "/verify-login-device") return <VerifyLoginDevicePage />;
  if (path === "/reset-password") return <ResetPasswordPage />;
  return <LoginPage />;
}
