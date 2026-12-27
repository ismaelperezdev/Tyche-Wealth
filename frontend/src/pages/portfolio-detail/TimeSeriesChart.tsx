import {
  createChart,
  createSeriesMarkers,
  LineSeries,
  type IChartApi,
  type ISeriesApi,
  type ISeriesMarkersPluginApi,
  type LineData,
  type SeriesMarker,
  type Time,
  type UTCTimestamp,
} from "lightweight-charts";
import { useEffect, useId, useMemo, useRef, useState, type ReactNode } from "react";

export interface TimeSeriesPoint {
  id: string;
  timestamp: string;
  value: number;
  marker?: "diamond";
  isolated?: boolean;
}

interface TimeSeriesChartProps<T extends TimeSeriesPoint> {
  points: readonly T[];
  title: string;
  description?: string;
  inspectorLabel: string;
  describePoint: (point: T) => string;
  renderPoint: (point: T) => ReactNode;
  renderCaption?: (first: T, last: T) => ReactNode;
  legend?: { series?: string; diamond?: string };
}

type PlottedPoint<T> = { point: T; time: UTCTimestamp };

function chartTime(timestamp: string): UTCTimestamp {
  return Math.floor(Date.parse(timestamp) / 1000) as UTCTimestamp;
}

function preciseTime(timestamp: string): number {
  const parsed = Date.parse(timestamp);
  const fraction = /\.(\d+)(?:Z|[+-]\d{2}:\d{2})$/i.exec(timestamp)?.[1];
  return Math.floor(parsed / 1000) * 1000 + (fraction ? Number(`0.${fraction}`) * 1000 : parsed % 1000);
}

export default function TimeSeriesChart<T extends TimeSeriesPoint>({
  points,
  title,
  description,
  inspectorLabel,
  describePoint,
  renderPoint,
  renderCaption,
  legend,
}: TimeSeriesChartProps<T>) {
  const id = useId();
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);
  const historySeriesRef = useRef<ISeriesApi<"Line"> | null>(null);
  const latestMarkersRef = useRef<ISeriesMarkersPluginApi<Time> | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(null);

  const plotted = useMemo(
    () => points.map((point) => ({ point, time: chartTime(point.timestamp) }))
      .sort((a, b) => a.time - b.time || preciseTime(a.point.timestamp) - preciseTime(b.point.timestamp)),
    [points],
  );
  const plottedRef = useRef(plotted);
  plottedRef.current = plotted;
  const lastIndex = plotted.length - 1;
  const selectedIndex = plotted.findIndex(({ point }) => point.id === selectedId);
  const index = selectedIndex >= 0 ? selectedIndex : lastIndex;
  const point = plotted[index]?.point;
  const hasMultiplePoints = lastIndex > 0;
  const history = useMemo(() => plotted.filter(({ point }) => !point.isolated), [plotted]);

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    const chart = createChart(container, {
      autoSize: true,
      height: 145,
      layout: { background: { color: "#1d1c1f" }, textColor: "#aab4bf", attributionLogo: true },
      grid: { vertLines: { visible: false }, horzLines: { color: "#343238" } },
      rightPriceScale: { visible: false, borderVisible: false },
      leftPriceScale: { visible: false, borderVisible: false },
      timeScale: { visible: false, borderVisible: false, fixLeftEdge: true, fixRightEdge: true },
      crosshair: { vertLine: { color: "#c4b2ff", style: 2, width: 1 }, horzLine: { visible: false } },
      handleScroll: { mouseWheel: false, pressedMouseMove: true, horzTouchDrag: true, vertTouchDrag: false },
      handleScale: { mouseWheel: false, pinch: true, axisPressedMouseMove: false },
    });
    const historySeries = chart.addSeries(LineSeries, {
      color: "#a78bfa",
      lineWidth: 3,
      lastValueVisible: false,
      priceLineVisible: false,
      crosshairMarkerVisible: true,
      crosshairMarkerBackgroundColor: "#e0d5ff",
      crosshairMarkerBorderColor: "#282729",
      crosshairMarkerRadius: 5,
    });
    chartRef.current = chart;
    historySeriesRef.current = historySeries;

    const selectAtTime = (time: UTCTimestamp | undefined) => {
      if (time === undefined) return;
      const current = plottedRef.current;
      let match: PlottedPoint<T> | undefined;
      for (const entry of current) if (entry.time === time) match = entry;
      if (match) setSelectedId(match.point.id);
    };
    const onCrosshair = (param: { time?: Time }) =>
      selectAtTime(typeof param.time === "number" ? param.time as UTCTimestamp : undefined);
    const onClick = (param: { time?: Time }) =>
      selectAtTime(typeof param.time === "number" ? param.time as UTCTimestamp : undefined);
    chart.subscribeCrosshairMove(onCrosshair);
    chart.subscribeClick(onClick);

    return () => {
      chart.unsubscribeCrosshairMove(onCrosshair);
      chart.unsubscribeClick(onClick);
      latestMarkersRef.current?.detach();
      latestMarkersRef.current = null;
      chart.remove();
      chartRef.current = null;
      historySeriesRef.current = null;
    };
  }, []);

  useEffect(() => {
    const historySeries = historySeriesRef.current;
    if (!historySeries) return;

    // Lightweight Charts v5 uses second-resolution UTC timestamps. Keep every input
    // point in the accessible inspector; the canvas can only render one point per second.
    // For colliding instants, use the last chronological observation in that second.
    const historicalBySecond = new Map<number, PlottedPoint<T>>();
    for (const entry of plotted) historicalBySecond.set(entry.time, entry);
    const historicalData: LineData<UTCTimestamp>[] = [...historicalBySecond.values()]
      .map(({ point, time }) => ({ time, value: point.value }));
    historySeries.setData(historicalData);

    if (latestMarkersRef.current) {
      latestMarkersRef.current.setMarkers([]);
      latestMarkersRef.current.detach();
    }
    latestMarkersRef.current = null;
    const latest = plotted.find(({ point }) => point.marker === "diamond");
    if (latest) {
      // v5.4.0 marker shapes are circle/square/arrowUp/arrowDown; there is no
      // supported diamond marker. Keep a square rather than positioning a fragile overlay.
      const marker: SeriesMarker<Time> = {
        time: latest.time,
        position: "inBar",
        color: "#efc281",
        shape: "square",
        text: "",
      };
      latestMarkersRef.current = createSeriesMarkers(historySeries, [marker]);
    }
    if (historicalData.length) chartRef.current?.timeScale().fitContent();
  }, [plotted]);

  useEffect(() => {
    const active = plotted[index];
    const chart = chartRef.current;
    const series = historySeriesRef.current;
    if (chart && series && active) {
      chart.setCrosshairPosition(active.point.value, active.time, series);
    }
  }, [index, plotted]);

  if (!point) return null;

  return (
    <figure className="detail-chart">
      <div
        ref={containerRef}
        className="detail-chart-canvas"
        role="img"
        aria-label={title}
        aria-describedby={description ? `${id}-description` : undefined}
        title={title}
      />
      {description && <p className="detail-chart-description" id={`${id}-description`}>{description}</p>}
      <div className="detail-chart-inspector">
        {hasMultiplePoints && (
          <>
            <label htmlFor={`${id}-point`}>{inspectorLabel}</label>
            <input
              id={`${id}-point`}
              type="range"
              min={0}
              max={lastIndex}
              step={1}
              value={index}
              aria-describedby={`${id}-hint`}
              aria-valuetext={`Point ${index + 1} of ${plotted.length}, ${describePoint(point)}`}
              onChange={(event) => setSelectedId(plotted[event.currentTarget.valueAsNumber].point.id)}
            />
            <p id={`${id}-hint`}>Hover over, click, or touch the chart, or use the arrow keys to step through every point.</p>
          </>
        )}
        <div className="detail-chart-point" aria-live="polite">
          {hasMultiplePoints && <p>Point {index + 1} of {plotted.length}</p>}
          {renderPoint(point)}
        </div>
      </div>
      {legend && (
        <ul className="detail-chart-legend" aria-label="Chart legend">
          {legend.series && <li><span className={history.length > 1 ? "detail-legend-line" : "detail-legend-point"} aria-hidden="true" />{legend.series}</li>}
          {legend.diamond && <li><span className="detail-legend-diamond" aria-hidden="true" />{legend.diamond}</li>}
        </ul>
      )}
      {renderCaption && <figcaption>{renderCaption(plotted[0].point, plotted[lastIndex].point)}</figcaption>}
    </figure>
  );
}
