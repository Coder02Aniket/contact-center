import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { authApi } from "../api/auth";
import { configureRefresh, setAccessToken } from "../api/http";
import type { User } from "../api/types";

type Status = "loading" | "anonymous" | "authenticated";

export interface Auth {
  status: Status;
  user: User | null;
  token: string | null;
  login: (email: string, password: string) => Promise<User>;
  register: (email: string, password: string, displayName?: string) => Promise<User>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<Auth | null>(null);

/**
 * Session state for the whole app.
 *
 * On boot the only thing the browser still holds is the httpOnly refresh cookie, so the
 * first act is a refresh call: it either returns an access token (and the session is
 * restored) or 401 (and the user is anonymous). The access token itself stays in memory.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<Status>("loading");
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    configureRefresh(async () => {
      try {
        const response = await authApi.refresh();
        setAccessToken(response.accessToken);
        if (!cancelled) {
          setToken(response.accessToken);
        }
        return response.accessToken;
      } catch {
        setAccessToken(null);
        if (!cancelled) {
          setToken(null);
          setUser(null);
          setStatus("anonymous");
        }
        return null;
      }
    });

    void (async () => {
      try {
        const response = await authApi.refresh();
        setAccessToken(response.accessToken);
        const me = await authApi.me();
        if (cancelled) {
          return;
        }
        setToken(response.accessToken);
        setUser(me);
        setStatus("authenticated");
      } catch {
        if (cancelled) {
          return;
        }
        setAccessToken(null);
        setToken(null);
        setUser(null);
        setStatus("anonymous");
      }
    })();

    return () => {
      cancelled = true;
      configureRefresh(null);
    };
  }, []);

  const adopt = useCallback(async (issued: string) => {
    setAccessToken(issued);
    try {
      const me = await authApi.me();
      setToken(issued);
      setUser(me);
      setStatus("authenticated");
      return me;
    } catch (error) {
      setAccessToken(null);
      throw error;
    }
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      const response = await authApi.login(email, password);
      return adopt(response.accessToken);
    },
    [adopt],
  );

  const register = useCallback(
    async (email: string, password: string, displayName?: string) => {
      const response = await authApi.register(email, password, displayName);
      return adopt(response.accessToken);
    },
    [adopt],
  );

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      setAccessToken(null);
      setToken(null);
      setUser(null);
      setStatus("anonymous");
    }
  }, []);

  const value = useMemo<Auth>(
    () => ({ status, user, token, login, register, logout }),
    [status, user, token, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): Auth {
  const auth = useContext(AuthContext);
  if (!auth) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return auth;
}

export function homePath(role: User["role"]): string {
  switch (role) {
    case "CUSTOMER":
      return "/";
    case "AGENT":
      return "/agent";
    case "SUPERVISOR":
      return "/supervisor";
  }
}
