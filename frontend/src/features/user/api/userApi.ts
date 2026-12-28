import type { HttpApiError } from "../../../shared/api/HttpApiError";
import { apiFetch, responsePayload, toHttpApiError } from "../../../shared/api/apiFetch";

const CURRENT_USER_URL = "/api/user/me";
const TRUSTED_DEVICES_URL = `${CURRENT_USER_URL}/trusted-devices`;

export interface CurrentUser {
  id: number;
  email: string;
  username: string;
  createdAt: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isCurrentUser(value: unknown): value is CurrentUser {
  return (
    isRecord(value) &&
    typeof value.id === "number" &&
    typeof value.email === "string" &&
    typeof value.username === "string" &&
    typeof value.createdAt === "string"
  );
}

export async function getCurrentUser(signal?: AbortSignal): Promise<CurrentUser> {
  const response = await apiFetch(CURRENT_USER_URL, { signal });
  const payload = await responsePayload(response);

  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (!isCurrentUser(payload)) throw { status: 502, body: {} } satisfies HttpApiError;
  return payload;
}

export interface TrustedDevice {
  id: number;
  createdAt: string;
  lastUsedAt: string;
  expiresAt: string;
}

export interface UpdateUsernameRequest {
  username: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmNewPassword: string;
}

async function mutateUser(
  url: string,
  method: "PATCH" | "DELETE",
  expectedStatus: number,
  body?: unknown,
): Promise<unknown> {
  const response = await apiFetch(
    url,
    {
      method,
      headers: body === undefined ? undefined : { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    },
    { csrf: true },
  );
  const payload = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (response.status !== expectedStatus) throw { status: 502, body: {} } satisfies HttpApiError;
  return payload;
}

export async function updateUsername(request: UpdateUsernameRequest): Promise<CurrentUser> {
  const payload = await mutateUser(CURRENT_USER_URL, "PATCH", 200, request);
  if (!isCurrentUser(payload)) throw { status: 502, body: {} } satisfies HttpApiError;
  return payload;
}

export async function changePassword(request: ChangePasswordRequest): Promise<void> {
  await mutateUser(`${CURRENT_USER_URL}/password`, "PATCH", 204, request);
}

export async function deleteCurrentUser(): Promise<void> {
  await mutateUser(CURRENT_USER_URL, "DELETE", 204);
}

export async function getTrustedDevices(signal?: AbortSignal): Promise<TrustedDevice[]> {
  const response = await apiFetch(TRUSTED_DEVICES_URL, { signal });
  const payload = await responsePayload(response);
  if (!response.ok) throw toHttpApiError(response.status, payload);
  if (
    !Array.isArray(payload) ||
    !payload.every(
      (device) =>
        isRecord(device) &&
        typeof device.id === "number" &&
        typeof device.createdAt === "string" &&
        typeof device.lastUsedAt === "string" &&
        typeof device.expiresAt === "string",
    )
  ) {
    throw { status: 502, body: {} } satisfies HttpApiError;
  }
  return payload;
}

export async function revokeTrustedDevice(deviceId: number): Promise<void> {
  await mutateUser(`${TRUSTED_DEVICES_URL}/${deviceId}`, "DELETE", 204);
}
