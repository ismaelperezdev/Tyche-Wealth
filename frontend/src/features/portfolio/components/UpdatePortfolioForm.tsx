import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  updatePortfolio,
  type Portfolio,
  type UpdatePortfolioRequest,
} from "../api/portfolioApi";
import type { HttpApiError } from "../../../shared/api/HttpApiError";

interface UpdatePortfolioFormProps {
  portfolio: Portfolio;
  onCancel: () => void;
  onUpdated: (portfolio: Portfolio) => void;
}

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

function optionalValue(formData: FormData, name: string): string | null {
  const value = String(formData.get(name) ?? "").trim();
  return value.length > 0 ? value : null;
}

export default function UpdatePortfolioForm({
  portfolio,
  onCancel,
  onUpdated,
}: UpdatePortfolioFormProps) {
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
    setFormError(null);
    const formData = new FormData(event.currentTarget);
    const maxRiskValue = optionalValue(formData, "maxRisk");
    const request: UpdatePortfolioRequest = {
      name: String(formData.get("name") ?? "").trim(),
      description: optionalValue(formData, "description"),
      baseCurrency: String(formData.get("baseCurrency") ?? ""),
      riskProfile: optionalValue(formData, "riskProfile"),
      investmentHorizon: optionalValue(formData, "investmentHorizon"),
      strategyType: optionalValue(formData, "strategyType"),
      maxRisk: maxRiskValue === null ? null : Number(maxRiskValue),
    };

    setIsSubmitting(true);
    try {
      onUpdated(await updatePortfolio(portfolio.id, request));
    } catch (error: unknown) {
      setFormError(
        isHttpApiError(error)
          ? error.body.description ?? "Unable to update the portfolio. Please try again."
          : "Unable to update the portfolio. Please try again.",
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <dialog
      aria-labelledby="update-portfolio-title"
      className="create-portfolio-dialog"
      onCancel={(event) => {
        event.preventDefault();
        if (!isSubmitting) onCancel();
      }}
      ref={dialogRef}
    >
      <header className="create-portfolio-dialog-header">
        <h2 id="update-portfolio-title">Update Portfolio</h2>
      </header>
      <form className="create-portfolio-form" onSubmit={handleSubmit}>
        <div className="create-portfolio-fields">
          <label className="portfolio-field portfolio-field-wide" htmlFor="update-portfolio-name">
            Portfolio name
            <input
              autoFocus
              id="update-portfolio-name"
              name="name"
              type="text"
              required
              minLength={3}
              maxLength={60}
              pattern=".*\S.*"
              title="Enter a name containing at least one non-space character."
              defaultValue={portfolio.name}
            />
          </label>

          <label className="portfolio-field portfolio-field-wide" htmlFor="update-portfolio-description">
            Description <span>(optional)</span>
            <textarea
              id="update-portfolio-description"
              name="description"
              rows={2}
              defaultValue={portfolio.description ?? ""}
            />
          </label>

          <label className="portfolio-field" htmlFor="update-portfolio-currency">
            Base currency
            <select
              id="update-portfolio-currency"
              name="baseCurrency"
              required
              defaultValue={portfolio.baseCurrency}
            >
              <option value="" disabled>Select a currency</option>
              <option value="EUR">EUR - Euro</option>
              <option value="USD">USD - US Dollar</option>
              <option value="GBP">GBP - British Pound</option>
              <option value="CHF">CHF - Swiss Franc</option>
              <option value="JPY">JPY - Japanese Yen</option>
              <option value="CNY">CNY - Chinese Yuan</option>
              <option value="ARS">ARS - Argentine Peso</option>
              <option value="BRL">BRL - Brazilian Real</option>
              <option value="CLP">CLP - Chilean Peso</option>
              <option value="COP">COP - Colombian Peso</option>
              <option value="DOP">DOP - Dominican Peso</option>
              <option value="MXN">MXN - Mexican Peso</option>
              <option value="PEN">PEN - Peruvian Sol</option>
              <option value="PYG">PYG - Paraguayan Guarani</option>
              <option value="SVC">SVC - Salvadoran Colon</option>
              <option value="UYU">UYU - Uruguayan Peso</option>
              <option value="VES">VES - Venezuelan Bolivar</option>
            </select>
          </label>

          <label className="portfolio-field" htmlFor="update-portfolio-risk-profile">
            Risk profile <span>(optional)</span>
            <select
              id="update-portfolio-risk-profile"
              name="riskProfile"
              defaultValue={portfolio.riskProfile ?? ""}
            >
              <option value="">Select a profile</option>
              <option value="LOW">Low</option>
              <option value="MEDIUM">Medium</option>
              <option value="HIGH">High</option>
            </select>
          </label>

          <label className="portfolio-field" htmlFor="update-portfolio-horizon">
            Investment horizon <span>(optional)</span>
            <select
              id="update-portfolio-horizon"
              name="investmentHorizon"
              defaultValue={portfolio.investmentHorizon ?? ""}
            >
              <option value="">Select a horizon</option>
              <option value="SHORT">Short</option>
              <option value="MEDIUM">Medium</option>
              <option value="LONG">Long</option>
            </select>
          </label>

          <label className="portfolio-field" htmlFor="update-portfolio-strategy">
            Strategy <span>(optional)</span>
            <select
              id="update-portfolio-strategy"
              name="strategyType"
              defaultValue={portfolio.strategyType ?? ""}
            >
              <option value="">Select a strategy</option>
              <option value="DIVIDEND">Dividend</option>
              <option value="GROWTH">Growth</option>
              <option value="VALUE">Value</option>
              <option value="INDEX">Index investing</option>
              <option value="ETF">ETF</option>
              <option value="CRYPTO">Crypto</option>
              <option value="INCOME">Income</option>
              <option value="BALANCED">Balanced</option>
              <option value="SPECULATIVE">Speculative</option>
            </select>
          </label>

          <label className="portfolio-field" htmlFor="update-portfolio-max-risk">
            Maximum risk <span>(optional, 0 to 1)</span>
            <input
              id="update-portfolio-max-risk"
              name="maxRisk"
              type="number"
              min="0"
              max="1"
              step="0.01"
              defaultValue={portfolio.maxRisk ?? ""}
            />
          </label>
        </div>

        {formError && <p className="create-portfolio-error" role="alert">{formError}</p>}

        <div className="create-portfolio-actions">
          <button
            className="portfolio-secondary-button"
            type="button"
            onClick={onCancel}
            disabled={isSubmitting}
          >
            Cancel
          </button>
          <button className="portfolio-action-button" type="submit" disabled={isSubmitting}>
            {isSubmitting ? "Updating..." : "Update portfolio"}
          </button>
        </div>
      </form>
    </dialog>
  );
}
