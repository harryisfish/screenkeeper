import { NextRequest, NextResponse } from "next/server";
import { isAuthorized } from "@/lib/auth";
import { enqueueCommand } from "@/lib/store";

export const dynamic = "force-dynamic";

/**
 * Queue a one-off command for a phone. The phone picks it up on its next poll.
 *  - type "lock": turn the screen off / lock the device immediately.
 *  - type "brightness": set screen brightness, value 0-100.
 */
export async function POST(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }
  const { deviceId, type, value } = await req.json();

  if (!deviceId || (type !== "lock" && type !== "brightness")) {
    return NextResponse.json({ error: "deviceId and valid type required" }, { status: 400 });
  }

  let v: number | undefined = undefined;
  if (type === "brightness") {
    v = Math.round(Number(value));
    if (!Number.isFinite(v) || v < 0 || v > 100) {
      return NextResponse.json({ error: "brightness must be 0-100" }, { status: 400 });
    }
  }

  const cmd = await enqueueCommand(deviceId, type, v);
  if (!cmd) {
    return NextResponse.json({ error: "device not found" }, { status: 404 });
  }
  return NextResponse.json({ ok: true, command: cmd });
}
