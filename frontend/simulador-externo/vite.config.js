import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// El simulador solo conoce el contrato SOAP. No necesita el JWT de Truck Track.
export default defineConfig({
    plugins: [react()],
    server: { port: 5174, strictPort: true, proxy: { "/ws": "http://127.0.0.1:8080" } }
});
