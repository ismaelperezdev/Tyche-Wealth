import LoginPage from "../pages/login/LoginPage";
import VerifyRegistrationPage from "../pages/auth/VerifyRegistrationPage";
import VerifyLoginDevicePage from "../pages/auth/VerifyLoginDevicePage";
import ResetPasswordPage from "../pages/auth/ResetPasswordPage";
import PortfolioHomePage from "../pages/portfolio-home/PortfolioHomePage";
import PortfolioDetailPage from "../pages/portfolio-detail/PortfolioDetailPage";

export default function App() {
  const path = window.location.pathname.replace(/\/+$/, "") || "/";
  if (path === "/verify-registration") return <VerifyRegistrationPage />;
  if (path === "/verify-login-device") return <VerifyLoginDevicePage />;
  if (path === "/reset-password") return <ResetPasswordPage />;
  if (path === "/portfolios") return <PortfolioHomePage />;
  const portfolioMatch = /^\/portfolios\/([1-9]\d*)$/.exec(path);
  if (portfolioMatch) {
    const portfolioId = Number(portfolioMatch[1]);
    if (Number.isSafeInteger(portfolioId) && portfolioId > 0) {
      return <PortfolioDetailPage portfolioId={portfolioId} />;
    }
  }
  return <LoginPage />;
}
