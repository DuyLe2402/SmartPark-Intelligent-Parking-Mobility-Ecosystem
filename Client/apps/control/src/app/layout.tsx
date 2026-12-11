import type { Metadata } from "next";
import type { ReactNode } from "react";
import { RoleProvider } from "@/components/RoleContext";
import "./globals.css";

export const metadata: Metadata = {
  title: "SmartPark Control — Quản trị Nền tảng V4.2",
  description: "Cổng Quản trị Hệ thống SmartPark Control (SRS V4.2, Design System Sunny Mobility).",
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="vi">
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link rel="preconnect" href="https://fonts.gstatic.com" crossOrigin="anonymous" />
        <link
          href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700&family=JetBrains+Mono:wght@500;700&display=swap"
          rel="stylesheet"
        />
      </head>
      <body>
        <RoleProvider>{children}</RoleProvider>
      </body>
    </html>
  );
}
