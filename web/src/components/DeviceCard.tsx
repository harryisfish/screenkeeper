"use client";

import { useState } from "react";
import {
  DeviceView,
  sendCommand,
  updateSchedule,
  updateSettings,
  renameDevice,
  deleteDevice,
} from "@/lib/client";

function timeAgo(from: number, now: number): string {
  const s = Math.max(0, Math.round((now - from) / 1000));
  if (s < 60) return `${s} 秒前`;
  if (s < 3600) return `${Math.round(s / 60)} 分钟前`;
  return `${Math.round(s / 3600)} 小时前`;
}

function formatClock(ms: number): string {
  const d = new Date(ms);
  const hh = String(d.getHours()).padStart(2, "0");
  const mm = String(d.getMinutes()).padStart(2, "0");
  return `${hh}:${mm}`;
}

export default function DeviceCard({
  device,
  now,
  onChanged,
}: {
  device: DeviceView;
  now: number;
  onChanged: () => void;
}) {
  const [dragValue, setDragValue] = useState<number | null>(null);
  const [dailyTime, setDailyTime] = useState<string>(device.schedule.dailyTime ?? "23:30");
  const [busy, setBusy] = useState<string | null>(null);
  const [editingName, setEditingName] = useState(false);
  const [nameDraft, setNameDraft] = useState(device.name);

  // While dragging, show the local value; otherwise follow the phone's report.
  const brightness = dragValue ?? device.status.brightness ?? 50;

  async function run(key: string, fn: () => Promise<unknown>) {
    setBusy(key);
    try {
      await fn();
      onChanged();
    } catch (e) {
      alert((e as Error).message);
    } finally {
      setBusy(null);
    }
  }

  const scheduleOnce = (minutes: number) =>
    run("once", () => updateSchedule(device.id, { onceAtMs: Date.now() + minutes * 60000 }));

  return (
    <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 shadow-lg">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          {editingName ? (
            <div className="flex items-center gap-2">
              <input
                autoFocus
                value={nameDraft}
                onChange={(e) => setNameDraft(e.target.value)}
                className="rounded-md bg-slate-800 px-2 py-1 text-sm outline-none ring-1 ring-slate-700 focus:ring-sky-500"
              />
              <button
                onClick={() =>
                  run("rename", async () => {
                    await renameDevice(device.id, nameDraft.trim() || device.name);
                    setEditingName(false);
                  })
                }
                className="text-sm text-sky-400 hover:text-sky-300"
              >
                保存
              </button>
            </div>
          ) : (
            <button
              onClick={() => {
                setNameDraft(device.name);
                setEditingName(true);
              }}
              className="truncate text-lg font-semibold text-slate-100 hover:text-sky-300"
              title="点击重命名"
            >
              {device.name}
            </button>
          )}
          <div className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-slate-400">
            <span className="flex items-center gap-1.5">
              <span
                className={`inline-block h-2 w-2 rounded-full ${
                  device.online ? "bg-emerald-400" : "bg-slate-600"
                }`}
              />
              {device.online ? "在线" : `离线 · ${timeAgo(device.lastSeenMs, now)}`}
            </span>
            {typeof device.status.battery === "number" && <span>电量 {device.status.battery}%</span>}
            {device.status.androidVersion && <span>Android {device.status.androidVersion}</span>}
            {device.pending > 0 && <span className="text-amber-400">待执行 {device.pending}</span>}
          </div>
        </div>
        <button
          onClick={() => {
            if (confirm(`删除设备「${device.name}」？该手机重新联网后会再次出现。`)) {
              run("delete", () => deleteDevice(device.id));
            }
          }}
          className="shrink-0 text-xs text-slate-500 hover:text-rose-400"
        >
          删除
        </button>
      </div>

      {/* Immediate screen off */}
      <button
        onClick={() => run("lock", () => sendCommand(device.id, "lock"))}
        disabled={busy === "lock"}
        className="mt-4 w-full rounded-xl bg-sky-600 py-3 text-base font-semibold text-white transition hover:bg-sky-500 active:scale-[.99] disabled:opacity-60"
      >
        {busy === "lock" ? "已下发…" : "立即息屏"}
      </button>

      {/* Brightness */}
      <div className="mt-5">
        <div className="mb-2 flex items-center justify-between text-sm">
          <span className="text-slate-300">屏幕亮度</span>
          <span className="tabular-nums text-slate-400">{brightness}%</span>
        </div>
        <input
          type="range"
          min={1}
          max={100}
          value={brightness}
          onChange={(e) => setDragValue(Number(e.target.value))}
          onPointerDown={() => setDragValue(brightness)}
          onPointerUp={() =>
            run("brightness", async () => {
              await sendCommand(device.id, "brightness", brightness);
              setDragValue(null);
            })
          }
          className="w-full"
        />
        <div className="mt-2 flex gap-2">
          {[
            { label: "最暗", v: 1 },
            { label: "30%", v: 30 },
            { label: "70%", v: 70 },
            { label: "100%", v: 100 },
          ].map((p) => (
            <button
              key={p.v}
              onClick={() => run("brightness", () => sendCommand(device.id, "brightness", p.v))}
              className="flex-1 rounded-lg bg-slate-800 py-1.5 text-xs text-slate-300 hover:bg-slate-700"
            >
              {p.label}
            </button>
          ))}
        </div>
      </div>

      {/* One-off timed screen off */}
      <div className="mt-5">
        <div className="mb-2 text-sm text-slate-300">定时息屏（一次性）</div>
        {device.schedule.onceAtMs && device.schedule.onceAtMs > now ? (
          <div className="flex items-center justify-between rounded-lg bg-slate-800 px-3 py-2 text-sm">
            <span className="text-amber-300">
              将在 {formatClock(device.schedule.onceAtMs)} 息屏
            </span>
            <button
              onClick={() => run("once", () => updateSchedule(device.id, { onceAtMs: null }))}
              className="text-xs text-slate-400 hover:text-rose-400"
            >
              取消
            </button>
          </div>
        ) : (
          <div className="flex gap-2">
            {[5, 15, 30, 60].map((m) => (
              <button
                key={m}
                onClick={() => scheduleOnce(m)}
                className="flex-1 rounded-lg bg-slate-800 py-1.5 text-xs text-slate-300 hover:bg-slate-700"
              >
                {m} 分钟后
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Daily recurring screen off */}
      <div className="mt-5">
        <div className="mb-2 flex items-center justify-between text-sm">
          <span className="text-slate-300">每天定时息屏</span>
          <label className="flex items-center gap-2 text-xs text-slate-400">
            <input
              type="checkbox"
              checked={device.schedule.dailyEnabled}
              onChange={(e) =>
                run("daily", () =>
                  updateSchedule(device.id, {
                    dailyEnabled: e.target.checked,
                    dailyTime,
                  }),
                )
              }
              className="h-4 w-4 accent-sky-500"
            />
            {device.schedule.dailyEnabled ? "已开启" : "已关闭"}
          </label>
        </div>
        <div className="flex items-center gap-2">
          <input
            type="time"
            value={dailyTime}
            onChange={(e) => setDailyTime(e.target.value)}
            className="rounded-lg bg-slate-800 px-3 py-1.5 text-sm outline-none ring-1 ring-slate-700 focus:ring-sky-500"
          />
          <button
            onClick={() =>
              run("daily", () =>
                updateSchedule(device.id, { dailyTime, dailyEnabled: true }),
              )
            }
            className="rounded-lg bg-slate-800 px-3 py-1.5 text-xs text-slate-300 hover:bg-slate-700"
          >
            保存时间
          </button>
        </div>
      </div>

      {/* Screen-off behavior */}
      <div className="mt-5 border-t border-slate-800 pt-4">
        <div className="mb-2 text-sm text-slate-300">息屏时同时</div>
        <label className="flex items-center justify-between py-1.5 text-sm">
          <span className="text-slate-400">暂停正在播放的媒体</span>
          <input
            type="checkbox"
            checked={device.settings.pauseMediaOnLock}
            onChange={(e) =>
              run("settings", () =>
                updateSettings(device.id, { pauseMediaOnLock: e.target.checked }),
              )
            }
            className="h-4 w-4 accent-sky-500"
          />
        </label>
        <label className="flex items-center justify-between py-1.5 text-sm">
          <span className="text-slate-400">静音（媒体音量）</span>
          <input
            type="checkbox"
            checked={device.settings.muteOnLock}
            onChange={(e) =>
              run("settings", () =>
                updateSettings(device.id, { muteOnLock: e.target.checked }),
              )
            }
            className="h-4 w-4 accent-sky-500"
          />
        </label>
      </div>
    </div>
  );
}
