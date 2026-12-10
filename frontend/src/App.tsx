import { useRef, type ReactNode } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider, useAuth } from "./auth/AuthProvider";
import { RequireRole } from "./auth/RequireRole";
import { AgentConsole } from "./pages/AgentConsole";
import { CustomerWidget } from "./pages/CustomerWidget";
import { LoginPage } from "./pages/LoginPage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { SupervisorBoard } from "./pages/SupervisorBoard";
import { RealtimeProvider } from "./realtime/RealtimeProvider";

/**
 * One socket per signed-in session. The token is captured on the first authenticated
 * render on purpose: a refresh replaces the REST token, but remounting the provider would
 * drop the agent's rail and every open transcript.
 */
function RealtimeGate({ children }: { children: ReactNode }) {
  const { token } = useAuth();
  const initialToken = useRef(token);
  if (!initialToken.current) {
    return null;
  }
  return <RealtimeProvider token={initialToken.current}>{children}</RealtimeProvider>;
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/"
            element={
              <RequireRole role="CUSTOMER">
                <RealtimeGate>
                  <CustomerWidget />
                </RealtimeGate>
              </RequireRole>
            }
          />
          <Route
            path="/agent"
            element={
              <RequireRole role="AGENT">
                <RealtimeGate>
                  <AgentConsole />
                </RealtimeGate>
              </RequireRole>
            }
          />
          <Route
            path="/supervisor"
            element={
              <RequireRole role="SUPERVISOR">
                <RealtimeGate>
                  <SupervisorBoard />
                </RealtimeGate>
              </RequireRole>
            }
          />
          <Route path="/home" element={<Navigate to="/" replace />} />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
