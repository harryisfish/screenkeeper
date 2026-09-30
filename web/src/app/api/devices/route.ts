import { NextRequest, NextResponse } from "next/server";
import { isAuthorized } from "@/lib/auth";
import { listDevices, renameDevice, removeDevice } from "@/lib/store";

export const dynamic = "force-dynamic";

/** Device is considered online if seen within this window. */
const ONLINE_WINDOW_MS = Number(process.env.ONLINE_WINDOW_MS || 20000);

export async function GET(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }
  const now = Date.now();
  const devices = (await listDevices()).map((d) => ({
    ...d,
    pending: d.pending.length,
    online: now - d.lastSeenMs < ONLINE_WINDOW_MS,
  }));
  return NextResponse.json({ devices, serverNow: now });
}

export async function PATCH(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }
  const { deviceId, name } = await req.json();
  if (!deviceId || !name) {
    return NextResponse.json({ error: "deviceId and name required" }, { status: 400 });
  }
  await renameDevice(deviceId, name);
  return NextResponse.json({ ok: true });
}

export async function DELETE(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ error: "unauthorized" }, { status: 401 });
  }
  const { searchParams } = new URL(req.url);
  const deviceId = searchParams.get("deviceId");
  if (!deviceId) {
    return NextResponse.json({ error: "deviceId required" }, { status: 400 });
  }
  await removeDevice(deviceId);
  return NextResponse.json({ ok: true });
}
