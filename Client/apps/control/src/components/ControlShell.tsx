"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  Activity,
  Bell,
  Building2,
  ChevronRight,
  CreditCard,
  Headphones,
  Landmark,
  LayoutDashboard,
  Lock,
  LogOut,
  MapPinned,
  Megaphone,
  Menu,
  Search,
  Shield,
  ShieldCheck,
  Sliders,
  Users,
  Wallet,
  X,
} from "lucide-react";
import type { PlatformRole } from "@smartpark/ui";
import { useControlRole } from "./RoleContext";

interface NavItem {
  href: string;
  label: string;
  breadcrumb: string;
  icon: typeof LayoutDashboard;
}

const CONTROL_NAV_ITEMS: NavItem[] = [
  { href: "/", label: "1. Tổng quan và điều hành", breadcrumb: "Tổng quan & điều hành", icon: LayoutDashboard },
  { href: "/partners", label: "2. Quản lý đối tác", breadcrumb: "Quản lý đối tác", icon: Building2 },
  { href: "/lots", label: "3. Mạng lưới bãi xe", breadcrumb: "Mạng lưới bãi xe", icon: MapPinned },
  { href: "/customers", label: "4. Người dùng & phương tiện", breadcrumb: "Người dùng & phương tiện", icon: Users },
  { href: "/staff", label: "5. Nhân sự và phân quyền", breadcrumb: "Nhân sự và phân quyền", icon: ShieldCheck },
  { href: "/finance", label: "6. Tài chính và kế toán", breadcrumb: "Tài chính và kế toán", icon: Landmark },
  { href: "/payments", label: "7. Cấu hình thanh toán", breadcrumb: "Cấu hình thanh toán", icon: CreditCard },
  { href: "/postpaid", label: "8. Ví trả sau và công nợ", breadcrumb: "Ví trả sau và công nợ", icon: Wallet },
  { href: "/support", label: "9. Chăm sóc khách hàng", breadcrumb: "Chăm sóc khách hàng", icon: Headphones },
  { href: "/marketing", label: "10. Marketing và Loyalty", breadcrumb: "Marketing và Loyalty", icon: Megaphone },
  { href: "/monitoring", label: "11. Giám sát kỹ thuật", breadcrumb: "Giám sát kỹ thuật", icon: Activity },
  { href: "/security", label: "12. Bảo mật và kiểm toán", breadcrumb: "Bảo mật và kiểm toán", icon: Lock },
  { href: "/settings", label: "13. Cấu hình nền tảng", breadcrumb: "Cấu hình nền tảng", icon: Sliders },
];

const ROLE_PROFILES: Record<PlatformRole, { initials: string; fullName: string; label: string }> = {
  SYS_ADMIN: { initials: "TH", fullName: "Trần Hoàng Nam", label: "Quản trị hệ thống" },
  SYS_ACCOUNTANT: { initials: "PH", fullName: "Phạm Thu Hà", label: "Kế toán nền tảng" },
  SYS_SUPPORT: { initials: "NT", fullName: "Nguyễn Minh Tâm", label: "CSKH nền tảng" },
};

export function ControlShell({
  title,
  subtitle,
  actions,
  children,
}: {
  title: string;
  subtitle: string;
  actions?: ReactNode;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const { role, setRole } = useControlRole();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [navSearch, setNavSearch] = useState("");
  const [globalSearch, setGlobalSearch] = useState("");
  const [notifOpen, setNotifOpen] = useState(false);

  const profile = ROLE_PROFILES[role];
  const currentItem = CONTROL_NAV_ITEMS.find((i) => i.href === pathname);
  const filteredNav = CONTROL_NAV_ITEMS.filter((i) =>
    i.label.toLowerCase().includes(navSearch.trim().toLowerCase())
  );

  const renderSidebarBody = () => (
    <>
      {/* Fixed Logo Header — Stitch V22 Master Logo */}
      <div className="flex shrink-0 items-center justify-between gap-3 border-b border-white/10 px-5 py-4">
        <Link href="/" className="flex items-center gap-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src="/smartpark-logo.png"
            alt="SmartPark"
            className="h-10 w-10 shrink-0 rounded-lg object-contain ring-1 ring-white/15"
          />
          <div>
            <div className="font-title text-card-title text-on-primary-navy">SmartPark</div>
            <div className="text-label-sm text-on-primary-navy/75">Control</div>
          </div>
        </Link>
        <button
          type="button"
          aria-label="Đóng menu điều hướng"
          onClick={() => setDrawerOpen(false)}
          className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-sm hover:bg-primary-navy-hover xl:hidden"
        >
          <X className="h-5 w-5" aria-hidden="true" />
        </button>
      </div>

      {/* Navigation Search */}
      <div className="shrink-0 border-b border-white/10 px-4 py-3">
        <label className="relative flex items-center">
          <span className="sr-only">Tìm nhanh danh mục điều hướng</span>
          <Search
            className="pointer-events-none absolute left-3 h-4 w-4 text-on-primary-navy/70"
            aria-hidden="true"
          />
          <input
            type="search"
            value={navSearch}
            onChange={(e) => setNavSearch(e.target.value)}
            placeholder="Tìm nhanh mục quản trị..."
            className="w-full rounded-sm border border-white/20 bg-primary-navy-hover py-2 pl-9 pr-3 text-body-sm text-on-primary-navy placeholder:text-on-primary-navy/60 focus:border-brand-yellow focus:outline-none focus:ring-2 focus:ring-brand-yellow/40"
          />
        </label>
      </div>

      {/* Scrollable 13 Business Centers */}
      <nav
        aria-label="Điều hướng SmartPark Control"
        className="flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto px-3 py-4"
      >
        {filteredNav.map((item) => {
          const Icon = item.icon;
          const active = pathname === item.href;
          return (
            <Link
              key={item.href}
              href={item.href}
              prefetch
              onClick={() => setDrawerOpen(false)}
              aria-current={active ? "page" : undefined}
              className={`flex min-h-[40px] items-center gap-3 rounded-sm px-3 py-2 transition-colors ${
                active
                  ? "bg-brand-yellow font-label text-label-md text-on-brand-yellow"
                  : "text-body-sm text-on-primary-navy/90 hover:bg-primary-navy-hover"
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="truncate">{item.label}</span>
            </Link>
          );
        })}
      </nav>

      {/* Fixed Account Footer — Stitch V22 */}
      <div className="flex shrink-0 items-center justify-between gap-3 border-t border-white/10 p-4">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand-yellow font-label text-label-md text-on-brand-yellow">
            {profile.initials}
          </div>
          <div className="min-w-0">
            <div className="truncate text-label-md text-on-primary-navy">{profile.fullName}</div>
            <div className="truncate text-label-sm text-on-primary-navy/75">{profile.label}</div>
          </div>
        </div>
        <Link
          href="/login"
          aria-label="Đăng xuất"
          className="flex min-h-[36px] min-w-[36px] items-center justify-center rounded-sm text-on-primary-navy hover:bg-primary-navy-hover"
        >
          <LogOut className="h-4 w-4" aria-hidden="true" />
        </Link>
      </div>
    </>
  );

  return (
    <div className="flex min-h-screen bg-surface-bg text-text-main xl:h-screen xl:overflow-hidden">
      {/* SHELL A: CONTROL DESKTOP SIDEBAR (280px — độc lập 100% với cột nội dung phải) */}
      <aside className="hidden h-full w-[280px] shrink-0 flex-col overflow-hidden border-r border-border-default bg-primary-navy text-on-primary-navy xl:flex">
        {renderSidebarBody()}
      </aside>

      {/* Responsive Drawer for <= 1279px */}
      {drawerOpen ? (
        <div
          className="fixed inset-0 z-50 flex xl:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Menu điều hướng Control"
        >
          <div className="fixed inset-0 bg-text-main/50" onClick={() => setDrawerOpen(false)} />
          <aside className="relative z-10 flex h-full w-[280px] max-w-[85vw] flex-col overflow-hidden bg-primary-navy text-on-primary-navy shadow-xl">
            {renderSidebarBody()}
          </aside>
        </div>
      ) : null}

      {/* MAIN WORKSPACE (cuộn độc lập bên phải) */}
      <div className="flex min-w-0 flex-1 flex-col xl:h-full xl:overflow-hidden">
        {/* Topbar — Stitch V22 exact layout */}
        <header className="sticky top-0 z-30 flex shrink-0 items-center justify-between gap-4 border-b border-border-default bg-surface px-6 py-3 xl:static">
          <div className="flex flex-1 items-center gap-3">
            <button
              type="button"
              aria-label="Mở menu điều hướng"
              onClick={() => setDrawerOpen(true)}
              className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-md border border-border-default bg-surface text-text-main hover:bg-surface-subtle xl:hidden"
            >
              <Menu className="h-5 w-5" aria-hidden="true" />
            </button>
            <div className="relative flex max-w-xl flex-1 items-center">
              <Search
                className="pointer-events-none absolute left-3 h-4 w-4 text-text-secondary"
                aria-hidden="true"
              />
              <input
                type="search"
                value={globalSearch}
                onChange={(e) => setGlobalSearch(e.target.value)}
                aria-label="Tìm kiếm toàn cục"
                placeholder="Tìm kiếm toàn cục: Biển số, SmartID, Đối tác, Giao dịch..."
                className="min-h-[40px] w-full rounded-md border border-border-default bg-surface-bg py-2 pl-10 pr-4 text-body-sm text-text-main placeholder:text-text-secondary focus:border-action-blue focus:outline-none focus:ring-2 focus:ring-action-blue/20"
              />
            </div>
          </div>

          <div className="relative flex items-center gap-3">
            <label className="inline-flex items-center gap-2 rounded-sm bg-primary-tint px-3 py-1.5 text-label-sm text-on-primary-tint">
              <Shield className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="hidden sm:inline">Vai trò:</span>
              <select
                aria-label="Chọn vai trò quản trị"
                value={role}
                onChange={(e) => setRole(e.target.value as PlatformRole)}
                className="cursor-pointer bg-transparent font-semibold text-on-primary-tint focus:outline-none"
              >
                <option value="SYS_ADMIN">Quản trị hệ thống</option>
                <option value="SYS_ACCOUNTANT">Kế toán nền tảng</option>
                <option value="SYS_SUPPORT">CSKH nền tảng</option>
              </select>
            </label>

            <button
              type="button"
              aria-label="Thông báo hệ thống"
              onClick={() => setNotifOpen((v) => !v)}
              className="relative flex h-10 w-10 items-center justify-center rounded-md border border-border-default bg-surface hover:bg-surface-subtle"
            >
              <Bell className="h-5 w-5 text-text-main" aria-hidden="true" />
              <span className="absolute -right-1 -top-1 flex h-5 w-5 items-center justify-center rounded-full bg-error text-label-sm text-on-error">
                4
              </span>
            </button>

            {notifOpen ? (
              <div className="absolute right-0 top-12 z-40 w-80 rounded-xl border border-border-default bg-surface p-4 shadow-lg">
                <div className="mb-2 flex items-center justify-between">
                  <span className="font-title text-sm font-semibold text-text-main">Thông báo hệ thống</span>
                  <button
                    type="button"
                    onClick={() => setNotifOpen(false)}
                    className="text-xs font-semibold text-action-blue hover:underline"
                  >
                    Đóng
                  </button>
                </div>
                <ul className="flex flex-col gap-2 text-xs text-text-secondary">
                  <li className="rounded-md bg-surface-bg p-2.5">
                    <strong className="text-text-main">3 hồ sơ đối tác mới</strong> đang chờ phê duyệt.
                  </li>
                  <li className="rounded-md bg-surface-bg p-2.5">
                    <strong className="text-text-main">CAM-HZ-IN02</strong> độ trễ nhận diện vượt ngưỡng 3s.
                  </li>
                  <li className="rounded-md bg-surface-bg p-2.5">
                    <strong className="text-text-main">Lê Thanh Hoa (SP-DRV-0005)</strong> quá hạn công nợ ví trả sau cần đối soát.
                  </li>
                </ul>
              </div>
            ) : null}
          </div>
        </header>

        {/* Main Content — Stitch V22 Breadcrumb + Page Header + Content (khung cuộn độc lập) */}
        <main className="flex min-h-0 flex-1 flex-col gap-6 p-6 xl:overflow-y-auto">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <nav
                aria-label="Breadcrumb"
                className="mb-1 flex items-center gap-2 text-body-sm text-on-surface-subtle"
              >
                <span>SmartPark Control</span>
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
                <span className="text-text-main">{currentItem?.breadcrumb ?? title}</span>
              </nav>
              <h1 className="font-title text-page-title text-text-main">{title}</h1>
              <p className="text-body-sm text-on-surface-subtle">{subtitle}</p>
            </div>
            {actions ? <div className="flex flex-wrap items-center gap-3">{actions}</div> : null}
          </div>

          {children}
        </main>
      </div>
    </div>
  );
}
