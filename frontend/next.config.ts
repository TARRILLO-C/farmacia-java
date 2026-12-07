import type { NextConfig } from "next";

// URL del backend vista desde el servidor de Next (en Docker es el nombre del servicio, p. ej. http://backend:8080).
// Se lee al compilar: los rewrites quedan fijos en el build, por eso en Docker se pasa como build arg.
const backendUrl = process.env.BACKEND_INTERNAL_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  // En la imagen Docker se compila en modo "standalone" (servidor Node mínimo, sin node_modules completos)
  output: process.env.NEXT_OUTPUT === "standalone" ? "standalone" : undefined,
  poweredByHeader: false,
  async rewrites() {
    return [
      {
        source: "/api/v1/:path*",
        destination: `${backendUrl}/api/v1/:path*`,
      },
    ];
  },
};

export default nextConfig;
