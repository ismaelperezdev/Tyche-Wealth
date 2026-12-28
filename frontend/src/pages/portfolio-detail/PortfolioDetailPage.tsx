import { Fragment, useEffect, useId, useRef, useState } from "react";
import {
  getPortfolio,
  getPortfolioValuation,
  listAssets,
  type Asset,
  type Portfolio,
  type PortfolioValuation,
} from "../../features/portfolio/api/portfolioApi";
import CreateAssetForm from "../../features/portfolio/components/CreateAssetForm";
import UpdateAssetForm from "../../features/portfolio/components/UpdateAssetForm";
import DeleteAssetDialog from "../../features/portfolio/components/DeleteAssetDialog";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import { getCurrentUser, type CurrentUser } from "../../features/user/api/userApi";
import SuccessDialog from "../../shared/ui/SuccessDialog";
import PortfolioHeader from "../../shared/ui/PortfolioHeader";
import { formatFinancialDecimal } from "../../shared/formatters";
import AssetPriceHistory from "./AssetPriceHistory";
import ValuationChart from "./ValuationChart";
import "./portfolio-detail.css";

const PAGE_SIZE = 10;
const VALUATION_REFRESH_INTERVAL_MS = 5 * 60 * 1000;
const VALUATION_RANGES = ["1D", "1W", "1M", "6M", "1Y", "All"] as const;
type ValuationRange = (typeof VALUATION_RANGES)[number];

function valuationRangeStart(range: ValuationRange, now = new Date()): string | undefined {
  if (range === "All") return undefined;
  const start = new Date(now);
  if (range === "1D") start.setUTCDate(start.getUTCDate() - 1);
  if (range === "1W") start.setUTCDate(start.getUTCDate() - 7);
  if (range === "1M" || range === "6M" || range === "1Y") {
    const months = range === "1M" ? 1 : range === "6M" ? 6 : 12;
    const day = start.getUTCDate();
    start.setUTCDate(1);
    start.setUTCMonth(start.getUTCMonth() - months);
    const lastDay = new Date(Date.UTC(start.getUTCFullYear(), start.getUTCMonth() + 1, 0)).getUTCDate();
    start.setUTCDate(Math.min(day, lastDay));
  }
  return start.toISOString();
}

function isValuationRangeAvailable(
  range: ValuationRange,
  createdAt: string | undefined,
  now = new Date(),
): boolean {
  if (range === "All") return true;
  if (!createdAt || !Number.isFinite(Date.parse(createdAt))) return false;
  const rangeStart = valuationRangeStart(range, now);
  return rangeStart !== undefined && Date.parse(createdAt) <= Date.parse(rangeStart);
}

function valuationRequestFrom(
  range: ValuationRange,
  createdAt: string | undefined,
  now = new Date(),
): string | undefined {
  const rangeStart = valuationRangeStart(range, now);
  if (!rangeStart) return undefined;
  if (!createdAt || !Number.isFinite(Date.parse(createdAt))) return undefined;
  return new Date(Math.max(Date.parse(rangeStart), Date.parse(createdAt))).toISOString();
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

export default function PortfolioDetailPage({ portfolioId }: { portfolioId: number }) {
  const [portfolio, setPortfolio] = useState<Portfolio | null>(null);
  const [valuation, setValuation] = useState<PortfolioValuation | null>(null);
  const [assets, setAssets] = useState<Asset[]>([]);
  const [assetPage, setAssetPage] = useState({ page: 0, totalCount: 0, hasNext: false });
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<HttpApiError | null>(null);
  const [retry, setRetry] = useState(0);
  const [valuationRetry, setValuationRetry] = useState(0);
  const [valuationRange, setValuationRange] = useState<ValuationRange>("All");
  const [valuationLoading, setValuationLoading] = useState(false);
  const [valuationError, setValuationError] = useState(false);
  const [showCreateAssetForm, setShowCreateAssetForm] = useState(false);
  const [showAssetCreatedDialog, setShowAssetCreatedDialog] = useState(false);
  const [editingAsset, setEditingAsset] = useState<Asset | null>(null);
  const [deletingAsset, setDeletingAsset] = useState<Asset | null>(null);
  const [expandedAssetId, setExpandedAssetId] = useState<number | null>(null);
  const [assetMutationSuccess, setAssetMutationSuccess] = useState<"updated" | "deleted" | null>(null);
  const priceHistoryId = useId();
  const valuationRequestRef = useRef<AbortController | null>(null);
  const assetRefreshGenerationRef = useRef(0);
  const activeValuationRange = isValuationRangeAvailable(valuationRange, portfolio?.createdAt)
    ? valuationRange
    : "All";

  useEffect(() => {
    if (activeValuationRange !== valuationRange) setValuationRange("All");
  }, [activeValuationRange, valuationRange]);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    void getCurrentUser(controller.signal).then(setUser).catch(() => {
      if (!controller.signal.aborted) setUser(null);
    });
    void Promise.all([
      getPortfolio(portfolioId, controller.signal),
      listAssets(portfolioId, assetPage.page, PAGE_SIZE, controller.signal),
    ]).then(([nextPortfolio, assetResult]) => {
      if (controller.signal.aborted) return;
      setPortfolio(nextPortfolio);
      setAssets(assetResult.assets);
      setAssetPage({ page: assetResult.page, totalCount: assetResult.totalCount, hasNext: assetResult.hasNext });
      setLoading(false);
    }).catch((cause: unknown) => {
      if (controller.signal.aborted) return;
      setError(isHttpApiError(cause) ? cause : { status: 0, body: {} });
      setLoading(false);
    });
    return () => {
      controller.abort();
      assetRefreshGenerationRef.current += 1;
    };
  }, [portfolioId, assetPage.page, retry]);

  useEffect(() => {
    const controller = new AbortController();
    valuationRequestRef.current?.abort();
    valuationRequestRef.current = controller;
    setValuationLoading(true);
    setValuationError(false);
    const from = valuationRequestFrom(activeValuationRange, portfolio?.createdAt);
    void getPortfolioValuation(
      portfolioId,
      controller.signal,
      from ? { from } : undefined,
    )
      .then((nextValuation) => {
        if (!controller.signal.aborted) setValuation(nextValuation);
      })
      .catch(() => {
        if (!controller.signal.aborted) setValuationError(true);
      })
      .finally(() => {
        if (valuationRequestRef.current === controller) valuationRequestRef.current = null;
        if (!controller.signal.aborted) setValuationLoading(false);
      });
    return () => {
      controller.abort();
      if (valuationRequestRef.current === controller) valuationRequestRef.current = null;
    };
  }, [portfolioId, activeValuationRange, portfolio?.createdAt, valuationRetry]);

  useEffect(() => {
    let timeout: ReturnType<typeof setTimeout>;
    let disposed = false;
    let pollingController: AbortController | null = null;

    function scheduleRefresh() {
      if (disposed) return;
      timeout = setTimeout(() => {
        if (disposed) return;
        if (valuationRequestRef.current) {
          scheduleRefresh();
          return;
        }

        const controller = new AbortController();
        pollingController = controller;
        valuationRequestRef.current = controller;
        const from = valuationRequestFrom(activeValuationRange, portfolio?.createdAt);
        void getPortfolioValuation(portfolioId, controller.signal, from ? { from } : undefined)
          .then((nextValuation) => {
            if (!controller.signal.aborted) {
              setValuation(nextValuation);
              setValuationError(false);
            }
          })
          .catch(() => {
            // Keep the last successful valuation visible if a background refresh fails.
          })
          .finally(() => {
            if (valuationRequestRef.current === controller) valuationRequestRef.current = null;
            if (pollingController === controller) pollingController = null;
            scheduleRefresh();
          });
      }, VALUATION_REFRESH_INTERVAL_MS);
    }

    scheduleRefresh();
    return () => {
      disposed = true;
      clearTimeout(timeout);
      pollingController?.abort();
      if (pollingController && valuationRequestRef.current === pollingController) {
        valuationRequestRef.current = null;
      }
    };
  }, [portfolioId, activeValuationRange, portfolio?.createdAt]);

  function changePage(page: number) {
    assetRefreshGenerationRef.current += 1;
    setExpandedAssetId(null);
    setAssetPage((current) => ({ ...current, page, hasNext: false }));
    setAssets([]);
    setLoading(true);
  }

  function handleAssetCreated() {
    assetRefreshGenerationRef.current += 1;
    setExpandedAssetId(null);
    setShowCreateAssetForm(false);
    setShowAssetCreatedDialog(true);
    setAssetPage((current) => ({ ...current, page: 0 }));
    setAssets([]);
    setLoading(true);
    setRetry((count) => count + 1);
    setValuationRetry((count) => count + 1);
  }

  function handleAssetUpdated() {
    setExpandedAssetId(null);
    setEditingAsset(null);
    setAssetMutationSuccess("updated");
    setRetry((count) => count + 1);
    setValuationRetry((count) => count + 1);
  }

  async function handleAssetDeleted() {
    setExpandedAssetId((current) => current === deletingAsset?.id ? null : current);
    setDeletingAsset(null);
    setAssetMutationSuccess("deleted");
    setValuationRetry((count) => count + 1);
    const generation = ++assetRefreshGenerationRef.current;
    const requestedPortfolioId = portfolioId;
    const requestedPage = assetPage.page;
    try {
      const refreshed = await listAssets(requestedPortfolioId, requestedPage, PAGE_SIZE);
      if (generation !== assetRefreshGenerationRef.current) return;
      if (refreshed.assets.length === 0 && requestedPage > 0) {
        changePage(requestedPage - 1);
      } else {
        setAssets(refreshed.assets);
        setAssetPage({ page: refreshed.page, totalCount: refreshed.totalCount, hasNext: refreshed.hasNext });
      }
    } catch {
      if (generation !== assetRefreshGenerationRef.current) return;
      setRetry((count) => count + 1);
    }
  }

  return (
    <main className="portfolio-detail">
      <div className="portfolio-detail-shell">
        <PortfolioHeader user={user} onUserUpdated={setUser} username={user?.username} />
        <a className="portfolio-secondary-link detail-back-link" href="/portfolios">Back to portfolios</a>
        {loading ? (
          <p className="portfolio-page-status" role="status">Loading portfolio details...</p>
        ) : error ? (
          <section className="detail-panel" role="alert">
            <p>{error.status === 401 ? "Your session is no longer available. Sign in again to view this portfolio." : error.body.description ?? "Unable to load portfolio details. Please try again."}</p>
            {error.status === 401 ? (
              <a className="portfolio-secondary-link" href="/">Back to sign in</a>
            ) : (
              <button className="portfolio-secondary-button" type="button" onClick={() => setRetry((count) => count + 1)}>Try again</button>
            )}
          </section>
        ) : portfolio ? (
          <>
            <section className="detail-intro">
              <h1>{portfolio.name}</h1>
              <span className="portfolio-currency">{portfolio.baseCurrency}</span>
              {portfolio.description && <p>{portfolio.description}</p>}
            </section>
            <section className="detail-panel" aria-labelledby="valuation-heading">
              <h2 id="valuation-heading">Valuation history</h2>
              <div className="detail-valuation-controls">
                <div className="detail-range-selector" role="group" aria-label="Valuation time range">
                  {VALUATION_RANGES.map((range) => (
                    <button
                      key={range}
                      className={`detail-range-button${activeValuationRange === range ? " is-active" : ""}`}
                      type="button"
                      aria-pressed={activeValuationRange === range}
                      disabled={!isValuationRangeAvailable(range, portfolio.createdAt)}
                      onClick={() => setValuationRange(range)}
                    >
                      {range}
                    </button>
                  ))}
                </div>
                {valuationLoading && <span className="detail-valuation-status" role="status">Updating valuation…</span>}
                {valuation && valuationError && <span className="detail-valuation-error" role="status">Couldn’t update valuation. Showing the last available chart.</span>}
              </div>
              {valuation && <ValuationChart key={`${portfolioId}-${activeValuationRange}`} valuation={valuation} />}
              {!valuation && valuationLoading && <p className="detail-muted" role="status">Loading valuation…</p>}
              {!valuation && valuationError && (
                <div role="alert">
                  <p className="detail-muted">Unable to load valuation history. Please try again.</p>
                  <button
                    className="portfolio-secondary-button"
                    type="button"
                    onClick={() => setValuationRetry((count) => count + 1)}
                  >
                    Try again
                  </button>
                </div>
              )}
            </section>
            <section className="detail-panel" aria-labelledby="assets-heading">
              <div className="detail-section-heading">
                <h2 id="assets-heading">Assets</h2>
                <div className="detail-assets-actions">
                  <span>{assetPage.totalCount} total</span>
                  <button className="portfolio-action-button" type="button" onClick={() => setShowCreateAssetForm(true)}>
                    Create asset
                  </button>
                </div>
              </div>
              {assets.length === 0 ? (
                <p className="detail-muted" role="status">This portfolio has no assets.</p>
              ) : (
                <div className="detail-table-wrap">
                  <table className="detail-assets-table">
                    <thead>
                      <tr>
                        <th scope="col">Asset</th>
                        <th scope="col">Type</th>
                        <th scope="col">Quantity</th>
                        <th scope="col">Currency</th>
                        <th scope="col">Average price</th>
                        <th className="sr-only" scope="col">Asset actions</th>
                      </tr>
                    </thead>
                    <tbody>{assets.map((asset) => {
                      const expanded = portfolio.id === portfolioId && expandedAssetId === asset.id;
                      const panelId = `${priceHistoryId}-${asset.id}`;
                      return (
                        <Fragment key={asset.id}>
                          <tr>
                            <th scope="row">
                              <button
                                type="button"
                                className="detail-asset-toggle"
                                aria-label={`${asset.name} (${asset.symbol}) price history`}
                                aria-expanded={expanded}
                                aria-controls={panelId}
                                onClick={() => setExpandedAssetId(expanded ? null : asset.id)}
                              >
                                <span className="detail-asset-identity">
                                  <span>{asset.name}</span>
                                  <small>{asset.symbol}</small>
                                </span>
                                <span className="detail-asset-chevron" aria-hidden="true" />
                              </button>
                            </th>
                            <td>{asset.assetType}</td>
                            <td>{formatFinancialDecimal(asset.quantity)}</td>
                            <td>{asset.currency}</td>
                            <td>{formatFinancialDecimal(asset.averagePrice)}</td>
                            <td className="detail-asset-actions-cell">
                              <span className="detail-asset-row-actions" role="group" aria-label={`${asset.name} actions`}>
                                <button aria-label={`Update ${asset.name}`} className="portfolio-edit-button" type="button" onClick={() => setEditingAsset(asset)}>Update</button>
                                <button aria-label={`Delete ${asset.name}`} className="portfolio-delete-button" type="button" onClick={() => setDeletingAsset(asset)}>Delete</button>
                              </span>
                            </td>
                          </tr>
                          <tr hidden={!expanded}>
                            <td id={panelId} className="detail-price-row" colSpan={6}>
                              {expanded && (
                                <AssetPriceHistory
                                  key={`${portfolioId}-${asset.id}-${asset.symbol}`}
                                  portfolioId={portfolioId}
                                  assetId={asset.id}
                                  symbol={asset.symbol}
                                />
                              )}
                            </td>
                          </tr>
                        </Fragment>
                      );
                    })}</tbody>
                  </table>
                </div>
              )}
              {assetPage.totalCount > PAGE_SIZE && (
                <nav className="detail-pagination" aria-label="Asset pages">
                  <button className="portfolio-secondary-button" type="button" disabled={assetPage.page === 0} onClick={() => changePage(assetPage.page - 1)}>Previous</button>
                  <span>Page {assetPage.page + 1}</span>
                  <button className="portfolio-secondary-button" type="button" disabled={!assetPage.hasNext} onClick={() => changePage(assetPage.page + 1)}>Next</button>
                </nav>
              )}
            </section>
          </>
        ) : null}
        {showCreateAssetForm && (
          <CreateAssetForm
            portfolioId={portfolioId}
            onCancel={() => setShowCreateAssetForm(false)}
            onCreated={handleAssetCreated}
          />
        )}
        {editingAsset && <UpdateAssetForm portfolioId={portfolioId} asset={editingAsset} onCancel={() => setEditingAsset(null)} onUpdated={handleAssetUpdated} />}
        {deletingAsset && <DeleteAssetDialog portfolioId={portfolioId} asset={deletingAsset} onCancel={() => setDeletingAsset(null)} onDeleted={() => void handleAssetDeleted()} />}
        {showAssetCreatedDialog && (
          <SuccessDialog
            open
            onContinue={() => setShowAssetCreatedDialog(false)}
            title="Asset created"
            description="Your asset has been added to the portfolio."
          />
        )}
        {assetMutationSuccess && (
          <SuccessDialog
            open
            onContinue={() => setAssetMutationSuccess(null)}
            title={assetMutationSuccess === "updated" ? "Asset updated" : "Asset deleted"}
            description={assetMutationSuccess === "updated" ? "Your asset details have been updated." : "Your asset has been removed from the portfolio."}
          />
        )}
      </div>
    </main>
  );
}
