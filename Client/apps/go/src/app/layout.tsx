import type { Metadata } from "next";
import type { ReactNode } from "react";
import { GoProvider } from "@/components/GoContext";
import "./globals.css";

export const metadata: Metadata = {
  title: "SmartPark Go — Ứng dụng Tài xế",
  description: "Tìm bãi, SmartPass QR, thanh toán không chạm và quản lý gửi xe SmartPark Go.",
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
      <body className="bg-surface-subtle">
        <GoProvider>{children}</GoProvider>
      </body>
    </html>
  );
}
