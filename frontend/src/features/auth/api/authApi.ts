import type { HttpApiError } from "../../../shared/api/HttpApiError";

const REGISTER_URL = "/tyche-wealth/user-service/v1/auth/register";

export interface RegisterRequest {
  email: string;
  username: string;
  password: string;
}

// This is the public response DTO returned by User Service after registration.
export interface RegisterResponse {
  id: number;
  email: string;
  username: string;
  createdAt?: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isRegisterResponse(value: unknown): value is RegisterResponse {
  return (
    isRecord(value) &&
    typeof value.id === "number" &&
    typeof value.email === "string" &&
    typeof value.username === "string" &&
    (value.createdAt === undefined || typeof value.createdAt === "string")
  );
}

function toHttpApiError(status: number, body: unknown): HttpApiError {
  if (!isRecord(body)) return { status, body: {} };

  return {
    status,
    body: {
      code: typeof body.code === "string" ? body.code : undefined,
      type: typeof body.type === "string" ? body.type : undefined,
      description:
        typeof body.description === "string" ? body.description : undefined,
    },
  };
}

export async function registerAccount(
  request: RegisterRequest,
): Promise<RegisterResponse> {
  let response: Response;

  try {
    response = await fetch(REGISTER_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request),
    });
  } catch {
    // A network failure has no HTTP response/status to display.
    throw {
      status: 0,
      body: { description: "Unable to connect. Check your connection and try again." },
    } satisfies HttpApiError;
  }

  let payload: unknown;
  try {
    payload = await response.json();
  } catch {
    payload = undefined;
  }

  if (!response.ok) {
    throw toHttpApiError(response.status, payload);
  }

  if (!isRegisterResponse(payload)) {
    // Don't pass unexpected response data to the UI.
    throw {
      status: 502,
      body: {},
    } satisfies HttpApiError;
  }

  return payload;
}
