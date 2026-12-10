import { Navigate } from "react-router-dom";
import type { ReactNode } from "react";
import { homePath, useAuth } from "./AuthProvider";
import type { Role } from "../api/types";

/** Route guard: waits for the boot refresh, then sends the visitor where they belong. */
export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const auth = useAuth();

  if (auth.status === "loading") {
    return (
      <div className="auth-page">
        <div className="auth-panel" aria-busy="true" aria-label="Restoring your session">
          <div className="skeleton-row" style={{ width: "55%" }} />
          <div className="skeleton-row" style={{ width: "80%" }} />
          <div className="skeleton-row" style={{ width: "70%" }} />
        </div>
      </div>
    );
  }

  if (auth.status === "anonymous" || !auth.user) {
    return <Navigate to="/login" replace />;
  }

  if (auth.user.role !== role) {
    return <Navigate to={homePath(auth.user.role)} replace />;
  }

  return <>{children}</>;
}
