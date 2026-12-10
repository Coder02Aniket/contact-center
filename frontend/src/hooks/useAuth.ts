/** Reads the access_token cookie set by Spring Security OAuth2 cookie filter,
  * decodes the JWT to extract the role, and exposes login/logout helpers. */
export function useAuth() {
  const [role, setRole] = useState<string | null>(null);
  const [login, setLogin] = useState<() => void>(() => {});
  const [logout, setLogout] = useState<() => void>(() => {});

  useEffect(() => {
    const cookieName = "access_token";
    const cookieValue = document.cookie
      .split("; ")
      .find((row) => row.startsWith(`${cookieName}=`));

    if (!cookieValue) {
      setRole(null);
      return;
    }

    const token = cookieValue.split("=")[1];
    setToken(token);

    // Minimal JWT decode without a library: just grab the role from the payload
    // The token format is HS256 with a secret; the payload has "role" claim.
    try {
      // base64url decode the second segment (payload)
      const payload = token.split(".")[1];
      const decoded = JSON.parse(
        atob(payload.replace(/-/g, "+").replace(/_/g, "/"))
      );
      setRole(decoded.role || null);
    } catch {
      setRole(null);
    }

    setLogin(() => {
      // In a full app this would redirect to the OAuth flow or refresh the cookie.
      // Here we just reload so the Spring JWT cookie can be re-established.
      window.location.reload();
    });

    setLogout(() => {
      // Clear the cookie client-side and redirect
      document.cookie = `${cookieName}=; Max-Age=0; Path=/api/auth; SameSite=Strict`;
      window.location.href = "/";
    });
  }, []);

  return { role, login, logout };
}