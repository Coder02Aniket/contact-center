import { api } from "./http";
import type { TokenResponse, User } from "./types";

export const authApi = {
  login(email: string, password: string): Promise<TokenResponse> {
    return api<TokenResponse>(
      "/api/auth/login",
      { method: "POST", body: JSON.stringify({ email, password }) },
      false,
    );
  },

  register(email: string, password: string, displayName?: string): Promise<TokenResponse> {
    return api<TokenResponse>(
      "/api/auth/register",
      { method: "POST", body: JSON.stringify({ email, password, displayName }) },
      false,
    );
  },

  refresh(): Promise<TokenResponse> {
    return api<TokenResponse>("/api/auth/refresh", { method: "POST" }, false);
  },

  logout(): Promise<void> {
    return api<void>("/api/auth/logout", { method: "POST" }, false);
  },

  me(): Promise<User> {
    return api<User>("/api/me");
  },
};
