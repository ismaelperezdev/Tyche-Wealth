import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  createAsset,
  type Asset,
  type AssetCreateRequest,
  type AssetType,
} from "../api/portfolioApi";
import type { HttpApiError } from "../../../shared/api/HttpApiError";

interface CreateAssetFormProps {
  portfolioId: number;
  onCancel: () => void;
  onCreated: (asset: Asset) => void;
}

const ASSET_TYPES: AssetType[] = [
  "STOCK",
  "ETF",
  "CRYPTO",
  "BOND",
  "COMMODITY",
  "FOREX",
  "OTHER",
];

const CURRENCIES = [
  "EUR", "USD", "GBP", "CHF", "JPY", "CNY", "ARS", "BRL", "CLP",
  "COP", "DOP", "MXN", "PEN", "PYG", "SVC", "UYU", "VES",
];

function isHttpApiError(value: unknown): value is HttpApiError {
  return (
    typeof value === "object" &&
    value !== null &&
    "status" in value &&
    typeof value.status === "number" &&
    "body" in value &&
    typeof value.body === "object" &&
    value.body !== null
  );
}

export default function CreateAssetForm({
  portfolioId,
  onCancel,
  onCreated,
}: CreateAssetFormProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog || dialog.open) return;
    dialog.showModal();
    return () => {
      if (dialog.open) dialog.close();
    };
  }, []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSubmitting) return;
    setFormError(null);
    const formData = new FormData(event.currentTarget);
    const request: AssetCreateRequest = {
      name: String(formData.get("name") ?? "").trim(),
      symbol: String(formData.get("symbol") ?? "").trim(),
      assetType: String(formData.get("assetType") ?? "") as AssetType,
      quantity: String(formData.get("quantity") ?? ""),
      averagePrice: String(formData.get("averagePrice") ?? ""),
      currency: String(formData.get("currency") ?? ""),
    };

    setIsSubmitting(true);
    try {
      onCreated(await createAsset(portfolioId, request));
    } catch (error: unknown) {
      setFormError(
        isHttpApiError(error)
          ? error.body.description ?? "Unable to create the asset. Please try again."
          : "Unable to create the asset. Please try again.",
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <dialog
      aria-labelledby="create-asset-title"
      className="create-portfolio-dialog"
      onCancel={(event) => {
        event.preventDefault();
        if (!isSubmitting) onCancel();
      }}
      ref={dialogRef}
    >
      <header className="create-portfolio-dialog-header">
        <h2 id="create-asset-title">Create asset</h2>
      </header>
      <form className="create-portfolio-form" onSubmit={handleSubmit}>
        <div className="create-portfolio-fields">
          <label className="portfolio-field portfolio-field-wide" htmlFor="asset-name">
            Asset name
            <input
              autoFocus
              id="asset-name"
              name="name"
              type="text"
              required
              minLength={3}
              maxLength={200}
              pattern=".*\S.*"
              title="Enter a name containing at least one non-space character."
            />
          </label>
          <label className="portfolio-field" htmlFor="asset-symbol">
            Symbol
            <input id="asset-symbol" name="symbol" type="text" required maxLength={20} />
          </label>
          <label className="portfolio-field" htmlFor="asset-type">
            Asset type
            <select id="asset-type" name="assetType" required defaultValue="">
              <option value="" disabled>Select a type</option>
              {ASSET_TYPES.map((type) => <option key={type} value={type}>{type}</option>)}
            </select>
          </label>
          <label className="portfolio-field" htmlFor="asset-quantity">
            Quantity
            <input id="asset-quantity" name="quantity" type="number" required min="0.00000001" step="0.00000001" />
          </label>
          <label className="portfolio-field" htmlFor="asset-average-price">
            Average price
            <input id="asset-average-price" name="averagePrice" type="number" required min="0.0001" step="0.0001" />
          </label>
          <label className="portfolio-field" htmlFor="asset-currency">
            Currency
            <select id="asset-currency" name="currency" required defaultValue="">
              <option value="" disabled>Select a currency</option>
              {CURRENCIES.map((currency) => <option key={currency} value={currency}>{currency}</option>)}
            </select>
          </label>
        </div>
        {formError && <p className="create-portfolio-error" role="alert">{formError}</p>}
        <div className="create-portfolio-actions">
          <button className="portfolio-secondary-button" type="button" onClick={onCancel} disabled={isSubmitting}>
            Cancel
          </button>
          <button className="portfolio-action-button" type="submit" disabled={isSubmitting}>
            {isSubmitting ? "Creating..." : "Create asset"}
          </button>
        </div>
      </form>
    </dialog>
  );
}
