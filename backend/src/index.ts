import { Hono } from "hono";
import { cors } from "hono/cors";
import { logger } from "hono/logger";
import { authRoutes } from "./routes/auth";
import { billingRoutes } from "./routes/billing";
import { mediaRoutes } from "./routes/media";
import { operationsRoutes } from "./routes/operations";
import { propertyRoutes } from "./routes/properties";
import { roomRoutes } from "./routes/rooms";
import { tenancyRoutes } from "./routes/tenancies";
import type { AppBindings } from "./types";

export const app = new Hono<AppBindings>();

// Global middleware: structured request logging & CORS
app.use("*", logger());
app.use(
  "/api/*",
  cors({
    origin: "*",
    allowMethods: ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"],
    allowHeaders: ["Authorization", "Content-Type", "X-Client-Mutation-Id"],
  }),
);

// Public health check endpoint
app.get("/api/v1/health", (c) => {
  return c.json({
    status: "ok",
    service: "staylynf-api",
    environment: c.env?.ENVIRONMENT ?? "development",
    timestamp: new Date().toISOString(),
  });
});

// Protected API v1 routes
app.route("/api/v1/auth", authRoutes);
app.route("/api/v1/media", mediaRoutes);
app.route("/api/v1/properties", propertyRoutes);
app.route("/api/v1/properties", roomRoutes);
app.route("/api/v1", tenancyRoutes);
app.route("/api/v1", billingRoutes);
app.route("/api/v1", operationsRoutes);

// Consistent JSON 404 for unknown routes
app.notFound((c) => {
  return c.json(
    {
      error: "NOT_FOUND",
      message: `Route ${c.req.method} ${c.req.path} does not exist`,
    },
    404,
  );
});

// Global error handler — never leaks stack traces to clients
app.onError((err, c) => {
  console.error("Unhandled API error:", err);
  return c.json(
    {
      error: "INTERNAL_SERVER_ERROR",
      message: "Something went wrong. Please try again.",
    },
    500,
  );
});

export default app;
