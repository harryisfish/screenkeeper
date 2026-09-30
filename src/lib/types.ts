export type CommandType = "lock" | "brightness";

export interface Command {
  id: string;
  type: CommandType;
  /** For brightness: 0-100. Unused for lock. */
  value?: number;
  createdMs: number;
}

export interface Schedule {
  /** Daily recurring auto screen-off. */
  dailyEnabled: boolean;
  /** "HH:mm" in the phone's local time, e.g. "23:30". */
  dailyTime: string | null;
  /** One-off screen-off at an absolute epoch millisecond. Cleared after it fires. */
  onceAtMs: number | null;
}

export interface DeviceStatus {
  battery?: number;
  brightness?: number;
  androidVersion?: string;
  screenOn?: boolean;
}

export interface Device {
  id: string;
  name: string;
  lastSeenMs: number;
  status: DeviceStatus;
  schedule: Schedule;
  pending: Command[];
}

export function emptySchedule(): Schedule {
  return { dailyEnabled: false, dailyTime: null, onceAtMs: null };
}
