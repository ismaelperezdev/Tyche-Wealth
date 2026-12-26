import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3002,
    strictPort: true,
    proxy: {
      // These proxies are only used by the Vite development server.
      "/api": "http://localhost:8083",
    },
  },
});

