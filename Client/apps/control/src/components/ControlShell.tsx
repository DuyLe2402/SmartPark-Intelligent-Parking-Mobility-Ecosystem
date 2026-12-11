"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  Activity,
  Building2,
  CreditCard,
  Headphones,
  LayoutDashboard,
  LogOut,
  MapPin,
  Megaphone,
  Menu,
  Search,
  Settings,
  ShieldCheck,
  UserCog,
  Users,
  Wallet,
  X,
  Banknote,
} from "lucide-react";
import type { PlatformRole } from "@smartpark/ui";
import { useControlRole } from "./RoleContext";

interface NavItem {
  href: string;
  label: string;
  srsCode: string;
  icon: typeof LayoutDashboard;
}

const CONTROL_NAV_ITEMS: NavItem[] = [
  { href: "/", label: "1. Tổng quan và điều hành", srsCode: "S02", icon: LayoutDashboard },
  { href: "/partners", label: "2. Quản lý đối tác", srsCode: "S03/S18–S20", icon: Building2 },
  { href: "/lots", label: "3. Mạng lưới bãi xe", srsCode: "S22/S49", icon: MapPin },
  { href: "/customers", label: "4. Người dùng & phương tiện", srsCode: "S04/S10", icon: Users },
  { href: "/staff", label: "5. Nhân sự và phân quyền", srsCode: "S28", icon: UserCog },
  { href: "/finance", label: "6. Tài chính và kế toán", srsCode: "S30–S37", icon: Banknote },
  { href: "/payments", label: "7. Cấu hình thanh toán", srsCode: "S05", icon: CreditCard },
  { href: "/postpaid", label: "8. Ví trả sau và công nợ", srsCode: "S15", icon: Wallet },
  { href: "/support", label: "9. Chăm sóc khách hàng", srsCode: "S11/S38", icon: Headphones },
  { href: "/marketing", label: "10. Marketing và Loyalty", srsCode: "S39–S41", icon: Megaphone },
  { href: "/monitoring", label: "11. Giám sát kỹ thuật", srsCode: "S12/S42", icon: Activity },
  { href: "/security", label: "12. Bảo mật và kiểm toán", srsCode: "S14/S45", icon: ShieldCheck },
  { href: "/settings", label: "13. Cấu hình nền tảng", srsCode: "S13/S47", icon: Settings },
];

export function ControlShell({
  title,
  subtitle,
  srsTag,
  children,
}: {
  title: string;
  subtitle: string;
  srsTag: string;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const { role, setRole } = useControlRole();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");

  const renderNav = () => (
    <nav aria-label="Điều hướng SmartPark Control" className="flex-1 overflow-y-auto px-3 py-4">
      <ul className="flex flex-col gap-1">
        {CONTROL_NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const active = pathname === item.href;
          return (
            <li key={item.href}>
              <Link
                href={item.href}
                onClick={() => setDrawerOpen(false)}
                aria-current={active ? "page" : undefined}
                className={`flex min-h-[44px] items-center justify-between gap-2 rounded-md px-3 py-2 text-sm font-medium transition-colors ${
                  active
                    ? "bg-brand-yellow text-on-brand-yellow font-semibold"
                    : "text-on-primary-navy/85 hover:bg-primary-navy-hover hover:text-on-primary-navy"
                }`}
              >
                <span className="flex items-center gap-2.5 truncate">
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span className="truncate">{item.label}</span>
                </span>
                <span
                  className={`shrink-0 rounded px-1.5 py-0.5 font-mono text-[10px] ${
                    active ? "bg-primary-navy/15 text-primary-navy" : "bg-white/10 text-white/75"
                  }`}
                >
                  {item.srsCode}
                </span>
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );

  return (
    <div className="flex min-h-screen bg-surface-bg text-text-main">
      {/* Desktop Sidebar — Stitch V22 Primary Navy 280px */}
      <aside className="hidden w-[280px] shrink-0 flex-col border-r border-border-default bg-primary-navy text-on-primary-navy xl:flex">
        <div className="flex items-center gap-3 border-b border-white/10 px-5 py-4">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-md bg-brand-yellow font-title text-lg font-bold text-on-brand-yellow">
            SP
          </div>
          <div className="min-w-0">
            <div className="truncate font-title text-base font-bold text-white">SmartPark Control</div>
            <div className="truncate text-xs text-white/70">Quản trị Nền tảng V4.2</div>
          </div>
        </div>
        {renderNav()}
        <div className="border-t border-white/10 p-4">
          <Link
            href="/login"
            className="flex min-h-[44px] items-center justify-center gap-2 rounded-md bg-primary-navy-hover px-3 py-2 text-sm font-medium text-white hover:bg-white/15"
          >
            <LogOut className="h-4 w-4" aria-hidden="true" />
            <span>Đăng xuất / S01</span>
          </Link>
        </div>
      </aside>

      {/* Tablet / 1024px Slide-over Drawer */}
      {drawerOpen ? (
        <div className="fixed inset-0 z-50 flex xl:hidden" role="dialog" aria-modal="true" aria-label="Menu điều hướng Control">
          <div className="fixed inset-0 bg-black/40" onClick={() => setDrawerOpen(false)} />
          <aside className="relative z-10 flex w-[280px] max-w-[85vw] flex-col bg-primary-navy text-on-primary-navy shadow-xl">
            <div className="flex items-center justify-between border-b border-white/10 px-5 py-4">
              <span className="font-title text-base font-bold">SmartPark Control</span>
              <button
                type="button"
                aria-label="Đóng menu điều hướng"
                onClick={() => setDrawerOpen(false)}
                className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-md hover:bg-white/10"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>
            {renderNav()}
          </aside>
        </div>
      ) : null}

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex flex-wrap items-center justify-between gap-3 border-b border-border-default bg-surface px-5 py-3">
          <div className="flex min-w-0 items-center gap-3">
            <button
              type="button"
              aria-label="Mở menu điều hướng"
              onClick={() => setDrawerOpen(true)}
              className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-md border border-border-default text-text-main hover:bg-surface-subtle xl:hidden"
            >
              <Menu className="h-5 w-5" aria-hidden="true" />
            </button>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <h1 className="truncate font-title text-xl font-bold text-primary-navy">{title}</h1>
                <span className="rounded bg-primary-tint px-2 py-0.5 font-mono text-xs font-semibold text-on-primary-tint">
                  {srsTag}
                </span>
              </div>
              <p className="truncate text-xs text-text-secondary">{subtitle}</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <label className="relative hidden md:flex md:items-center">
              <span className="sr-only">Tìm kiếm toàn cục S17</span>
              <Search className="pointer-events-none absolute left-3 h-4 w-4 text-text-secondary" aria-hidden="true" />
              <input
                type="search"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Tìm SmartID, biển số, đối tác (S17)..."
                className="min-h-[40px] w-64 rounded-md border border-border-strong bg-surface-bg pl-9 pr-3 text-sm text-text-main placeholder:text-text-secondary focus:border-action-blue focus:outline-none"
              />
            </label>

            <label className="flex items-center gap-2 text-xs font-medium text-text-secondary">
              <span className="hidden sm:inline">Vai trò (UX):</span>
              <select
                aria-label="Chọn vai trò kiểm thử RBAC UX"
                value={role}
                onChange={(e) => setRole(e.target.value as PlatformRole)}
                className="min-h-[40px] rounded-md border border-border-strong bg-surface px-2.5 text-xs font-semibold text-primary-navy focus:border-action-blue focus:outline-none"
              >
                <option value="SYS_ADMIN">SYS_ADMIN</option>
                <option value="SYS_ACCOUNTANT">SYS_ACCOUNTANT</option>
                <option value="SYS_SUPPORT">SYS_SUPPORT</option>
              </select>
            </label>
          </div>
        </header>

        <main className="mx-auto flex w-full max-w-[1600px] flex-1 flex-col gap-6 p-5 md:p-6">
          {children}
        </main>
      </div>
    </div>
  );
}
