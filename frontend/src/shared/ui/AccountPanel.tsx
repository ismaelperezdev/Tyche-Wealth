import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  changePassword,
  deleteCurrentUser,
  getTrustedDevices,
  revokeTrustedDevice,
  updateUsername,
  type CurrentUser,
  type TrustedDevice,
} from "../../features/user/api/userApi";
import type { HttpApiError } from "../api/HttpApiError";
import ErrorDialog from "./ErrorDialog";
import SuccessDialog from "./SuccessDialog";
import "./account-panel.css";

type Panel = "user" | "devices";

function toHttpApiError(error: unknown, fallback: string): HttpApiError {
  if (typeof error === "object" && error !== null && "status" in error &&
      typeof error.status === "number" && "body" in error &&
      typeof error.body === "object" && error.body !== null) {
    const body = error.body;
    return {
      status: error.status,
      body: {
        ...("description" in body && typeof body.description === "string" ? { description: body.description } : {}),
        ...("type" in body && typeof body.type === "string" ? { type: body.type } : {}),
        ...("code" in body && typeof body.code === "string" ? { code: body.code } : {}),
      },
    };
  }
  return { status: 502, body: { description: fallback } };
}

function formatDate(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(date);
}

export default function AccountPanel({
  panel,
  user,
  onClose,
  onUserUpdated,
}: {
  panel: Panel;
  user: CurrentUser;
  onClose: () => void;
  onUserUpdated: (user: CurrentUser) => void;
}) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [mutationError, setMutationError] = useState<HttpApiError | null>(null);
  const [success, setSuccess] = useState(false);
  const [username, setUsername] = useState(user.username);
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmNewPassword, setConfirmNewPassword] = useState("");
  const [deactivationConfirmation, setDeactivationConfirmation] = useState("");
  const [devices, setDevices] = useState<TrustedDevice[]>([]);
  const [deviceState, setDeviceState] = useState<"loading" | "ready" | "error">("loading");
  const [pendingDevice, setPendingDevice] = useState<number | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog || dialog.open) return;
    dialog.showModal();
    return () => { if (dialog.open) dialog.close(); };
  }, []);

  async function loadDevices() {
    setDeviceState("loading");
    try {
      setDevices(await getTrustedDevices());
      setDeviceState("ready");
    } catch {
      setDeviceState("error");
    }
  }

  useEffect(() => {
    if (panel === "devices") void loadDevices();
  }, [panel]);

  async function submitUsername(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setMutationError(null);
    try {
      const updated = await updateUsername({ username: username.trim() });
      onUserUpdated(updated);
      setSuccess(true);
    } catch (cause: unknown) {
      setMutationError(toHttpApiError(cause, "Unable to update your username. Please try again."));
    } finally {
      setBusy(false);
    }
  }

  async function submitPassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    if (newPassword !== confirmNewPassword) {
      setMutationError({ status: 400, body: { description: "New password and confirmation must match." } });
      return;
    }
    setBusy(true);
    setMutationError(null);
    try {
      await changePassword({ currentPassword, newPassword, confirmNewPassword });
      window.location.assign("/");
    } catch (cause: unknown) {
      setMutationError(toHttpApiError(cause, "Unable to change your password. Please try again."));
      setBusy(false);
    }
  }

  async function submitDeactivation(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy || deactivationConfirmation !== "DEACTIVATE") return;
    setBusy(true);
    setMutationError(null);
    try {
      await deleteCurrentUser();
      window.location.assign("/");
    } catch (cause: unknown) {
      setMutationError(toHttpApiError(cause, "Unable to deactivate your account. Please try again."));
      setBusy(false);
    }
  }

  async function handleRevoke(deviceId: number) {
    if (pendingDevice !== null || !window.confirm("Revoke this trusted device?")) return;
    setPendingDevice(deviceId);
    setMutationError(null);
    try {
      await revokeTrustedDevice(deviceId);
      await loadDevices();
    } catch (cause: unknown) {
      setMutationError(toHttpApiError(cause, "Unable to revoke this device. Please try again."));
    } finally {
      setPendingDevice(null);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="account-dialog"
      aria-labelledby="account-dialog-title"
      onCancel={(event) => { event.preventDefault(); if (!busy && !success) onClose(); }}
    >
      <header className="account-dialog-heading">
        <div>
          <p className="account-eyebrow">Account</p>
          <h2 id="account-dialog-title">{panel === "user" ? "User" : "Trusted devices"}</h2>
        </div>
        <button className="account-close" type="button" aria-label="Close account panel" onClick={onClose} disabled={busy || success}><span className="account-close-icon" aria-hidden="true" /></button>
      </header>
      {panel === "user" ? (
        <div className="account-panel-content">
          <section aria-labelledby="account-profile-title">
            <h3 id="account-profile-title">Profile</h3>
            <p className="account-email">{user.email}</p>
            <form onSubmit={(event) => void submitUsername(event)}>
              <label htmlFor="account-username">Username</label>
              <input id="account-username" value={username} required minLength={1} maxLength={50} autoComplete="username" onChange={(event) => setUsername(event.target.value)} />
              <button className="account-primary-button" type="submit" disabled={busy}>{busy ? "Saving..." : "Save username"}</button>
            </form>
          </section>
          <section aria-labelledby="account-password-title">
            <h3 id="account-password-title">Change password</h3>
            <form onSubmit={(event) => void submitPassword(event)}>
              <label htmlFor="account-current-password">Current password</label>
              <input id="account-current-password" type="password" autoComplete="current-password" required value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} />
              <label htmlFor="account-new-password">New password</label>
              <input id="account-new-password" type="password" autoComplete="new-password" minLength={8} required value={newPassword} onChange={(event) => setNewPassword(event.target.value)} />
              <label htmlFor="account-confirm-password">Confirm new password</label>
              <input id="account-confirm-password" type="password" autoComplete="new-password" minLength={8} required value={confirmNewPassword} onChange={(event) => setConfirmNewPassword(event.target.value)} />
              <button className="account-primary-button" type="submit" disabled={busy}>{busy ? "Updating..." : "Change password"}</button>
            </form>
          </section>
          <section className="account-danger-section" aria-labelledby="account-delete-title">
            <h3 id="account-delete-title">Deactivate account</h3>
            <p>This deactivates your account and signs you out. Your user record and portfolio data are retained; this does not permanently erase them.</p>
            <form onSubmit={(event) => void submitDeactivation(event)}>
              <label htmlFor="account-delete-confirmation">Type DEACTIVATE to confirm</label>
              <input id="account-delete-confirmation" value={deactivationConfirmation} required pattern="DEACTIVATE" onChange={(event) => setDeactivationConfirmation(event.target.value)} />
              <button className="account-danger-button" type="submit" disabled={busy || deactivationConfirmation !== "DEACTIVATE"}>{busy ? "Deactivating..." : "Deactivate account"}</button>
            </form>
          </section>
        </div>
      ) : (
        <section className="account-panel-content" aria-live="polite">
          <p>These are the trusted devices saved to your account. Device names and locations are not provided.</p>
          {deviceState === "loading" ? <p role="status">Loading trusted devices...</p> :
            deviceState === "error" ? <div role="alert"><p>Unable to load trusted devices.</p><button className="account-secondary-button" type="button" onClick={() => void loadDevices()}>Try again</button></div> :
              devices.length === 0 ? <p role="status">No trusted devices.</p> :
                <ul className="trusted-device-list">{devices.map((device) => (
                  <li key={device.id}>
                    <dl>
                      <div><dt>Added</dt><dd>{formatDate(device.createdAt)}</dd></div>
                      <div><dt>Last used</dt><dd>{formatDate(device.lastUsedAt)}</dd></div>
                      <div><dt>Expires</dt><dd>{formatDate(device.expiresAt)}</dd></div>
                    </dl>
                    <button className="account-danger-button" type="button" disabled={pendingDevice !== null} onClick={() => void handleRevoke(device.id)}>
                      {pendingDevice === device.id ? "Revoking..." : "Delete"}
                    </button>
                  </li>
                ))}</ul>}
        </section>
      )}
      <ErrorDialog
        open={mutationError !== null}
        error={mutationError}
        dismissible
        actionLabel="Continue"
        onContinue={() => setMutationError(null)}
      />
      <SuccessDialog
        open={success}
        title="Username updated"
        description="Your username was updated successfully."
        dismissible
        actionLabel="Continue"
        onContinue={() => {
          setSuccess(false);
          onClose();
        }}
      />
    </dialog>
  );
}
