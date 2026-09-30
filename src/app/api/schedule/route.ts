import { NextRequest, NextResponse } from "next/server";
import { isAuthorized } from "@/lib/auth";
import { setSchedule } from "@/lib/store";
import { Schedule } from "@/lib/types";

export const dynamic = "force-dynamic";

const TIME_RE = /^([01]\d|2[0-3]):([0-5]\d)$/;

/**
 * Update a phone's screen-off schedule.
 *  - dailyEnabled / dailyTime ("HH:mm"): recurring daily auto screen-off.
 *  - onceAtMs: one-off screen-off at an absolute time (null to cancel).
 */
export async function POST(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }
  const body = await req.json();
  const { deviceId } = body;
  if (!deviceId) {
    return NextResponse.json({ error: "deviceId required" }, { status: 400 });
  }

  const patch: Partial<Schedule> = {};
  if ("dailyEnabled" in body) patch.dailyEnabled = Boolean(body.dailyEnabled);
  if ("dailyTime" in body) {
    if (body.dailyTime === null) {
      patch.dailyTime = null;
    } else if (typeof body.dailyTime === "string" && TIME_RE.test(body.dailyTime)) {
      patch.dailyTime = body.dailyTime;
    } else {
      return NextResponse.json({ error: "dailyTime must be HH:mm" }, { status: 400 });
    }
  }
  if ("onceAtMs" in body) {
    patch.onceAtMs = body.onceAtMs === null ? null : Number(body.onceAtMs);
  }

  const device = await setSchedule(deviceId, patch);
  if (!device) {
    return NextResponse.json({ error: "device not found" }, { status: 404 });
  }
  return NextResponse.json({ ok: true, schedule: device.schedule });
}
