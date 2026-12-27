import { useEffect, useRef, useState } from "react";
import { deleteAsset, type Asset } from "../api/portfolioApi";
import type { HttpApiError } from "../../../shared/api/HttpApiError";

function isHttpApiError(value: unknown): value is HttpApiError {
  return typeof value === "object" && value !== null && "status" in value &&
    typeof value.status === "number" && "body" in value &&
    typeof value.body === "object" && value.body !== null;
}

export default function DeleteAssetDialog({
  portfolioId, asset, onCancel, onDeleted,
}: {
  portfolioId: number;
  asset: Asset;
  onCancel: () => void;
  onDeleted: () => void;
}) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog || dialog.open) return;
    dialog.showModal();
    return () => { if (dialog.open) dialog.close(); };
  }, []);

  async function handleDelete() {
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      await deleteAsset(portfolioId, asset.id);
      onDeleted();
    } catch (cause: unknown) {
      setError(isHttpApiError(cause) ? cause.body.description ?? "Unable to delete the asset. Please try again." : "Unable to delete the asset. Please try again.");
      setBusy(false);
    }
  }

  return (
    <dialog aria-labelledby="delete-asset-title" className="create-portfolio-dialog delete-asset-dialog"
      onCancel={(event) => { event.preventDefault(); if (!busy) onCancel(); }} ref={dialogRef}>
      <header className="create-portfolio-dialog-header"><h2 id="delete-asset-title">Delete asset?</h2></header>
      <p>Delete {asset.name} ({asset.symbol}) from this portfolio? This action cannot be undone.</p>
      {error && <p className="create-portfolio-error" role="alert">{error}</p>}
      <div className="create-portfolio-actions">
        <button className="portfolio-secondary-button" type="button" onClick={onCancel} disabled={busy}>Cancel</button>
        <button className="portfolio-delete-button" type="button" onClick={() => void handleDelete()} disabled={busy} aria-busy={busy}>
          {busy ? "Deleting..." : "Delete asset"}
        </button>
      </div>
    </dialog>
  );
}
