import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Proxy requests under /api to the Spring Boot dev server (localhost:8080)
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
        secure: false,
        rewrite: (path) => path.replace(/^\/api/, ""),
      },
    },
  },
  define: {
    // Expose the supervisor refresh interval from Spring config to the client
    "process.env.REACT_APP_SUPERVISOR_REFRESH_MS":
      JSON.stringify(process.env.VITE_SUPERVISOR_REFRESH_MS ?? "2000"),
    // WebSocket host for STOMP: default dev override; prod sets VITE_WS_HOST=contact-center.local
    "process.env.VITE_WS_HOST": JSON.stringify(process.env.VITE_WS_HOST ?? "http://localhost:8080"),
  },
  envPrefix: ["VITE_"],
});