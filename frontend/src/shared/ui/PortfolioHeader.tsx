import "./portfolio-header.css";
import AccountMenu from "./AccountMenu";
import type { CurrentUser } from "../../features/user/api/userApi";

interface PortfolioHeaderProps {
  username?: string;
  user?: CurrentUser | null;
  onUserUpdated?: (user: CurrentUser) => void;
}

export default function PortfolioHeader({ username, user, onUserUpdated }: PortfolioHeaderProps) {
  return (
    <header className="portfolio-home-header">
      <div className="portfolio-home-brand">
        <img src="/tyche-wealth-logo.png" alt="" />
        <span>
          TYCHE <i aria-hidden="true">/</i> WEALTH
        </span>
      </div>
      {user && onUserUpdated ? <AccountMenu user={user} onUserUpdated={onUserUpdated} /> : (
        <div className="portfolio-user" aria-label="Signed-in user">
          <span className="portfolio-user-avatar" aria-hidden="true">{username?.trim().charAt(0).toUpperCase() || "U"}</span>
          <span className="portfolio-user-name">{username || "Account"}</span>
        </div>
      )}
    </header>
  );
}
