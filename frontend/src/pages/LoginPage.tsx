import { useState, type FormEvent } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { homePath, useAuth } from "../auth/AuthProvider";
import { describeError } from "../lib/errors";

export function LoginPage() {
  const auth = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (auth.status === "authenticated" && auth.user) {
    return <Navigate to={homePath(auth.user.role)} replace />;
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const user =
        mode === "login"
          ? await auth.login(email.trim(), password)
          : await auth.register(email.trim(), password, displayName.trim() || undefined);
      navigate(homePath(user.role), { replace: true });
    } catch (caught) {
      setError(describeError(caught));
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="auth-page">
      <div className="auth-panel">
        <div className="auth-panel__head">
          <h1 className="t-title">{mode === "login" ? "Sign in" : "Create a customer account"}</h1>
          <p className="t-caption">
            {mode === "login"
              ? "Agents and supervisors use the accounts a supervisor provisioned for them."
              : "Customer accounts can start chats. Agent and supervisor accounts are provisioned by a supervisor."}
          </p>
        </div>

        <form onSubmit={submit}>
          <label className="field">
            <span className="field__label">Email</span>
            <input
              className="field__input"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </label>

          {mode === "register" ? (
            <label className="field">
              <span className="field__label">Name (optional)</span>
              <input
                className="field__input"
                type="text"
                autoComplete="name"
                maxLength={80}
                value={displayName}
                onChange={(event) => setDisplayName(event.target.value)}
              />
            </label>
          ) : null}

          <label className="field">
            <span className="field__label">Password</span>
            <input
              className="field__input"
              type="password"
              autoComplete={mode === "login" ? "current-password" : "new-password"}
              required
              minLength={mode === "register" ? 12 : undefined}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
            {mode === "register" ? <span className="field__hint">At least 12 characters.</span> : null}
          </label>

          {error ? (
            <p className="notice notice--attention" role="alert">
              {error}
            </p>
          ) : null}

          <button className="btn btn--primary" type="submit" disabled={busy}>
            {busy ? "Working…" : mode === "login" ? "Sign in" : "Create account"}
          </button>
        </form>

        <p className="auth-switch">
          {mode === "login" ? "New here? " : "Already have an account? "}
          <button
            type="button"
            className="btn btn--text"
            onClick={() => {
              setMode(mode === "login" ? "register" : "login");
              setError(null);
            }}
          >
            {mode === "login" ? "Create an account" : "Sign in"}
          </button>
        </p>
      </div>
    </main>
  );
}
