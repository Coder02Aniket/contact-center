import type { ApiErrorBody, FieldViolation } from "./types";

/**
 * The access token lives in memory for exactly this module. It is never written to
 * localStorage or a readable cookie; the refresh token is an httpOnly cookie the
 * JavaScript cannot see.
 */
let accessToken: string | null = null;
let refreshHandler: (() => Promise<string | null>) | null = null;

export function setAccessToken(token: string | null): void {
  accessToken = token;
}

export function getAccessToken(): string | null {
  return accessToken;
}

/** Installed by AuthProvider so a 401 can refresh once and retry transparently. */
export function configureRefresh(handler: (() => Promise<string | null>) | null): void {
  refreshHandler = handler;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: FieldViolation[];

  constructor(status: number, code: string, message: string, fieldErrors: FieldViolation[] = []) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

async function toApiError(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as ApiErrorBody;
    return new ApiError(
      response.status,
      body.code ?? "ERROR",
      body.message ?? response.statusText,
      body.fieldErrors ?? [],
    );
  } catch {
    return new ApiError(response.status, "ERROR", response.statusText || "Request failed");
  }
}

/**
 * One request helper for every call. `credentials: include` is what sends the refresh
 * cookie to the two auth routes; bearer tokens are added when present.
 */
export async function api<T>(path: string, init: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (accessToken) {
    headers.set("Authorization", `Bearer ${accessToken}`);
  }

  const response = await fetch(path, { ...init, headers, credentials: "include" });

  if (response.status === 401 && retry && refreshHandler) {
    const refreshed = await refreshHandler();
    if (refreshed) {
      return api<T>(path, init, false);
    }
  }

  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
