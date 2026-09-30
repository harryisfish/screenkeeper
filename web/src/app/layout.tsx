import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "息屏管家 · 远程控制台",
  description: "远程控制安卓手机亮度与息屏，安静地帮家人关闭屏幕。",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="zh-CN" className="h-full antialiased">
      <body className="min-h-full flex flex-col bg-slate-950 text-slate-100">
        {children}
      </body>
    </html>
  );
}
