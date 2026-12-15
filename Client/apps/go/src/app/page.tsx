"use client";

// SRS Traceability: U00 (Go Mobile Home — Active vs Idle state, Wallet, SmartPass, Quick Utilities)
import Link from "next/link";
import { useState } from "react";
import {
  ArrowRight,
  Building2,
  CalendarCheck,
  LayoutGrid,
  MapPin,
  PlusCircle,
  QrCode,
  Sparkles,
  Ticket,
} from "lucide-react";
import { formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoHomePage() {
  const { mainBalance, bonusBalance, sessionPaid, activeSession, vehicles } = useGo();
  const [homeState, setHomeState] = useState<"active" | "idle">("active");
  const primaryPlate = activeSession?.plate ?? vehicles[0]?.plate ?? "Chưa đăng ký xe";

  return (
    <GoShell>
      {/* Home State Switcher — Stitch V22 U00 */}
      <div
        className="flex items-center justify-between rounded-xl bg-surface-subtle p-1"
        role="tablist"
        aria-label="Trạng thái gửi xe"
      >
        <button
          type="button"
          role="tab"
          aria-selected={homeState === "active"}
          onClick={() => setHomeState("active")}
          className={`min-h-[40px] flex-1 rounded-lg font-label text-label-sm transition-colors ${
            homeState === "active"
              ? "bg-surface text-primary-navy shadow-sm"
              : "text-on-surface-subtle"
          }`}
        >
          Đang gửi xe
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={homeState === "idle"}
          onClick={() => setHomeState("idle")}
          className={`min-h-[40px] flex-1 rounded-lg font-label text-label-sm transition-colors ${
            homeState === "idle"
              ? "bg-surface text-primary-navy shadow-sm"
              : "text-on-surface-subtle"
          }`}
        >
          Chưa có phiên gửi
        </button>
      </div>

      {/* Wallet Summary Card */}
      <section className="flex items-center justify-between gap-3 rounded-xl border border-border-default bg-surface p-4">
        <div>
          <div className="text-label-sm text-text-secondary">Ví chính SmartPark</div>
          <div className="font-mono text-page-title-mobile tabular-nums text-text-main">
            {formatVnd(mainBalance)}
          </div>
          <div className="text-label-sm text-success">Ví thưởng: {formatVnd(bonusBalance)}</div>
        </div>
        <Link
          href="/topup"
          className="flex min-h-[48px] items-center gap-2 rounded-md bg-action-blue px-4 py-2 font-label text-label-md text-on-action-blue"
        >
          <PlusCircle className="h-5 w-5" aria-hidden="true" />
          <span>Nạp tiền</span>
        </Link>
      </section>

      {/* Prominent SmartPass Action Card */}
      <Link
        href="/smartpass"
        className="flex items-center justify-between gap-4 rounded-2xl bg-brand-yellow p-5 text-on-brand-yellow shadow-sm"
      >
        <div className="flex flex-col gap-1">
          <h2 className="font-title text-section-title">SmartPass vào/ra bãi</h2>
          <p className="text-body-sm text-on-brand-yellow/90">
            {primaryPlate} • Đưa mã QR cho bảo vệ hoặc cổng
          </p>
          <span className="mt-1 inline-flex items-center gap-1 font-label text-label-md underline">
            Mở mã QR ngay <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </span>
        </div>
        <div className="flex h-16 w-16 shrink-0 items-center justify-center rounded-xl bg-surface text-primary-navy">
          <QrCode className="h-10 w-10" aria-hidden="true" />
        </div>
      </Link>

      {/* Active vs Idle Session Card */}
      {homeState === "active" && activeSession ? (
        <section className="flex flex-col gap-3 rounded-xl border border-action-blue bg-surface p-4">
          <div className="flex items-start justify-between gap-2">
            <div>
              <span className="text-label-sm font-semibold text-action-blue">
                {sessionPaid ? "ĐÃ THANH TOÁN • CHỜ RA CỔNG" : `ĐANG GỬI XE • #${activeSession.shortCode}`}
              </span>
              <h3 className="font-title text-card-title text-text-main">{activeSession.lotName}</h3>
              <p className="text-body-sm text-text-secondary">
                Vào lúc {activeSession.entryTime} • Biển số {activeSession.plate}
              </p>
            </div>
            <div className="text-right">
              <span className="block text-label-sm text-text-secondary">Phí tạm tính</span>
              <span className="font-mono text-mono-lg tabular-nums text-action-blue">
                {sessionPaid ? "0 ₫" : formatVnd(activeSession.fee)}
              </span>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-2">
            <Link
              href="/smartpass"
              className="flex min-h-[48px] items-center justify-center rounded-lg border border-border-strong font-label text-label-sm text-text-main"
            >
              Chi tiết &amp; Vị trí
            </Link>
            <Link
              href="/payment"
              className="flex min-h-[48px] items-center justify-center rounded-lg bg-action-blue font-label text-label-sm text-on-action-blue"
            >
              {sessionPaid ? "Xem biên nhận" : "Thanh toán"}
            </Link>
          </div>
        </section>
      ) : (
        <section className="flex items-center justify-between gap-3 rounded-xl border border-border-default bg-surface p-4">
          <div>
            <h3 className="font-title text-card-title text-text-main">Chưa có xe đang gửi</h3>
            <p className="text-body-sm text-text-secondary">
              Tìm bãi gần bạn hoặc mở SmartPass khi đến cổng.
            </p>
          </div>
          <Link
            href="/discover"
            className="flex min-h-[48px] shrink-0 items-center justify-center rounded-lg bg-primary-navy px-4 font-label text-label-sm text-on-primary-navy"
          >
            Tìm bãi
          </Link>
        </section>
      )}

      {/* Quick Utilities 3x2 Grid — Stitch V22 U00 */}
      <section aria-label="Tiện ích nhanh" className="grid grid-cols-3 gap-3">
        <Link
          href="/discover"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-action-tint text-on-action-tint">
            <MapPin className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Tìm bãi</span>
        </Link>
        <Link
          href="/booking"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-yellow-tint text-on-yellow-tint">
            <CalendarCheck className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Đặt chỗ</span>
        </Link>
        <Link
          href="/profile"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-success-bg text-on-success-bg">
            <Ticket className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Xe &amp; Vé</span>
        </Link>
        <Link
          href="/profile"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-primary-tint text-on-primary-tint">
            <Building2 className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Cư dân</span>
        </Link>
        <Link
          href="/offline-voucher"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-yellow-tint text-on-yellow-tint">
            <Sparkles className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Phiếu Offline</span>
        </Link>
        <Link
          href="/wallet"
          className="flex min-h-[92px] flex-col items-center justify-center gap-2 rounded-xl border border-border-default bg-surface p-3 text-center"
        >
          <span className="flex h-10 w-10 items-center justify-center rounded-md bg-surface-subtle text-on-surface-subtle">
            <LayoutGrid className="h-5 w-5" aria-hidden="true" />
          </span>
          <span className="font-label text-label-sm text-text-main">Ví &amp; Gói</span>
        </Link>
      </section>
    </GoShell>
  );
}
