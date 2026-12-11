import type { Metadata } from "next";
import type { ReactNode } from "react";
import { PartnerProvider } from "@/components/PartnerContext";
import "./globals.css";

export const metadata: Metadata = {
  title: "SmartPark Partner — Quản trị Bãi xe",
  description: "Cổng vận hành và quản trị bãi xe SmartPark Partner.",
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
        <PartnerProvider>{children}</PartnerProvider>
      </body>
    </html>
  );
}
