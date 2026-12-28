import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  updateAsset,
  type Asset,
  type AssetType,
  type AssetUpdateRequest,
} from "../api/portfolioApi";
import type { HttpApiError } from "../../../shared/api/HttpApiError";

const ASSET_TYPES: AssetType[] = ["STOCK", "ETF", "CRYPTO", "BOND", "COMMODITY", "FOREX", "OTHER"];
const CURRENCIES = ["EUR", "USD", "GBP", "CHF", "JPY", "CNY", "ARS", "BRL", "CLP", "COP", "DOP", "MXN", "PEN", "PYG", "SVC", "UYU", "VES"];

function isHttpApiError(value: unknown): value is HttpApiError {
  return typeof value === "object" && value !== null && "status" in value &&
    typeof value.status === "number" && "body" in value &&
    typeof value.body === "object" && value.body !== null;
}

export default function UpdateAssetForm({
  portfolioId, asset, onCancel, onUpdated,
}: {
  portfolioId: number;
  asset: Asset;
  onCancel: () => void;
  onUpdated: (asset: Asset) => void;
}) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog || dialog.open) return;
    dialog.showModal();
    return () => { if (dialog.open) dialog.close(); };
  }, []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSubmitting) return;
    setFormError(null);
    const data = new FormData(event.currentTarget);
    const request: AssetUpdateRequest = {
      name: String(data.get("name") ?? "").trim(),
      symbol: String(data.get("symbol") ?? "").trim(),
      assetType: String(data.get("assetType") ?? "") as AssetType,
      quantity: String(data.get("quantity") ?? ""),
      averagePrice: String(data.get("averagePrice") ?? ""),
      currency: String(data.get("currency") ?? ""),
    };
    setIsSubmitting(true);
    try {
      onUpdated(await updateAsset(portfolioId, asset.id, request));
    } catch (error: unknown) {
      setFormError(isHttpApiError(error) ? error.body.description ?? "Unable to update the asset. Please try again." : "Unable to update the asset. Please try again.");
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <dialog aria-labelledby="update-asset-title" className="create-portfolio-dialog"
      onCancel={(event) => { event.preventDefault(); if (!isSubmitting) onCancel(); }} ref={dialogRef}>
      <header className="create-portfolio-dialog-header"><h2 id="update-asset-title">Update asset</h2></header>
      <form className="create-portfolio-form" onSubmit={handleSubmit}>
        <div className="create-portfolio-fields">
          <label className="portfolio-field portfolio-field-wide" htmlFor="update-asset-name">Asset name
            <input autoFocus id="update-asset-name" name="name" required minLength={3} maxLength={200} pattern=".*\S.*" defaultValue={asset.name} />
          </label>
          <label className="portfolio-field" htmlFor="update-asset-symbol">Symbol
            <input id="update-asset-symbol" name="symbol" required maxLength={20} defaultValue={asset.symbol} />
          </label>
          <label className="portfolio-field" htmlFor="update-asset-type">Asset type
            <select id="update-asset-type" name="assetType" required defaultValue={asset.assetType}>
              {ASSET_TYPES.map((type) => <option key={type} value={type}>{type}</option>)}
            </select>
          </label>
          <label className="portfolio-field" htmlFor="update-asset-quantity">Quantity
            <input id="update-asset-quantity" name="quantity" type="number" required min="0.00000001" max="99999999999.99999999" step="0.00000001" defaultValue={asset.quantity} />
          </label>
          <label className="portfolio-field" htmlFor="update-asset-average-price">Average price
            <input id="update-asset-average-price" name="averagePrice" type="number" required min="0.0001" max="999999999999999.9999" step="0.0001" defaultValue={asset.averagePrice} />
          </label>
          <label className="portfolio-field" htmlFor="update-asset-currency">Currency
            <select id="update-asset-currency" name="currency" required defaultValue={asset.currency}>
              {CURRENCIES.map((currency) => <option key={currency} value={currency}>{currency}</option>)}
            </select>
          </label>
        </div>
        {formError && <p className="create-portfolio-error" role="alert">{formError}</p>}
        <div className="create-portfolio-actions">
          <button className="portfolio-secondary-button" type="button" onClick={onCancel} disabled={isSubmitting}>Cancel</button>
          <button className="portfolio-action-button" type="submit" disabled={isSubmitting}>{isSubmitting ? "Updating..." : "Update asset"}</button>
        </div>
      </form>
    </dialog>
  );
}
