import { NextRequest } from "next/server";

/**
 * Shared secret protecting both the phone agent and the web control panel.
 * Set CONTROL_TOKEN in the environment for real use. The default only exists so
 * the app runs out of the box for local testing.
 */
export const CONTROL_TOKEN = process.env.CONTROL_TOKEN || "changeme";

export function tokenFromRequest(req: NextRequest): string | null {
  const header = req.headers.get("x-control-token");
  if (header) return header;
  const auth = req.headers.get("authorization");
  if (auth?.startsWith("Bearer ")) return auth.slice(7);
  return null;
}

export function isAuthorized(req: NextRequest): boolean {
  return tokenFromRequest(req) === CONTROL_TOKEN;
}
