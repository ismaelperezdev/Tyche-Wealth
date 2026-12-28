import { useEffect, useRef, useState } from "react";
import type { CurrentUser } from "../../features/user/api/userApi";
import { logout } from "../../features/auth/api/authApi";
import AccountPanel from "./AccountPanel";
import "./account-panel.css";

export default function AccountMenu({
  user,
  onUserUpdated,
}: {
  user: CurrentUser;
  onUserUpdated: (user: CurrentUser) => void;
}) {
  const rootRef = useRef<HTMLDivElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);
  const [open, setOpen] = useState(false);
  const [panel, setPanel] = useState<"user" | "devices" | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const menuId = "account-menu";

  useEffect(() => {
    if (!open) return;
    function handlePointer(event: PointerEvent) {
      if (event.target instanceof Node && !rootRef.current?.contains(event.target)) setOpen(false);
    }
    function handleKey(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setOpen(false);
        buttonRef.current?.focus();
      }
    }
    document.addEventListener("pointerdown", handlePointer);
    document.addEventListener("keydown", handleKey);
    return () => {
      document.removeEventListener("pointerdown", handlePointer);
      document.removeEventListener("keydown", handleKey);
    };
  }, [open]);

  function closePanel() {
    setPanel(null);
    requestAnimationFrame(() => buttonRef.current?.focus());
  }

  async function handleLogout() {
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      await logout();
      window.location.assign("/");
    } catch {
      setError("Unable to log out. Please try again.");
      setBusy(false);
    }
  }

  return (
    <div className="account-menu-root" ref={rootRef}>
      <button
        ref={buttonRef}
        className="portfolio-user"
        type="button"
        aria-label={`Account: ${user.username}`}
        aria-expanded={open}
        aria-controls={menuId}
        onClick={() => { setOpen((value) => !value); setError(""); }}
      >
        <span className="portfolio-user-avatar" aria-hidden="true">{user.username.trim().charAt(0).toUpperCase() || "U"}</span>
        <span className="portfolio-user-name">{user.username || "Account"}</span>
      </button>
      {open && <div className="account-menu" id={menuId} aria-label="Account options">
        <p className="account-menu-label">Account</p>
        <button type="button" onClick={() => { setPanel("user"); setOpen(false); }}>User</button>
        <button type="button" onClick={() => { setPanel("devices"); setOpen(false); }}>Trusted devices</button>
        <div className="account-menu-divider" />
        <button type="button" disabled={busy} onClick={() => void handleLogout()}>{busy ? "Logging out..." : "Logout"}</button>
        {error && <p className="account-error" role="alert">{error}</p>}
      </div>}
      {panel && <AccountPanel panel={panel} user={user} onClose={closePanel} onUserUpdated={onUserUpdated} />}
    </div>
  );
}
