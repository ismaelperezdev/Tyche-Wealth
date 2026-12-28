import { useEffect, useRef, useState } from "react";
import CreatePortfolioForm from "../../features/portfolio/components/CreatePortfolioForm";
import UpdatePortfolioForm from "../../features/portfolio/components/UpdatePortfolioForm";
import SuccessDialog from "../../shared/ui/SuccessDialog";
import PortfolioHeader from "../../shared/ui/PortfolioHeader";
import { formatFinancialNumber } from "../../shared/formatters";
import {
  deletePortfolio,
  getPortfolioValuation,
  listPortfolios,
  type Portfolio,
} from "../../features/portfolio/api/portfolioApi";
import type { HttpApiError } from "../../shared/api/HttpApiError";
import { getCurrentUser, type CurrentUser } from "../../features/user/api/userApi";
import "./portfolio-home.css";

type ValuationState =
  | { status: "loading" }
  | { status: "empty" }
  | { status: "ready"; amount: number; acquisitionCost: number; currency: string; timestamp: string }
  | { status: "error" };

const unrealizedProfitLossPercentFormat = new Intl.NumberFormat("es-ES", {
  style: "percent",
  signDisplay: "exceptZero",
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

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

export default function PortfolioHomePage() {
  const [portfolios, setPortfolios] = useState<Portfolio[]>([]);
  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null);
  const [loadState, setLoadState] = useState<"loading" | "ready" | "error">("loading");
  const [loadError, setLoadError] = useState<HttpApiError | null>(null);
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [showCreatedDialog, setShowCreatedDialog] = useState(false);
  const [editingPortfolio, setEditingPortfolio] = useState<Portfolio | null>(null);
  const [showUpdatedDialog, setShowUpdatedDialog] = useState(false);
  const [retryCount, setRetryCount] = useState(0);
  const [userRetryCount, setUserRetryCount] = useState(0);
  const [currentUserError, setCurrentUserError] = useState<HttpApiError | null>(null);
  const [currentUserLoading, setCurrentUserLoading] = useState(true);
  const [valuations, setValuations] = useState<Record<number, ValuationState>>({});
  const [pendingDeletes, setPendingDeletes] = useState<Set<number>>(() => new Set());
  const pendingDeleteIds = useRef(new Set<number>());
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [showDeletedDialog, setShowDeletedDialog] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    setLoadState("loading");
    setLoadError(null);
    void listPortfolios(controller.signal)
      .then((result) => {
        if (controller.signal.aborted) return;
        setPortfolios(result.portfolios);
        setLoadState("ready");
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return;
        setLoadError(isHttpApiError(error) ? error : { status: 0, body: {} });
        setLoadState("error");
      });

    return () => controller.abort();
  }, [retryCount]);

  useEffect(() => {
    const controller = new AbortController();
    setCurrentUserLoading(true);
    setCurrentUserError(null);

    void getCurrentUser(controller.signal)
      .then((user) => {
        if (controller.signal.aborted) return;
        setCurrentUser(user);
        setCurrentUserError(null);
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return;
        setCurrentUserError(isHttpApiError(error) ? error : { status: 0, body: {} });
      })
      .finally(() => {
        if (!controller.signal.aborted) setCurrentUserLoading(false);
      });

    return () => controller.abort();
  }, [userRetryCount]);

  useEffect(() => {
    if (portfolios.length === 0) {
      setValuations({});
      return;
    }

    const controller = new AbortController();
    setValuations((current) => {
      const next = { ...current };
      for (const portfolio of portfolios) next[portfolio.id] = { status: "loading" };
      return next;
    });

    for (const portfolio of portfolios) {
      void getPortfolioValuation(portfolio.id, controller.signal)
        .then((valuation) => {
          if (controller.signal.aborted) return;
          const latest = valuation.points.reduce<
            (typeof valuation.points)[number] | undefined
          >((current, point) => {
            if (!current || Date.parse(point.timestamp) > Date.parse(current.timestamp)) {
              return point;
            }
            return current;
          }, undefined);
          setValuations((current) => ({
            ...current,
            [portfolio.id]: latest
              ? {
                  status: "ready",
                  amount: latest.unrealizedProfitLoss,
                  acquisitionCost: latest.acquisitionCost,
                  currency: valuation.baseCurrency,
                  timestamp: latest.timestamp,
                }
              : { status: "empty" },
          }));
        })
        .catch(() => {
          if (controller.signal.aborted) return;
          setValuations((current) => ({
            ...current,
            [portfolio.id]: { status: "error" },
          }));
        });
    }

    return () => controller.abort();
  }, [portfolios]);

  function handleCreated(portfolio: Portfolio) {
    setPortfolios((current) => [...current, portfolio]);
    setShowCreateForm(false);
    setShowCreatedDialog(true);
  }

  function handleUpdated(portfolio: Portfolio) {
    setPortfolios((current) =>
      current.map((item) => (item.id === portfolio.id ? portfolio : item)),
    );
    setEditingPortfolio(null);
    setShowUpdatedDialog(true);
  }

  async function handleDelete(portfolio: Portfolio) {
    if (pendingDeleteIds.current.has(portfolio.id)) return;
    if (
      !window.confirm(
        `Delete "${portfolio.name}"? It and its assets will be removed from your active portfolios.`,
      )
    ) {
      return;
    }

    setDeleteError(null);
    pendingDeleteIds.current.add(portfolio.id);
    setPendingDeletes((current) => new Set(current).add(portfolio.id));
    try {
      await deletePortfolio(portfolio.id);
      setPortfolios((current) => current.filter((item) => item.id !== portfolio.id));
      setShowDeletedDialog(true);
    } catch (error: unknown) {
      const apiError = isHttpApiError(error) ? error : { status: 0, body: {} };
      setDeleteError(
        apiError.body.description ?? "Unable to delete this portfolio. Please try again.",
      );
    } finally {
      pendingDeleteIds.current.delete(portfolio.id);
      setPendingDeletes((current) => {
        const next = new Set(current);
        next.delete(portfolio.id);
        return next;
      });
    }
  }

  const isUnauthorized = loadError?.status === 401;

  return (
    <main className="portfolio-home">
      <div className="portfolio-home-shell">
          <PortfolioHeader user={currentUser} onUserUpdated={setCurrentUser} username={currentUser?.username} />
          {currentUserLoading ? (
            <p className="portfolio-page-status" role="status">Loading account...</p>
          ) : currentUserError ? (
            <div className="portfolio-page-error" role="alert">
              <p>
                {currentUserError.body.description ??
                  "Unable to load your account details. Please try again."}
              </p>
              <button
                className="portfolio-secondary-button"
                type="button"
                onClick={() => setUserRetryCount((count) => count + 1)}
              >
                Try again
              </button>
            </div>
          ) : null}

        <section className="portfolio-home-intro" aria-labelledby="portfolio-home-title">
          <h1 id="portfolio-home-title">Portfolio overview</h1>
        </section>

        <section className="portfolio-list-panel" aria-labelledby="portfolio-list-title">
          <div className="portfolio-list-heading">
            <div>
              <h2 id="portfolio-list-title">Your portfolios</h2>
            </div>
            {loadState === "ready" && (
              <button
                className="portfolio-action-button"
                type="button"
                onClick={() => {
                  setShowCreateForm(true);
                }}
              >
                Create portfolio
              </button>
            )}
          </div>

          {showCreateForm && loadState === "ready" && (
            <CreatePortfolioForm
              onCancel={() => setShowCreateForm(false)}
              onCreated={handleCreated}
            />
          )}

          {editingPortfolio && loadState === "ready" && (
            <UpdatePortfolioForm
              portfolio={editingPortfolio}
              onCancel={() => setEditingPortfolio(null)}
              onUpdated={handleUpdated}
            />
          )}

          {showCreatedDialog && (
            <SuccessDialog
              open
              onContinue={() => setShowCreatedDialog(false)}
              title="Portfolio created"
              description="Your portfolio is ready to use."
            />
          )}

          {showDeletedDialog && (
            <SuccessDialog
              open
              onContinue={() => setShowDeletedDialog(false)}
              title="Portfolio deleted"
              description="The portfolio has been removed from your active portfolios."
            />
          )}

          {showUpdatedDialog && (
            <SuccessDialog
              open
              onContinue={() => setShowUpdatedDialog(false)}
              title="Portfolio updated"
              description="Your portfolio details have been saved."
            />
          )}

          {deleteError && (
            <p className="portfolio-page-error" role="alert">
              {deleteError}
            </p>
          )}

          {loadState === "loading" ? (
            <p className="portfolio-page-status" role="status">Loading...</p>
          ) : loadState === "error" ? (
            <div className="portfolio-page-error" role="alert">
              <p>
                {isUnauthorized
                  ? "Your session is no longer available. Sign in again to view your portfolios."
                  : loadError?.body.description ?? "Unable to load portfolios. Please try again."}
              </p>
              {isUnauthorized ? (
                <a className="portfolio-secondary-link" href="/">Back to sign in</a>
              ) : (
                <button
                  className="portfolio-secondary-button"
                  type="button"
                  onClick={() => setRetryCount((count) => count + 1)}
                >
                  Try again
                </button>
              )}
            </div>
          ) : portfolios.length === 0 ? (
            <div className="portfolio-empty-state" role="status">
              <span className="portfolio-empty-mark" aria-hidden="true">T</span>
              <h3>No portfolios yet</h3>
              <p>Create a portfolio to start organizing your investments.</p>
            </div>
          ) : (
            <div className="portfolio-grid">
              {portfolios.map((portfolio) => {
                const valuation = valuations[portfolio.id];
                const unrealizedProfitLossRatio =
                  valuation?.status === "ready" && valuation.acquisitionCost > 0
                    ? valuation.amount / valuation.acquisitionCost
                    : null;
                const hasPortfolioDetails = Boolean(
                  portfolio.riskProfile || portfolio.investmentHorizon || portfolio.strategyType,
                );
                return (
                <article className="portfolio-card" key={portfolio.id}>
                  <div className="portfolio-card-heading">
                    <div className="portfolio-card-identity">
                      <h3>{portfolio.name}</h3>
                      <span className="portfolio-currency">{portfolio.baseCurrency}</span>
                    </div>
                    <div className="portfolio-card-actions">
                      <a
                        className="portfolio-view-button"
                        href={`/portfolios/${portfolio.id}`}
                        aria-label={`View details for ${portfolio.name}`}
                      >
                        View
                      </a>
                      <button
                        className="portfolio-edit-button"
                        disabled={pendingDeletes.has(portfolio.id)}
                        onClick={() => setEditingPortfolio(portfolio)}
                        type="button"
                      >
                        Update
                      </button>
                      <button
                        className="portfolio-delete-button"
                        disabled={pendingDeletes.has(portfolio.id)}
                        onClick={() => void handleDelete(portfolio)}
                        type="button"
                      >
                        {pendingDeletes.has(portfolio.id) ? "Deleting..." : "Delete"}
                      </button>
                    </div>
                  </div>
                  {portfolio.description && <p className="portfolio-card-description">{portfolio.description}</p>}
                  <div className={`portfolio-card-content${hasPortfolioDetails ? " has-details" : ""}`}>
                    <dl className="portfolio-card-valuation">
                      <div>
                        <dt>Latest unrealized profit/loss</dt>
                        <dd className={valuation?.status === "ready" ? "portfolio-card-pl" : undefined}>
                          {valuation?.status === "ready"
                            ? `${formatFinancialNumber(valuation.amount)} ${valuation.currency}`
                            : valuation?.status === "error"
                              ? "Unable to load valuation"
                              : valuation?.status === "empty"
                                ? "No valuation points"
                                : "Loading valuation..."}
                        </dd>
                      </div>
                      <div>
                        <dt>Unrealized P/L (%)</dt>
                        <dd
                          className={
                            unrealizedProfitLossRatio !== null && Number.isFinite(unrealizedProfitLossRatio)
                              ? unrealizedProfitLossRatio > 0
                                ? "portfolio-card-pl-positive"
                                : unrealizedProfitLossRatio < 0
                                  ? "portfolio-card-pl-negative"
                                  : undefined
                              : undefined
                          }
                        >
                          {unrealizedProfitLossRatio !== null && Number.isFinite(unrealizedProfitLossRatio)
                            ? unrealizedProfitLossPercentFormat.format(unrealizedProfitLossRatio)
                            : "\u2014"}
                        </dd>
                      </div>
                      {valuation?.status === "ready" && (
                        <div>
                          <dt>Valued at</dt>
                          <dd>
                            <time dateTime={valuation.timestamp}>
                              {new Intl.DateTimeFormat(undefined, {
                                year: "numeric",
                                month: "short",
                                day: "numeric",
                                hour: "numeric",
                                minute: "2-digit",
                                second: "2-digit",
                                timeZoneName: "short",
                              }).format(new Date(valuation.timestamp))}
                            </time>
                          </dd>
                        </div>
                      )}
                    </dl>
                    {hasPortfolioDetails && (
                      <dl className="portfolio-card-details">
                        {portfolio.riskProfile && (
                          <div><dt>Risk profile</dt><dd>{portfolio.riskProfile}</dd></div>
                        )}
                        {portfolio.investmentHorizon && (
                          <div><dt>Horizon</dt><dd>{portfolio.investmentHorizon}</dd></div>
                        )}
                        {portfolio.strategyType && (
                          <div><dt>Strategy</dt><dd>{portfolio.strategyType}</dd></div>
                        )}
                      </dl>
                    )}
                  </div>
                </article>
                );
              })}
            </div>
          )}
        </section>
      </div>
    </main>
  );
}
