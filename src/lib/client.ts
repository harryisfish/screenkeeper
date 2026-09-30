"use client";

export interface DeviceView {
  id: string;
  name: string;
  lastSeenMs: number;
  online: boolean;
  pending: number;
  status: {
    battery?: number;
    brightness?: number;
    androidVersion?: string;
    screenOn?: boolean;
  };
  schedule: {
    dailyEnabled: boolean;
    dailyTime: string | null;
    onceAtMs: number | null;
  };
  settings: {
    pauseMediaOnLock: boolean;
    muteOnLock: boolean;
  };
}

const TOKEN_KEY = "screen-control-token";

export function getToken(): string {
  if (typeof window === "undefined") return "";
  return window.localStorage.getItem(TOKEN_KEY) || "";
}

export function setToken(t: string) {
  window.localStorage.setItem(TOKEN_KEY, t);
}

export function clearToken() {
  window.localStorage.removeItem(TOKEN_KEY);
}

async function req(path: string, init?: RequestInit) {
  const res = await fetch(path, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      "x-control-token": getToken(),
      ...(init?.headers || {}),
    },
  });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    const err = new Error(body.error || `请求失败 (${res.status})`);
    (err as Error & { status?: number }).status = res.status;
    throw err;
  }
  return res.json();
}

export async function fetchDevices(): Promise<{ devices: DeviceView[]; serverNow: number }> {
  return req("/api/devices");
}

export async function sendCommand(deviceId: string, type: "lock" | "brightness", value?: number) {
  return req("/api/command", {
    method: "POST",
    body: JSON.stringify({ deviceId, type, value }),
  });
}

export async function updateSchedule(
  deviceId: string,
  patch: { dailyEnabled?: boolean; dailyTime?: string | null; onceAtMs?: number | null },
) {
  return req("/api/schedule", {
    method: "POST",
    body: JSON.stringify({ deviceId, ...patch }),
  });
}

export async function updateSettings(
  deviceId: string,
  patch: { pauseMediaOnLock?: boolean; muteOnLock?: boolean },
) {
  return req("/api/settings", {
    method: "POST",
    body: JSON.stringify({ deviceId, ...patch }),
  });
}

export async function renameDevice(deviceId: string, name: string) {  return req("/api/devices", {
    method: "PATCH",
    body: JSON.stringify({ deviceId, name }),
  });
}

export async function deleteDevice(deviceId: string) {
  return req(`/api/devices?deviceId=${encodeURIComponent(deviceId)}`, { method: "DELETE" });
}
