import React, { useEffect, useState } from "react";
import "./index.css";
import CustomerWidget from "./pages/CustomerWidget";
import AgentConsole from "./pages/AgentConsole";
import SupervisorDashboard from "./pages/SupervisorDashboard";
import { useAuth } from "./hooks/useAuth";

/** Root view: a tabbed trio of customer, agent, and supervisor UIs. */
export default function App() {
  const { role, token, login, logout } = useAuth();
  const [view, setView] = useState<"customer" | "agent" | "supervisor">("customer");

  useEffect(() => {
    if (!role) {
      // Show a simple auth block until the token cookie is set
      return;
    }
  }, [role]);

  return (
    <div className="App">
      <header className="flex justify-between items-center p-4 bg-white border-b border-solid border-b-1 border-gray-300">
        <h1 className="text-xl font-medium">Contact Center Router</h1>
        <div className="flex items-center gap-3">
          {role === "supervisor" && (
            <button onClick={logout} className="px-3 py-1 bg-red-100 text-red-800 rounded">
              Sign out (supervisor)
            </button>
          )}
          {role === "agent" && (
            <button onClick={logout} className="px-3 py-1 bg-green-100 text-green-800 rounded">
              Sign out (agent)
            </button>
          )}
          {role === "customer" && (
            <button onClick={logout} className="px-3 py-1 bg-blue-100 text-blue-800 rounded">
              Sign out (customer)
            </button>
          )}
          {!role && (
            <button onClick={login} className="px-3 py-1 bg-jade-600 text-white rounded">
              Sign in
            </button>
          )}
        </div>
      </header>

      <nav className="flex border-t border-solid border-t-1 border-gray-300">
        <button
          className={view === "customer" ? "bg-jade-100 text-jade-600 px-4 py-2" : "text-gray-600 px-4 py-2 hover:bg-jade-50"}
          onClick={() => setView("customer")}
        >
          Customer
        </button>
        <button
          className={view === "agent" ? "bg-jade-100 text-jade-600 px-4 py-2" : "text-gray-600 px-4 py-2 hover:bg-jade-50"}
          onClick={() => setView("agent")}
        >
          Agent
        </button>
        <button
          className={view === "supervisor" ? "bg-jade-100 text-jade-600 px-4 py-2" : "text-gray-600 px-4 py-2 hover:bg-jade-50"}
          onClick={() => setView("supervisor")}
        >
          Supervisor
        </button>
      </nav>

      <main className="p-6">
        {view === "customer" && <CustomerWidget />}
        {view === "agent" && <AgentConsole />}
        {view === "supervisor" && <SupervisorDashboard />}
      </main>
    </div>
  );
}