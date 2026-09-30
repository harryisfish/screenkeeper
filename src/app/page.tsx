"use client";

import { useCallback, useEffect, useState } from "react";
import {
  DeviceView,
  fetchDevices,
  getToken,
  setToken,
  clearToken,
} from "@/lib/client";
import DeviceCard from "@/components/DeviceCard";

export default function Home() {
  const [authed, setAuthed] = useState<boolean | null>(null);
  const [tokenInput, setTokenInput] = useState("");
  const [loginError, setLoginError] = useState("");
  const [devices, setDevices] = useState<DeviceView[]>([]);
  const [now, setNow] = useState<number>(0);
  const [loadError, setLoadError] = useState("");
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    if (!getToken()) {
      await Promise.resolve();
      setAuthed(false);
      setLoading(false);
      return;
    }
    try {
      const data = await fetchDevices();
      setDevices(data.devices);
      setNow(data.serverNow);
      setLoadError("");
      setAuthed(true);
    } catch (e) {
      const err = e as Error & { status?: number };
      if (err.status === 401) {
        setAuthed(false);
      } else {
        setLoadError(err.message);
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    // Initial fetch on mount; subsequent refreshes come from the interval below.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    load();
    const t = setInterval(() => {
      if (getToken()) load();
    }, 3000);
    return () => clearInterval(t);
  }, [load]);

  function handleLogin(e: React.FormEvent) {
    e.preventDefault();
    if (!tokenInput.trim()) return;
    setToken(tokenInput.trim());
    setLoginError("");
    setLoading(true);
    fetchDevices()
      .then((data) => {
        setDevices(data.devices);
        setNow(data.serverNow);
        setAuthed(true);
      })
      .catch((err: Error & { status?: number }) => {
        if (err.status === 401) {
          setLoginError("访问口令不正确");
          clearToken();
        } else {
          setLoginError(err.message);
        }
      })
      .finally(() => setLoading(false));
  }

  if (authed === false) {
    return (
      <main className="flex flex-1 items-center justify-center px-4">
        <form
          onSubmit={handleLogin}
          className="w-full max-w-sm rounded-2xl border border-slate-800 bg-slate-900/60 p-6 shadow-xl"
        >
          <h1 className="text-xl font-semibold">息屏管家 · 控制台</h1>
          <p className="mt-1 text-sm text-slate-400">输入访问口令以管理已配对的手机。</p>
          <input
            type="password"
            value={tokenInput}
            onChange={(e) => setTokenInput(e.target.value)}
            placeholder="访问口令 (CONTROL_TOKEN)"
            className="mt-4 w-full rounded-lg bg-slate-800 px-3 py-2 text-sm outline-none ring-1 ring-slate-700 focus:ring-sky-500"
          />
          {loginError && <p className="mt-2 text-sm text-rose-400">{loginError}</p>}
          <button
            type="submit"
            className="mt-4 w-full rounded-lg bg-sky-600 py-2 font-medium text-white hover:bg-sky-500"
          >
            进入
          </button>
        </form>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8">
      <header className="mb-6 flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-semibold">息屏管家</h1>
          <p className="text-sm text-slate-400">
            远程调节亮度、立即或定时关闭家人手机的屏幕。
          </p>
        </div>
        <button
          onClick={() => {
            clearToken();
            setAuthed(false);
          }}
          className="text-sm text-slate-400 hover:text-slate-200"
        >
          退出
        </button>
      </header>

      {loadError && (
        <div className="mb-4 rounded-lg border border-rose-800 bg-rose-950/40 px-4 py-3 text-sm text-rose-300">
          {loadError}
        </div>
      )}

      {loading && devices.length === 0 ? (
        <p className="text-slate-400">加载中…</p>
      ) : devices.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-700 bg-slate-900/40 p-10 text-center">
          <p className="text-lg font-medium text-slate-200">还没有已配对的手机</p>
          <p className="mx-auto mt-2 max-w-md text-sm text-slate-400">
            在目标手机上安装并打开安卓 App，填入本服务器地址与相同的访问口令，
            授予「设备管理员」和「修改系统设置」权限后启动服务，设备会自动出现在这里。
          </p>
        </div>
      ) : (
        <div className="grid gap-5 sm:grid-cols-2">
          {devices.map((d) => (
            <DeviceCard key={d.id} device={d} now={now} onChanged={load} />
          ))}
        </div>
      )}
    </main>
  );
}
