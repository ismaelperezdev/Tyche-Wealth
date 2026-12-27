import { useEffect, useId, useMemo, useState } from "react";
import {
  getAssetPriceHistory,
  getLatestAssetPrice,
  type AssetMarketQuote,
  type AssetMarketDataSelection,
  type AssetPriceCheckpoint,
} from "../../features/portfolio/api/portfolioApi";
import TimeSeriesChart, { type TimeSeriesPoint } from "./TimeSeriesChart";

const prices = new Intl.NumberFormat("es-ES", {
  style: "currency",
  currency: "EUR",
  maximumFractionDigits: 3,
});
const timestamps = new Intl.DateTimeFormat("en", {
  dateStyle: "medium",
  timeStyle: "long",
});

type MarketDataState<T> =
  | { status: "loading" | "error" }
  | { status: "ready"; data: T };

function useAssetMarketData<T>(
  read: (asset: AssetMarketDataSelection, signal: AbortSignal) => Promise<T>,
  assetId: number,
  portfolioId: number,
  symbol: string,
) {
  const [state, setState] = useState<MarketDataState<T>>({ status: "loading" });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    void read({ assetId, portfolioId, symbol }, controller.signal).then(
      (data) => {
        if (!controller.signal.aborted) setState({ status: "ready", data });
      },
      () => {
        if (!controller.signal.aborted) setState({ status: "error" });
      },
    );
    return () => controller.abort();
  }, [read, assetId, portfolioId, symbol, attempt]);

  function retry() {
    setState({ status: "loading" });
    setAttempt((count) => count + 1);
  }

  return { state, retry };
}

function PriceTimestamp({ capturedAt }: { capturedAt: string }) {
  return (
    <time dateTime={capturedAt} title={capturedAt}>{timestamps.format(Date.parse(capturedAt))}</time>
  );
}

function instantKey(capturedAt: string) {
  const second = Math.floor(Date.parse(capturedAt) / 1000);
  const fraction = /\.(\d+)(?:Z|[+-]\d{2}:\d{2})$/i.exec(capturedAt)?.[1] ?? "";
  return `${second}.${fraction.padEnd(9, "0")}`;
}

type PriceHistoryPoint = TimeSeriesPoint & { latest?: boolean };

function pointLabel(point: PriceHistoryPoint) {
  if (point.latest) return "Latest market price";
  if (point.marker) return "Historical checkpoint and latest market price";
  return "Historical checkpoint";
}

function PriceHistoryChart({
  checkpoints,
  latest,
}: {
  checkpoints: AssetPriceCheckpoint[];
  latest: AssetMarketQuote | null;
}) {
  const { points, matchingIndex } = useMemo(() => {
    const instant = latest ? instantKey(latest.capturedAt) : null;
    const matchingIndex = latest
      ? checkpoints.findIndex(({ price, capturedAt }) =>
        price === latest.marketPrice && instantKey(capturedAt) === instant,
      )
      : -1;
    const points = checkpoints.map<PriceHistoryPoint>(({ price, capturedAt }, index) => ({
      id: `checkpoint-${index}`,
      timestamp: capturedAt,
      value: price,
      marker: index === matchingIndex ? "diamond" : undefined,
    }));
    if (latest && matchingIndex < 0) {
      points.push({
        id: "latest",
        timestamp: latest.capturedAt,
        value: latest.marketPrice,
        marker: "diamond",
        latest: true,
      });
    }
    return { points, matchingIndex };
  }, [checkpoints, latest]);

  return (
    <TimeSeriesChart
      points={points}
      title={`Price in EUR: ${checkpoints.length} historical checkpoints${latest ? " and the latest market price" : ""}`}
      inspectorLabel="Inspect price point"
      describePoint={(point) =>
        `${pointLabel(point)}, ${prices.format(point.value)}, ${timestamps.format(Date.parse(point.timestamp))}`
      }
      renderPoint={(point) => (
        <>
          <p><PriceTimestamp capturedAt={point.timestamp} /></p>
          <p>Market price: <strong>{prices.format(point.value)}</strong></p>
          <p><span className="detail-chart-source">{pointLabel(point)}</span></p>
        </>
      )}
      legend={{
        series: checkpoints.length ? `Historical ${checkpoints.length === 1 ? "checkpoint" : "checkpoints"}` : undefined,
        diamond: latest
          ? matchingIndex >= 0 ? "Latest market price (matches a checkpoint)" : "Latest market price, connected in time order"
          : undefined,
      }}
    />
  );
}

export default function AssetPriceHistory({
  assetId,
  portfolioId,
  symbol,
}: AssetMarketDataSelection) {
  const headingId = useId();
  const history = useAssetMarketData(getAssetPriceHistory, assetId, portfolioId, symbol);
  const latest = useAssetMarketData(getLatestAssetPrice, assetId, portfolioId, symbol);
  const checkpoints = history.state.status === "ready" ? history.state.data : [];
  const quote = latest.state.status === "ready" ? latest.state.data : null;

  return (
    <section className="detail-price-history" aria-labelledby={headingId}>
      <h3 className="detail-price-title" id={headingId}>Price history</h3>
      <p className="detail-muted detail-price-context">
        {symbol} · EUR · Only checkpoints captured since this asset was added are shown.
      </p>
      {history.state.status === "loading" && <p role="status">Loading price history…</p>}
      {history.state.status === "error" && (
        <div className="detail-price-message">
          <p role="alert">Unable to load price history.</p>
          <button type="button" className="portfolio-secondary-button" onClick={history.retry}>Retry price history</button>
        </div>
      )}
      {history.state.status === "ready" && checkpoints.length === 0 && (
        <p role="status">No price history available yet.</p>
      )}
      {(checkpoints.length > 0 || quote) && <PriceHistoryChart checkpoints={checkpoints} latest={quote} />}
      <div className="detail-price-latest">
        {latest.state.status === "loading" && <p role="status">Loading latest market price…</p>}
        {latest.state.status === "error" && (
          <div className="detail-price-message">
            <p role="alert">Unable to load the latest market price.</p>
            <button type="button" className="portfolio-secondary-button" onClick={latest.retry}>Retry latest price</button>
          </div>
        )}
        {latest.state.status === "ready" && (
          quote ? (
            <p role="status">
              Latest market price: <strong>{prices.format(quote.marketPrice)}</strong> on <PriceTimestamp capturedAt={quote.capturedAt} />
            </p>
          ) : <p role="status">No latest market price available.</p>
        )}
      </div>
    </section>
  );
}
