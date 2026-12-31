import express from "express";
import path from "path";
import { createServer as createViteServer } from "vite";
async function startServer() {
  const app = express();
  const PORT = Number(process.env.FRONTEND_PORT || 3000);
  const BACKEND_ORIGIN = process.env.BACKEND_ORIGIN || "http://localhost:8080";

  app.use(express.json({ limit: "10mb" }));
  app.use(express.text({ type: ["text/*", "application/csv"], limit: "10mb" }));

  // Forward all /api calls to Spring Boot backend
  app.use("/api", async (req, res) => {
    try {
      const targetUrl = `${BACKEND_ORIGIN}${req.originalUrl}`;
      const headers: Record<string, string> = {};
      
      if (req.headers["content-type"]) {
        headers["content-type"] = req.headers["content-type"] as string;
      }
      if (req.headers["authorization"]) {
        headers["authorization"] = req.headers["authorization"] as string;
      }

      const options: RequestInit = {
        method: req.method,
        headers,
      };

      if (["POST", "PUT", "PATCH"].includes(req.method) && req.body !== undefined) {
        if (typeof req.body === "string") {
          options.body = req.body;
        } else if (typeof req.body === "object" && req.body !== null && Object.keys(req.body).length > 0) {
          options.body = JSON.stringify(req.body);
        }
      }

      const backendRes = await fetch(targetUrl, options);
      res.status(backendRes.status);

      const contentDisposition = backendRes.headers.get("content-disposition");
      if (contentDisposition) {
        res.setHeader("content-disposition", contentDisposition);
      }

      const contentType = backendRes.headers.get("content-type");
      if (contentType) {
        res.setHeader("content-type", contentType);
      }

      if (contentType && contentType.includes("application/json")) {
        const json = await backendRes.json();
        return res.json(json);
      }
      if (contentType && (contentType.startsWith("text/") || contentType.includes("csv"))) {
        const text = await backendRes.text();
        return res.send(text);
      }

      const arrayBuf = await backendRes.arrayBuffer();
      return res.send(Buffer.from(arrayBuf));
    } catch (err: any) {
      if (err?.cause?.code === "ECONNREFUSED" || err?.code === "ECONNREFUSED") {
        console.warn(`[Proxy Warning] Spring Boot backend is offline on http://localhost:8080 (${req.method} ${req.originalUrl})`);
      } else {
        console.error("Error proxying request to Spring Boot backend:", err);
      }
      return res.status(502).json({
        error: "Bad Gateway",
        message: "Unable to connect to Spring Boot backend service on http://localhost:8080"
      });
    }
  });

  // Vite middleware for dev or static serving for prod
  if (process.env.NODE_ENV !== "production") {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: "spa",
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.join(process.cwd(), "dist");
    app.use(express.static(distPath));
    app.get("*", (req, res) => {
      res.sendFile(path.join(distPath, "index.html"));
    });
  }

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`SkillPilot server listening at http://0.0.0.0:${PORT}`);
  });
}

startServer();
