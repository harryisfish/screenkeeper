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

/** How the phone should behave whenever it turns the screen off. */
export interface DeviceSettings {
  /** Send a media-pause key so a playing video/music stops on screen-off. */
  pauseMediaOnLock: boolean;
  /** Mute the media volume on screen-off. */
  muteOnLock: boolean;
}

export interface Device {
  id: string;
  name: string;
  lastSeenMs: number;
  status: DeviceStatus;
  schedule: Schedule;
  settings: DeviceSettings;
  pending: Command[];
}

export function emptySchedule(): Schedule {
  return { dailyEnabled: false, dailyTime: null, onceAtMs: null };
}

export function defaultSettings(): DeviceSettings {
  return { pauseMediaOnLock: true, muteOnLock: false };
}
