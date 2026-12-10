import { Client, type StompSubscription } from "@stomp/stompjs";
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import type { StompError } from "../api/types";

interface Entry {
  subscription: StompSubscription | null;
  handlers: Set<(payload: unknown) => void>;
}

export interface Realtime {
  connected: boolean;
  subscribe: <T>(destination: string, handler: (payload: T) => void) => () => void;
  publish: (destination: string, body: unknown) => boolean;
  lastError: StompError | null;
  clearError: () => void;
}

const RealtimeContext = createContext<Realtime | null>(null);

/**
 * One STOMP connection per signed-in session, shared by every surface.
 *
 * Subscriptions registered before the socket is up are remembered and created on
 * connect, which is what lets a page call `subscribe` during its first render without
 * racing the handshake. Re-subscription after a reconnect is automatic.
 */
export function RealtimeProvider({ token, children }: { token: string; children: ReactNode }) {
  const [connected, setConnected] = useState(false);
  const [lastError, setLastError] = useState<StompError | null>(null);
  const clientRef = useRef<Client | null>(null);
  const entriesRef = useRef(new Map<string, Entry>());

  const drain = useCallback(() => {
    const client = clientRef.current;
    if (!client?.connected) {
      return;
    }
    entriesRef.current.forEach((entry, destination) => {
      if (entry.subscription) {
        return;
      }
      entry.subscription = client.subscribe(destination, (message) => {
        let payload: unknown;
        try {
          payload = JSON.parse(message.body);
        } catch {
          return;
        }
        entry.handlers.forEach((handler) => handler(payload));
      });
    });
  }, []);

  /**
   * A subscription belongs to one socket. On close the old handles are dead, so they must
   * be forgotten before the next connect or `drain` would skip every destination and the
   * reconnected console would go silent while claiming to be live.
   */
  const forgetSubscriptions = useCallback(() => {
    entriesRef.current.forEach((entry) => {
      entry.subscription = null;
    });
  }, []);

  useEffect(() => {
    const protocol = window.location.protocol === "https:" ? "wss" : "ws";
    const client = new Client({
      brokerURL: `${protocol}://${window.location.host}/ws`,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      debug: () => {},
      onConnect: () => {
        forgetSubscriptions();
        setConnected(true);
        drain();
      },
      onDisconnect: () => {
        forgetSubscriptions();
        setConnected(false);
      },
      onWebSocketClose: () => {
        forgetSubscriptions();
        setConnected(false);
      },
      onStompError: (frame) => {
        setConnected(false);
        setLastError({
          code: "STOMP_ERROR",
          message: frame.headers["message"] ?? "The connection was rejected",
          destination: frame.headers["destination"] ?? "",
        });
      },
    });
    client.activate();
    clientRef.current = client;

    return () => {
      forgetSubscriptions();
      clientRef.current = null;
      setConnected(false);
      void client.deactivate();
    };
  }, [token, drain, forgetSubscriptions]);

  const subscribeTo = useCallback(
    <T,>(destination: string, handler: (payload: T) => void) => {
      const entries = entriesRef.current;
      let entry = entries.get(destination);
      if (!entry) {
        entry = { subscription: null, handlers: new Set() };
        entries.set(destination, entry);
      }
      entry.handlers.add(handler as (payload: unknown) => void);
      drain();
      return () => {
        const current = entries.get(destination);
        if (!current) {
          return;
        }
        current.handlers.delete(handler as (payload: unknown) => void);
        if (current.handlers.size === 0) {
          current.subscription?.unsubscribe();
          entries.delete(destination);
        }
      };
    },
    [drain],
  );

  const publish = useCallback((destination: string, body: unknown) => {
    const client = clientRef.current;
    if (!client?.connected) {
      return false;
    }
    client.publish({ destination, body: JSON.stringify(body) });
    return true;
  }, []);

  const clearError = useCallback(() => setLastError(null), []);

  // Server-side rejections arrive here instead of tearing down the session.
  useEffect(() => {
    if (!connected) {
      return;
    }
    return subscribeTo<StompError>("/user/queue/errors", setLastError);
  }, [connected, subscribeTo]);

  const value = useMemo<Realtime>(
    () => ({ connected, subscribe: subscribeTo, publish, lastError, clearError }),
    [connected, subscribeTo, publish, lastError, clearError],
  );

  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>;
}

export function useRealtime(): Realtime {
  const realtime = useContext(RealtimeContext);
  if (!realtime) {
    throw new Error("useRealtime must be used inside RealtimeProvider");
  }
  return realtime;
}
