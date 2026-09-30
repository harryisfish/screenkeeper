import { NextRequest, NextResponse } from "next/server";
import { isAuthorized } from "@/lib/auth";
import { upsertDevice, drainCommands } from "@/lib/store";

export const dynamic = "force-dynamic";

const POLL_INTERVAL_SEC = Number(process.env.POLL_INTERVAL_SEC || 5);

/**
 * The phone agent calls this on a fixed interval. It reports its status,
 * receives any queued one-off commands (lock / brightness) and the current
 * schedule to reconcile local alarms against.
 */
export async function POST(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }

  let body: {
    deviceId?: string;
    name?: string;
    status?: {
      battery?: number;
      brightness?: number;
      androidVersion?: string;
      screenOn?: boolean;
    };
  };
  try {
    body = await req.json();
  } catch {
    return NextResponse.json({ error: "invalid json" }, { status: 400 });
  }

  if (!body.deviceId) {
    return NextResponse.json({ error: "deviceId required" }, { status: 400 });
  }

  const device = await upsertDevice(body.deviceId, body.name || "", body.status || {});
  const commands = await drainCommands(device.id);

  return NextResponse.json({
    ok: true,
    config: { pollIntervalSec: POLL_INTERVAL_SEC },
    commands,
    schedule: device.schedule,
    settings: device.settings,
  });
}
