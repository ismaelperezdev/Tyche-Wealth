import { useMemo } from "react";
import type {
  PortfolioValuation,
  PortfolioValuationPoint,
} from "../../features/portfolio/api/portfolioApi";
import TimeSeriesChart from "./TimeSeriesChart";
import { formatFinancialNumber } from "../../shared/formatters";

const timestampFormat = new Intl.DateTimeFormat("en", {
  year: "numeric",
  month: "short",
  day: "numeric",
  hour: "numeric",
  minute: "2-digit",
  second: "2-digit",
  timeZoneName: "short",
});

function timestampLabel(timestamp: string): string {
  return timestampFormat.format(new Date(timestamp));
}

function Timestamp({ value }: { value: string }) {
  return <time dateTime={value} title={value}>{timestampLabel(value)}</time>;
}

function profitLossLabel(point: PortfolioValuationPoint, currency: string): string {
  const value = point.unrealizedProfitLoss;
  return `${value > 0 ? "+" : ""}${formatFinancialNumber(value)} ${currency}`;
}

function PriceObservations({ point }: { point: PortfolioValuationPoint }) {
  if (point.priceObservations.length === 0) {
    return <p>No price observations for this point.</p>;
  }
  return (
    <>
      <p>Price observations</p>
      <ul className="detail-chart-observations">
        {point.priceObservations.map(({ symbol, source, capturedAt }, index) => (
          <li key={index}>
            <strong>{symbol}</strong>
            <span className="detail-chart-source">{source}</span>
            <span>Captured <Timestamp value={capturedAt} /></span>
          </li>
        ))}
      </ul>
    </>
  );
}

export default function ValuationChart({ valuation }: { valuation: PortfolioValuation }) {
  const points = useMemo(() => {
    const occurrences = new Map<string, number>();
    return valuation.points.map((point) => {
      const occurrence = occurrences.get(point.timestamp) ?? 0;
      occurrences.set(point.timestamp, occurrence + 1);
      return {
        id: `${point.timestamp}/${occurrence}`,
        timestamp: point.timestamp,
        value: point.unrealizedProfitLoss,
        valuation: point,
      };
    });
  }, [valuation.points]);
  const currency = valuation.baseCurrency;
  if (points.length === 0) {
    return <p className="detail-muted" role="status">No valuation points are available for this portfolio.</p>;
  }
  if (points.length === 1) {
    const point = points[0].valuation;
    return (
      <div className="detail-single-point" role="status">
        <span>One valuation point · <Timestamp value={point.timestamp} /></span>
        <div>Unrealized profit/loss: <strong>{profitLossLabel(point, currency)}</strong></div>
        <PriceObservations point={point} />
      </div>
    );
  }
  return (
    <TimeSeriesChart
      points={points}
      title="Historical unrealized profit or loss"
      description={`A line connecting all ${points.length} valuation points at their recorded times. Values are in ${currency}.`}
      inspectorLabel="Inspect valuation point"
      describePoint={({ valuation: point }) =>
        `${timestampLabel(point.timestamp)}, unrealized profit/loss ${profitLossLabel(point, currency)}`
      }
      renderPoint={({ valuation: point }) => (
        <>
          <p><Timestamp value={point.timestamp} /></p>
          <p>Unrealized profit/loss: <strong>{profitLossLabel(point, currency)}</strong></p>
          <PriceObservations point={point} />
        </>
      )}
      renderCaption={(first, last) => (
        <>
          <div>Latest unrealized profit/loss: <strong>{profitLossLabel(last.valuation, currency)}</strong> on <Timestamp value={last.timestamp} /></div>
          <div>From <Timestamp value={first.timestamp} /></div>
        </>
      )}
    />
  );
}
