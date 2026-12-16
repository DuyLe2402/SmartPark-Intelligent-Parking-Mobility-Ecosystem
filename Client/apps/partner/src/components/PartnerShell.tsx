"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState, type FormEvent, type ReactNode } from "react";
import {
  ArrowDownCircle,
  ArrowUpCircle,
  Banknote,
  Building2,
  CarFront,
  Cctv,
  ChevronRight,
  Clock,
  LayoutDashboard,
  LifeBuoy,
  LogOut,
  MapPin,
  Menu,
  Settings,
  Sparkles,
  UsersRound,
  WifiOff,
  X,
} from "lucide-react";
import { computeAvailableCapacity, type PartnerRole } from "@smartpark/ui";
import { usePartner } from "./PartnerContext";

const PARTNER_NAV = [
  { href: "/", label: "1. Tổng quan", breadcrumb: "Tổng quan", icon: LayoutDashboard },
  { href: "/operations", label: "2. Vận hành bãi xe", breadcrumb: "Vận hành bãi xe", icon: CarFront },
  { href: "/residents", label: "3. Khách hàng và cư dân", breadcrumb: "Khách hàng & cư dân", icon: Building2 },
  { href: "/finance", label: "4. Tài chính", breadcrumb: "Tài chính", icon: Banknote },
  { href: "/services", label: "5. Dịch vụ và kinh doanh", breadcrumb: "Dịch vụ & kinh doanh", icon: Sparkles },
  { href: "/staff", label: "6. Nhân sự và ca trực", breadcrumb: "Nhân sự & ca trực", icon: UsersRound },
  { href: "/settings", label: "7. Thiết lập bãi", breadcrumb: "Thiết lập bãi", icon: Settings },
  { href: "/devices", label: "8. Thiết bị và bảo mật", breadcrumb: "Thiết bị & bảo mật", icon: Cctv },
  { href: "/support", label: "9. Hỗ trợ", breadcrumb: "Hỗ trợ", icon: LifeBuoy },
];

const MOBILE_BOTTOM_NAV = [
  { href: "/", label: "Trang chủ", icon: LayoutDashboard },
  { href: "/operations", label: "Vận hành", icon: CarFront },
  { href: "/residents", label: "Khách hàng", icon: Building2 },
  { href: "/finance", label: "Tài chính", icon: Banknote },
  { href: "/settings", label: "Thêm", icon: Menu },
];

const ROLE_LABELS: Record<PartnerRole, string> = {
  OWNER: "Chủ bãi xe",
  MANAGER: "Quản lý bãi",
  GUARD: "Bảo vệ trực cổng",
};

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "SP";
  if (parts.length === 1) return parts[0]!.slice(0, 2).toUpperCase();
  return (parts[0]![0]! + parts[parts.length - 1]![0]!).toUpperCase();
}

export function PartnerShell({
  title,
  actions,
  children,
}: {
  title: string;
  actions?: ReactNode;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const {
    role,
    currentUser,
    lots,
    selectedLotId,
    setSelectedLotId,
    currentLot,
    offlineMode,
    offlineQueueCount,
    recordVehicleEntry,
    logoutPartner,
  } = usePartner();

  const [entryModalOpen, setEntryModalOpen] = useState(false);
  const [plate, setPlate] = useState("29-B1 567.89");
  const [vehicleType, setVehicleType] = useState("Xe máy");
  const [entryFeedback, setEntryFeedback] = useState<{ ok: boolean; message: string } | null>(null);

  const displayName = currentUser?.fullName ?? "Chưa đăng nhập";
  const displayInitials = getInitials(displayName);
  const roleLabel = ROLE_LABELS[role];
  const currentNav = PARTNER_NAV.find((n) => n.href === pathname);

  async function handleLogout() {
    await logoutPartner();
    router.push("/login");
  }

  function handleQuickEntry(e: FormEvent) {
    e.preventDefault();
    const res = recordVehicleEntry(plate, vehicleType);
    setEntryFeedback(res);
  }

  return (
    <div className="flex min-h-screen bg-surface-bg text-text-main pb-20 lg:h-screen lg:overflow-hidden lg:pb-0">
      {/* SHELL C: PARTNER DESKTOP SIDEBAR (280px — độc lập 100% với cột nội dung phải) */}
      <aside className="hidden h-full w-[280px] shrink-0 flex-col overflow-hidden border-r border-border-default bg-primary-navy text-on-primary-navy lg:flex">
        <div className="flex shrink-0 items-center gap-3 border-b border-white/10 px-5 py-4">
          <Link href="/" className="flex items-center gap-3">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img
              src="/smartpark-logo.png"
              alt="SmartPark"
              className="h-10 w-10 shrink-0 rounded-lg object-contain ring-1 ring-white/15"
            />
            <div>
              <div className="font-title text-card-title text-on-primary-navy">SmartPark Partner</div>
              <div className="text-label-sm text-on-primary-navy/75">Quản trị bãi xe</div>
            </div>
          </Link>
        </div>

        {/* 9 Partner Business Centers */}
        <nav
          aria-label="Điều hướng SmartPark Partner"
          className="flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto px-3 py-4"
        >
          {PARTNER_NAV.map((item) => {
            const Icon = item.icon;
            const active = pathname === item.href;
            return (
              <Link
                key={item.href}
                href={item.href}
                prefetch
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

        <div className="flex shrink-0 items-center justify-between gap-3 border-t border-white/10 p-4">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand-yellow font-label text-label-md text-on-brand-yellow">
              {displayInitials}
            </div>
            <div className="min-w-0">
              <div className="truncate text-label-md text-on-primary-navy">{displayName}</div>
              <div className="truncate text-label-sm text-on-primary-navy/75">
                {roleLabel} {currentUser?.smartId ? `• ${currentUser.smartId}` : ""}
              </div>
            </div>
          </div>
          <button
            type="button"
            onClick={() => void handleLogout()}
            aria-label="Đăng xuất Partner"
            title="Đăng xuất để đổi tài khoản bãi khác"
            className="flex min-h-[36px] min-w-[36px] items-center justify-center rounded-sm text-on-primary-navy/80 hover:bg-primary-navy-hover hover:text-white"
          >
            <LogOut className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </aside>

      {/* MAIN WORKSPACE (cuộn độc lập bên phải) */}
      <div className="flex min-w-0 flex-1 flex-col lg:h-full lg:overflow-hidden">
        {/* Topbar with Lot Selector + Shift + XE VÀO / XE RA */}
        <header className="sticky top-0 z-30 flex shrink-0 flex-wrap items-center justify-between gap-3 border-b border-border-default bg-surface px-4 py-3 lg:static lg:px-6">
          <div className="flex flex-wrap items-center gap-2.5">
            <label className="flex items-center gap-2 rounded-md border border-border-strong bg-surface-bg px-3 py-2">
              <MapPin className="h-4 w-4 shrink-0 text-action-blue" aria-hidden="true" />
              <select
                aria-label="Chọn bãi xe đang quản lý"
                value={selectedLotId}
                onChange={(e) => setSelectedLotId(e.target.value)}
                className="bg-transparent pr-2 text-label-md text-text-main focus:outline-none"
              >
                {lots.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name} ({computeAvailableCapacity(l)}/{l.capacity} trống)
                  </option>
                ))}
              </select>
            </label>

            <span
              className={`inline-flex items-center gap-2 rounded-sm px-3 py-1.5 text-label-sm ${
                offlineMode
                  ? "bg-warning-bg text-on-warning-bg"
                  : "bg-success-bg text-on-success-bg"
              }`}
            >
              {offlineMode ? (
                <>
                  <WifiOff className="h-4 w-4" aria-hidden="true" />
                  <span>Ngoại tuyến • {offlineQueueCount} lượt chờ đồng bộ</span>
                </>
              ) : (
                <>
                  <Clock className="h-4 w-4" aria-hidden="true" />
                  <span>Ca sáng 06:00–14:00 • Đã đồng bộ</span>
                </>
              )}
            </span>

            <span className="inline-flex items-center gap-1.5 rounded-sm bg-primary-tint px-3 py-1.5 text-label-sm text-on-primary-tint">
              <span className="hidden sm:inline">Quyền tại bãi này:</span>
              <strong className="font-semibold">{roleLabel}</strong>
              <span className="text-xs opacity-75">({lots.length} bãi được cấp quyền)</span>
            </span>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => {
                setEntryFeedback(null);
                setEntryModalOpen(true);
              }}
              className="inline-flex min-h-[44px] items-center gap-2 rounded-md bg-brand-yellow px-4 py-2 font-label text-label-md text-on-brand-yellow hover:opacity-95"
            >
              <ArrowDownCircle className="h-4 w-4" aria-hidden="true" />
              <span>XE VÀO</span>
            </button>
            <Link
              href="/operations"
              className="inline-flex min-h-[44px] items-center gap-2 rounded-md bg-action-blue px-4 py-2 font-label text-label-md text-on-action-blue hover:bg-action-blue-hover"
            >
              <ArrowUpCircle className="h-4 w-4" aria-hidden="true" />
              <span>XE RA</span>
            </Link>
          </div>
        </header>

        <main className="flex min-h-0 flex-1 flex-col gap-6 p-4 lg:overflow-y-auto lg:p-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <nav
                aria-label="Breadcrumb"
                className="mb-1 flex items-center gap-2 text-body-sm text-on-surface-subtle"
              >
                <span>{currentLot.name}</span>
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
                <span className="text-text-main">{currentNav?.breadcrumb ?? title}</span>
              </nav>
              <h1 className="font-title text-page-title-mobile text-text-main lg:text-page-title">
                {title}
              </h1>
            </div>
            {actions ? <div className="flex flex-wrap items-center gap-2">{actions}</div> : null}
          </div>

          {children}
        </main>
      </div>

      {/* SHELL D: PARTNER MOBILE 5-ITEM BOTTOM NAV */}
      <nav
        aria-label="Điều hướng Partner Mobile"
        className="fixed bottom-0 left-0 right-0 z-40 grid grid-cols-5 border-t border-border-default bg-surface px-2 py-2 lg:hidden"
      >
        {MOBILE_BOTTOM_NAV.map((item) => {
          const Icon = item.icon;
          const active = pathname === item.href;
          return (
            <Link
              key={item.href}
              href={item.href}
              aria-current={active ? "page" : undefined}
              className={`flex min-h-[48px] flex-col items-center justify-center gap-1 ${
                active ? "font-semibold text-action-blue" : "text-on-surface-subtle"
              }`}
            >
              <Icon className="h-5 w-5" aria-hidden="true" />
              <span className="text-[12px]">{item.label}</span>
            </Link>
          );
        })}
      </nav>

      {/* Quick Entry Modal — Stitch V22 */}
      {entryModalOpen ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="quick-entry-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-text-main/50 p-4"
        >
          <div className="flex w-full max-w-md flex-col gap-4 rounded-2xl border border-border-default bg-surface p-6 shadow-xl">
            <div className="flex items-center justify-between">
              <h2 id="quick-entry-title" className="font-title text-section-title text-text-main">
                Ghi nhận xe vào nhanh
              </h2>
              <button
                type="button"
                onClick={() => setEntryModalOpen(false)}
                aria-label="Đóng hộp thoại"
                className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-sm text-text-secondary hover:bg-surface-subtle"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>
            <form onSubmit={handleQuickEntry} className="flex flex-col gap-4">
              <label className="flex flex-col gap-1">
                <span className="text-label-sm text-text-secondary">Biển số xe</span>
                <input
                  type="text"
                  required
                  value={plate}
                  onChange={(e) => setPlate(e.target.value)}
                  className="min-h-[44px] rounded-md border border-border-strong bg-surface-bg px-3 font-mono text-mono-md text-text-main"
                />
              </label>
              <label className="flex flex-col gap-1">
                <span className="text-label-sm text-text-secondary">Loại phương tiện</span>
                <select
                  value={vehicleType}
                  onChange={(e) => setVehicleType(e.target.value)}
                  className="min-h-[44px] rounded-md border border-border-strong bg-surface-bg px-3 text-body-sm text-text-main"
                >
                  <option value="Xe máy">Xe máy</option>
                  <option value="Ô tô con">Ô tô con</option>
                </select>
              </label>
              {entryFeedback ? (
                <div
                  role="alert"
                  className={`rounded-md p-3 text-label-sm ${
                    entryFeedback.ok
                      ? "bg-success-bg text-on-success-bg"
                      : "bg-error-bg text-on-error-bg"
                  }`}
                >
                  {entryFeedback.message}
                </div>
              ) : null}
              <div className="flex items-center justify-end gap-2">
                <Link
                  href="/operations"
                  onClick={() => setEntryModalOpen(false)}
                  className="min-h-[44px] rounded-md border border-border-strong px-4 py-2.5 text-label-md text-text-main"
                >
                  Mở màn hình cổng
                </Link>
                <button
                  type="submit"
                  className="min-h-[44px] rounded-md bg-brand-yellow px-4 py-2 font-label text-label-md text-on-brand-yellow"
                >
                  Xác nhận xe vào
                </button>
              </div>
            </form>
          </div>
        </div>
      ) : null}
    </div>
  );
}
