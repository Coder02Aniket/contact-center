import { Link } from "react-router-dom";

export function NotFoundPage() {
  return (
    <main className="not-found">
      <h1 className="t-title">Page not found</h1>
      <p className="t-body muted">The address does not match any screen.</p>
      <Link className="btn" to="/">
        Go to the start
      </Link>
    </main>
  );
}
