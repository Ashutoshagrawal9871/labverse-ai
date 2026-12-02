import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import { loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const apiTarget =
    loadEnv(mode, ".", "VITE_").VITE_API_PROXY_TARGET || "http://localhost:8080";

  return {
    plugins: [react()],
    server: {
      proxy: {
        "/api": apiTarget,
        "/oauth2": apiTarget,
        "/login": apiTarget,
        "/ws": { target: apiTarget, ws: true },
      },
    },
    test: {
      environment: "node",
    },
  };
});
