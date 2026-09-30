import { NextRequest, NextResponse } from "next/server";
import { isAuthorized } from "@/lib/auth";
import { setSettings } from "@/lib/store";
import { DeviceSettings } from "@/lib/types";

export const dynamic = "force-dynamic";

/**
 * Update how a phone behaves on screen-off.
 *  - pauseMediaOnLock: send a media-pause key when the screen turns off.
 *  - muteOnLock: mute media volume when the screen turns off.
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

  const patch: Partial<DeviceSettings> = {};
  if ("pauseMediaOnLock" in body) patch.pauseMediaOnLock = Boolean(body.pauseMediaOnLock);
  if ("muteOnLock" in body) patch.muteOnLock = Boolean(body.muteOnLock);

  const device = await setSettings(deviceId, patch);
  if (!device) {
    return NextResponse.json({ error: "device not found" }, { status: 404 });
  }
  return NextResponse.json({ ok: true, settings: device.settings });
}
