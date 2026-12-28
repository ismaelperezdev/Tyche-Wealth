import type { HttpApiError } from "../../../shared/api/HttpApiError";
import { apiFetch, responsePayload, toHttpApiError } from "../../../shared/api/apiFetch";
import { normalizeDecimalString } from "../../../shared/decimal";

const PORTFOLIOS_URL = "/api/portfolio/me";
const MARKET_DATA_URL = "/api/portfolio/market-data";
const PAGE_SIZE = 10;

export interface Portfolio {
  id: number;
  name: string;
  description?: string | null;
  baseCurrency: string;
  riskProfile?: string | null;
  investmentHorizon?: string | null;
  strategyType?: string | null;
  maxRisk?: number | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreatePortfolioRequest {
  name: string;
  description?: string;
  baseCurrency: string;
  riskProfile?: string;
  investmentHorizon?: string;
  strategyType?: string;
  maxRisk?: number;
}

export interface UpdatePortfolioRequest {
  name: string;
  description?: string | null;
  baseCurrency?: string | null;
  riskProfile?: string | null;
  investmentHorizon?: string | null;
  strategyType?: string | null;
  maxRisk?: number | null;
}

export interface PortfolioListResponse {
  portfolios: Portfolio[];
  totalCount: number;
}

export interface PortfolioValuationPriceObservation {
  symbol: string;
  source: string;
  capturedAt: string;
}

export interface PortfolioValuationPoint {
  timestamp: string;
  unrealizedProfitLoss: number;
  acquisitionCost: number;
  priceObservations: PortfolioValuationPriceObservation[];
}

export interface PortfolioValuation {
  baseCurrency: string;
  points: PortfolioValuationPoint[];
  fxRates: unknown[];
}

export interface Asset {
  id: number;
  currency: string;
  name: string;
  symbol: string;
  assetType: string;
  quantity: string;
  averagePrice: string;
  createdAt: string;
  updatedAt: string;
}

export interface AssetMarketDataSelection {
  assetId: number;
  portfolioId: number;
  symbol: string;
}

export interface AssetPriceCheckpoint extends AssetMarketDataSelection {
  price: number;
  capturedAt: string;
  bucketStart: string;
}

export interface AssetMarketQuote {
  marketPrice: number;
  capturedAt: string;
}

type AssetMarketPrice = AssetMarketDataSelection & {
  quantity: string;
  averagePrice: string;
} & (AssetMarketQuote | { marketPrice: null; capturedAt: null });

export type AssetType = "STOCK" | "ETF" | "CRYPTO" | "BOND" | "COMMODITY" | "FOREX" | "OTHER";

export interface AssetCreateRequest {
  name: string;
  symbol: string;
  assetType: AssetType;
  quantity: string;
  averagePrice: string;
  currency: string;
}

export type AssetUpdateRequest = Partial<AssetCreateRequest>;

export interface AssetPage {
  assets: Asset[];
  page: number;
  limit: number;
  totalCount: number;
  hasNext: boolean;
}

const ASSET_TYPES: readonly AssetType[] = [
  "STOCK",
  "ETF",
  "CRYPTO",
  "BOND",
  "COMMODITY",
  "FOREX",
  "OTHER",
];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isOptionalString(value: unknown): boolean {
  return value === undefined || value === null || typeof value === "string";
}

function isPortfolio(value: unknown): value is Portfolio {
  return (
    isRecord(value) &&
    Number.isInteger(value.id) &&
    (value.id as number) > 0 &&
    typeof value.name === "string" &&
    typeof value.baseCurrency === "string" &&
    isOptionalString(value.description) &&
    isOptionalString(value.riskProfile) &&
    isOptionalString(value.investmentHorizon) &&
    isOptionalString(value.strategyType) &&
    isOptionalString(value.createdAt) &&
    isOptionalString(value.updatedAt) &&
    (value.maxRisk === undefined ||
      value.maxRisk === null ||
      (typeof value.maxRisk === "number" && Number.isFinite(value.maxRisk)))
  );
}

function isAsset(value: unknown): value is Asset {
  return (
    isRecord(value) &&
    Number.isInteger(value.id) &&
    (value.id as number) > 0 &&
    typeof value.currency === "string" &&
    typeof value.name === "string" &&
    typeof value.symbol === "string" &&
    typeof value.assetType === "string" &&
    ASSET_TYPES.includes(value.assetType as AssetType) &&
    isAssetDecimal(value.quantity, 11, 8) &&
    isAssetDecimal(value.averagePrice, 15, 4) &&
    typeof value.createdAt === "string" &&
    typeof value.updatedAt === "string"
  );
}

function isAssetDecimal(value: unknown, maxIntegerDigits: number, maxFractionDigits: number): value is string {
  if (typeof value !== "string") return false;
  const normalized = normalizeDecimalString(value);
  if (normalized === null) return false;
  const match = /^(0|[1-9]\d*)(?:\.(\d+))?$/.exec(normalized);
  return match !== null &&
    match[1].length <= maxIntegerDigits &&
    (match[2]?.length ?? 0) <= maxFractionDigits;
}

function invalidResponse(): HttpApiError {
  return { status: 502, body: {} };
}

function isInstant(value: unknown): value is string {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?Z$/.test(value)) {
    return false;
  }
  const timestamp = Date.parse(value);
  return Number.isFinite(timestamp) &&
    new Date(timestamp).toISOString().slice(0, 19) === value.slice(0, 19);
}

function isFiniteNumber(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value);
}

function isSelectedAsset(
  value: unknown,
  expected: AssetMarketDataSelection,
): value is Record<string, unknown> & AssetMarketDataSelection {
  return isRecord(value) &&
    value.assetId === expected.assetId &&
    value.portfolioId === expected.portfolioId &&
    value.symbol === expected.symbol;
}

function isValuationPriceObservation(value: unknown): value is PortfolioValuationPriceObservation {
  return (
    isRecord(value) &&
    typeof value.symbol === "string" &&
    value.symbol.trim().length > 0 &&
    typeof value.source === "string" &&
    value.source.trim().length > 0 &&
    isInstant(value.capturedAt)
  );
}

function isValuationPoint(value: unknown): value is PortfolioValuationPoint {
  return (
    isRecord(value) &&
    typeof value.timestamp === "string" &&
    Number.isFinite(Date.parse(value.timestamp)) &&
    typeof value.unrealizedProfitLoss === "number" &&
    Number.isFinite(value.unrealizedProfitLoss) &&
    typeof value.acquisitionCost === "number" &&
    Number.isFinite(value.acquisitionCost) &&
    Array.isArray(value.priceObservations) &&
    value.priceObservations.every(isValuationPriceObservation)
  );
}

export async function listPortfolios(signal?: AbortSignal): Promise<PortfolioListResponse> {
  const response = await apiFetch(
    PORTFOLIOS_URL + "?page=0&limit=" + PAGE_SIZE,
    { signal },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (!Array.isArray(payload) || !payload.every(isPortfolio)) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }

  const countHeader = response.headers.get("X-Total-Count");
  const totalCount = countHeader === null ? payload.length : Number(countHeader);
  if (!Number.isInteger(totalCount) || totalCount < 0) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  return { portfolios: payload, totalCount };
}

export async function createPortfolio(
  request: CreatePortfolioRequest,
): Promise<Portfolio> {
  const response = await apiFetch(
    PORTFOLIOS_URL,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request),
    },
    { csrf: true },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== 201 || !isPortfolio(payload)) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  return payload;
}

export async function updatePortfolio(
  portfolioId: number,
  request: UpdatePortfolioRequest,
): Promise<Portfolio> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}`,
    {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request),
    },
    { csrf: true },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== 200 || !isPortfolio(payload)) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  return payload;
}

export async function deletePortfolio(portfolioId: number): Promise<void> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}`,
    { method: "DELETE" },
    { csrf: true },
  );
  if (!response.ok) {
    const payload: unknown = await responsePayload(response);
    throw toHttpApiError(response.status, payload);
  }
  if (response.status !== 204) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
}

export async function getPortfolioValuation(
  portfolioId: number,
  signal?: AbortSignal,
  range?: { from?: string; to?: string },
): Promise<PortfolioValuation> {
  const query = new URLSearchParams();
  if (range?.from) query.set("from", range.from);
  if (range?.to) query.set("to", range.to);
  const suffix = query.size ? `?${query.toString()}` : "";
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}/valuation${suffix}`,
    { signal },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    !isRecord(payload) ||
    typeof payload.baseCurrency !== "string" ||
    !Array.isArray(payload.points) ||
    !payload.points.every(isValuationPoint) ||
    !Array.isArray(payload.fxRates)
  ) {
    throw invalidResponse();
  }
  return { baseCurrency: payload.baseCurrency, points: payload.points, fxRates: payload.fxRates };
}

export async function getAssetPriceHistory(
  expected: AssetMarketDataSelection,
  signal: AbortSignal,
): Promise<AssetPriceCheckpoint[]> {
  const response = await apiFetch(`${MARKET_DATA_URL}/history?assetIds=${expected.assetId}`, { signal });
  const payload = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    !Array.isArray(payload) ||
    !payload.every((value: unknown): value is AssetPriceCheckpoint =>
      isSelectedAsset(value, expected) &&
      isFiniteNumber(value.price) &&
      isInstant(value.capturedAt) &&
      isInstant(value.bucketStart),
    )
  ) {
    throw invalidResponse();
  }
  return payload;
}

export async function getLatestAssetPrice(
  expected: AssetMarketDataSelection,
  signal: AbortSignal,
): Promise<AssetMarketQuote | null> {
  const response = await apiFetch(`${MARKET_DATA_URL}/latest?assetIds=${expected.assetId}`, { signal });
  const payload = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    !Array.isArray(payload) ||
    payload.length > 1 ||
    !payload.every((value: unknown): value is AssetMarketPrice =>
      isSelectedAsset(value, expected) &&
      isAssetDecimal(value.quantity, 11, 8) &&
      isAssetDecimal(value.averagePrice, 15, 4) &&
      ((isFiniteNumber(value.marketPrice) && isInstant(value.capturedAt)) ||
        (value.marketPrice === null && value.capturedAt === null)),
    )
  ) {
    throw invalidResponse();
  }
  const quote = payload[0];
  return quote && quote.marketPrice !== null
    ? { marketPrice: quote.marketPrice, capturedAt: quote.capturedAt }
    : null;
}

export async function getPortfolio(
  portfolioId: number,
  signal?: AbortSignal,
): Promise<Portfolio> {
  const response = await apiFetch(`${PORTFOLIOS_URL}/${portfolioId}`, { signal });
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    response.status !== 200 ||
    !isPortfolio(payload) ||
    typeof payload.createdAt !== "string" ||
    !Number.isFinite(Date.parse(payload.createdAt)) ||
    typeof payload.updatedAt !== "string" ||
    !Number.isFinite(Date.parse(payload.updatedAt))
  ) {
    throw invalidResponse();
  }
  return payload;
}

export async function listAssets(
  portfolioId: number,
  page = 0,
  limit = PAGE_SIZE,
  signal?: AbortSignal,
): Promise<AssetPage> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}/assets?page=${page}&limit=${limit}`,
    { signal },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  const totalCount = Number(response.headers.get("X-Total-Count"));
  const responsePage = Number(response.headers.get("X-Page"));
  const responseLimit = Number(response.headers.get("X-Limit"));
  const hasNextHeader = response.headers.get("X-Has-Next");
  if (
    !Array.isArray(payload) ||
    !payload.every(isAsset) ||
    !Number.isInteger(totalCount) ||
    totalCount < 0 ||
    responsePage !== page ||
    responseLimit !== limit ||
    (hasNextHeader !== "true" && hasNextHeader !== "false")
  ) {
    throw invalidResponse();
  }
  return {
    assets: payload,
    page: responsePage,
    limit: responseLimit,
    totalCount,
    hasNext: hasNextHeader === "true",
  };
}

export async function createAsset(
  portfolioId: number,
  request: AssetCreateRequest,
): Promise<Asset> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}/assets`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request),
    },
    { csrf: true },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== 201 || !isAsset(payload)) {
    throw invalidResponse();
  }
  return payload;
}

export async function updateAsset(
  portfolioId: number,
  assetId: number,
  request: AssetUpdateRequest,
): Promise<Asset> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}/assets/${assetId}`,
    {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request),
    },
    { csrf: true },
  );
  const payload: unknown = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== 200 || !isAsset(payload)) throw invalidResponse();
  return payload;
}

export async function deleteAsset(portfolioId: number, assetId: number): Promise<void> {
  const response = await apiFetch(
    `${PORTFOLIOS_URL}/${portfolioId}/assets/${assetId}`,
    { method: "DELETE" },
    { csrf: true },
  );
  if (!response.ok) {
    const payload: unknown = await responsePayload(response);
    throw toHttpApiError(response.status, payload);
  }
  if (response.status !== 204) throw invalidResponse();
}
