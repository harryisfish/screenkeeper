import { promises as fs } from "fs";
import path from "path";
import { Device, DeviceStatus, Command, Schedule, DeviceSettings, emptySchedule, defaultSettings } from "./types";

const DATA_DIR = path.join(process.cwd(), ".data");
const DATA_FILE = path.join(DATA_DIR, "devices.json");

/**
 * Simple file-backed device store. Kept on a global singleton so it survives
 * Next.js module reloads during development. Good enough for a single-server,
 * home-use control panel; no external database required.
 */
interface StoreShape {
  devices: Record<string, Device>;
}

const globalForStore = globalThis as unknown as {
  __screenControlStore?: StoreShape;
  __screenControlLoaded?: boolean;
};

function state(): StoreShape {
  if (!globalForStore.__screenControlStore) {
    globalForStore.__screenControlStore = { devices: {} };
  }
  return globalForStore.__screenControlStore;
}

async function load() {
  if (globalForStore.__screenControlLoaded) return;
  globalForStore.__screenControlLoaded = true;
  try {
    const raw = await fs.readFile(DATA_FILE, "utf8");
    const parsed = JSON.parse(raw) as StoreShape;
    if (parsed && parsed.devices) state().devices = parsed.devices;
  } catch {
    // No file yet: start empty.
  }
}

let saveTimer: NodeJS.Timeout | null = null;
function scheduleSave() {
  if (saveTimer) return;
  saveTimer = setTimeout(async () => {
    saveTimer = null;
    try {
      await fs.mkdir(DATA_DIR, { recursive: true });
      await fs.writeFile(DATA_FILE, JSON.stringify(state(), null, 2), "utf8");
    } catch {
      // Persistence is best-effort; in-memory state remains authoritative.
    }
  }, 300);
}

function randomId(): string {
  return Math.random().toString(36).slice(2, 10) + Date.now().toString(36);
}

export async function listDevices(): Promise<Device[]> {
  await load();
  return Object.values(state().devices).sort((a, b) => b.lastSeenMs - a.lastSeenMs);
}

export async function getDevice(id: string): Promise<Device | undefined> {
  await load();
  return state().devices[id];
}

/** Called by the phone on every poll: registers/updates the device and returns it. */
export async function upsertDevice(
  id: string,
  name: string,
  status: DeviceStatus,
): Promise<Device> {
  await load();
  const existing = state().devices[id];
  const device: Device = existing ?? {
    id,
    name: name || "未命名设备",
    lastSeenMs: 0,
    status: {},
    schedule: emptySchedule(),
    settings: defaultSettings(),
    pending: [],
  };
  // Backfill settings for records saved before this field existed.
  if (!device.settings) device.settings = defaultSettings();
  device.lastSeenMs = Date.now();
  if (name) device.name = name;
  device.status = { ...device.status, ...status };
  state().devices[id] = device;
  scheduleSave();
  return device;
}

/** Atomically drains and returns queued commands for a device. */
export async function drainCommands(id: string): Promise<Command[]> {
  await load();
  const device = state().devices[id];
  if (!device) return [];
  const cmds = device.pending;
  device.pending = [];
  scheduleSave();
  return cmds;
}

export async function enqueueCommand(
  id: string,
  type: Command["type"],
  value?: number,
): Promise<Command | null> {
  await load();
  const device = state().devices[id];
  if (!device) return null;
  const cmd: Command = { id: randomId(), type, value, createdMs: Date.now() };
  device.pending.push(cmd);
  scheduleSave();
  return cmd;
}

export async function setSchedule(
  id: string,
  patch: Partial<Schedule>,
): Promise<Device | null> {
  await load();
  const device = state().devices[id];
  if (!device) return null;
  device.schedule = { ...device.schedule, ...patch };
  scheduleSave();
  return device;
}

export async function setSettings(
  id: string,
  patch: Partial<DeviceSettings>,
): Promise<Device | null> {
  await load();
  const device = state().devices[id];
  if (!device) return null;
  device.settings = { ...defaultSettings(), ...device.settings, ...patch };
  scheduleSave();
  return device;
}

export async function renameDevice(id: string, name: string): Promise<void> {
  await load();
  const device = state().devices[id];
  if (device && name) {
    device.name = name;
    scheduleSave();
  }
}

export async function removeDevice(id: string): Promise<void> {
  await load();
  delete state().devices[id];
  scheduleSave();
}
