"use client";

// SRS Traceability: G02 (Public Driver-facing Gate Display — FR-M4-09 privacy-safe, no PII shown)
import Link from "next/link";
import { useState } from "react";
import { AlertTriangle, CheckCircle2, PhoneCall, QrCode, ShieldCheck } from "lucide-react";
import { computeAvailableCapacity, formatVnd } from "@smartpark/ui";
import { usePartner } from "@/components/PartnerContext";

type DisplayMode = "autopay" | "vietqr" | "monthly" | "exception";

const MODE_CONTENT: Record<
  DisplayMode,
  {
    badge: string;
    badgeCls: string;
    plate: string;
    entryTime: string;
    duration: string;
    fee: number;
    headline: string;
    instruction: string;
    showQr: boolean;
  }
> = {
  autopay: {
    badge: "ĐÃ THANH TOÁN — MỜI XE RA KHỎI BÃI",
    badgeCls: "bg-success-bg text-on-success-bg border-success/30",
    plate: "29-B1 123.45",
    entryTime: "08:15",
    duration: "02 giờ 30 phút",
    fee: 25000,
    headline: "Thanh toán tự động hoàn tất",
    instruction:
      "Phí gửi xe đã được thanh toán qua Ví SmartPark. Vui lòng di chuyển xe ra khỏi làn khi thanh chắn mở.",
    showQr: false,
  },
  vietqr: {
    badge: "CHỜ THANH TOÁN PHÍ GỬI XE",
    badgeCls: "bg-warning-bg text-on-warning-bg border-warning/30",
    plate: "29-B1 123.45",
    entryTime: "08:15",
    duration: "02 giờ 30 phút",
    fee: 25000,
    headline: "Quét mã để thanh toán tại cổng",
    instruction:
      "Mở ứng dụng ngân hàng hoặc SmartPark Go quét mã VietQR bên dưới. Hệ thống tự động mở cổng ngay khi nhận thanh toán.",
    showQr: true,
  },
  monthly: {
    badge: "VÉ THÁNG HỢP LỆ — MỜI ĐI QUA",
    badgeCls: "bg-success-bg text-on-success-bg border-success/30",
    plate: "30H-456.78",
    entryTime: "07:45",
    duration: "03 giờ 00 phút",
    fee: 0,
    headline: "Phương tiện thuộc gói vé tháng",
    instruction:
      "Đã xác thực biển số và quyền ra cổng hợp lệ (0 ₫). Vui lòng di chuyển an toàn qua làn ra.",
    showQr: false,
  },
  exception: {
    badge: "CẦN HỖ TRỢ — VUI LÒNG CHỜ BẢO VỆ",
    badgeCls: "bg-error-bg text-on-error-bg border-error/30",
    plate: "29-D2 889.10",
    entryTime: "09:20",
    duration: "01 giờ 25 phút",
    fee: 15000,
    headline: "Cần đối chiếu thủ công tại làn",
    instruction:
      "Biển số ảnh chụp chưa khớp hoàn toàn hoặc phương tiện đang bật khóa bảo vệ. Nhân viên trực cổng sẽ hỗ trợ ngay.",
    showQr: false,
  },
};

export default function GateDisplayPage() {
  const { currentLot, sessions } = usePartner();
  const [mode, setMode] = useState<DisplayMode>("autopay");
  const baseInfo = MODE_CONTENT[mode];
  const liveSession = sessions.find((s) => s.state !== "EXITED") ?? sessions[0] ?? null;
  const info = liveSession
    ? {
        ...baseInfo,
        plate: liveSession.plate,
        entryTime: liveSession.entryTime,
        fee: mode === "monthly" ? 0 : liveSession.fee,
      }
    : baseInfo;
  const displaySessionCode = liveSession ? liveSession.id.slice(0, 8).toUpperCase() : "CHỜ PHIÊN";
  const available = computeAvailableCapacity(currentLot);

  return (
    <div className="flex min-h-screen flex-col bg-primary-navy text-on-primary-navy">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-white/15 px-6 py-4">
        <div className="flex items-center gap-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src="/smartpark-logo.png"
            alt="SmartPark"
            className="h-11 w-11 rounded-xl bg-white p-1 object-contain"
          />
          <div>
            <h1 className="font-title text-xl font-bold tracking-tight">Màn hình Hiển thị tại Cổng</h1>
            <p className="text-sm text-white/80">
              {currentLot.name} • LÀN RA SỐ 01 • Còn trống{" "}
              <strong className="font-mono text-brand-yellow">
                {available}/{currentLot.capacity}
              </strong>{" "}
              chỗ
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setMode("autopay")}
            className={`min-h-[44px] rounded-lg px-3.5 text-xs font-semibold ${
              mode === "autopay"
                ? "bg-brand-yellow text-on-brand-yellow"
                : "border border-white/25 text-white hover:bg-white/10"
            }`}
          >
            Auto-Pay thành công
          </button>
          <button
            type="button"
            onClick={() => setMode("vietqr")}
            className={`min-h-[44px] rounded-lg px-3.5 text-xs font-semibold ${
              mode === "vietqr"
                ? "bg-action-blue text-white"
                : "border border-white/25 text-white hover:bg-white/10"
            }`}
          >
            Chờ thanh toán VietQR
          </button>
          <button
            type="button"
            onClick={() => setMode("monthly")}
            className={`min-h-[44px] rounded-lg px-3.5 text-xs font-semibold ${
              mode === "monthly"
                ? "bg-success text-white"
                : "border border-white/25 text-white hover:bg-white/10"
            }`}
          >
            Vé tháng hợp lệ
          </button>
          <button
            type="button"
            onClick={() => setMode("exception")}
            className={`min-h-[44px] rounded-lg px-3.5 text-xs font-semibold ${
              mode === "exception"
                ? "bg-error text-white"
                : "border border-white/25 text-white hover:bg-white/10"
            }`}
          >
            Ngoại lệ cổng
          </button>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center rounded-lg border border-white/30 px-3.5 text-xs font-semibold text-white hover:bg-white/10"
          >
            Về giả lập cổng
          </Link>
        </div>
      </header>

      <main className="mx-auto grid w-full max-w-6xl flex-1 grid-cols-1 items-center gap-6 p-6 lg:grid-cols-2">
        <section className="flex flex-col gap-5 rounded-3xl bg-surface p-8 text-text-main shadow-xl">
          <div className="text-xs font-bold uppercase tracking-wider text-text-secondary">
            Thông tin phương tiện tại làn ra
          </div>
          <div className="rounded-2xl border-2 border-primary-navy/15 bg-surface-bg px-6 py-5 text-center">
            <div className="text-xs font-semibold text-text-secondary">Biển số nhận diện</div>
            <div className="mt-1 font-mono text-4xl font-extrabold tracking-widest text-primary-navy sm:text-5xl">
              {info.plate}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4 rounded-2xl bg-surface-bg p-5 text-sm">
            <div>
              <div className="text-xs text-text-secondary">Giờ vào cổng</div>
              <div className="mt-1 font-mono text-lg font-bold text-primary-navy">
                {info.entryTime}
              </div>
            </div>
            <div>
              <div className="text-xs text-text-secondary">Thời lượng gửi</div>
              <div className="mt-1 font-mono text-lg font-bold text-primary-navy">
                {info.duration}
              </div>
            </div>
          </div>

          <div className="flex items-center justify-between rounded-2xl bg-primary-navy px-6 py-5 text-on-primary-navy">
            <span className="text-sm font-semibold text-white/80">Tổng phí gửi xe</span>
            <span className="font-mono text-3xl font-extrabold tabular-nums text-brand-yellow">
              {formatVnd(info.fee)}
            </span>
          </div>
        </section>

        <section className="flex flex-col items-center gap-5 rounded-3xl bg-surface p-8 text-center text-text-main shadow-xl">
          <span
            className={`inline-flex items-center gap-2 rounded-full border px-5 py-2 text-sm font-bold ${info.badgeCls}`}
          >
            {mode === "exception" ? (
              <AlertTriangle className="h-4 w-4" aria-hidden="true" />
            ) : mode === "vietqr" ? (
              <QrCode className="h-4 w-4" aria-hidden="true" />
            ) : (
              <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
            )}
            <span>{info.badge}</span>
          </span>

          <h2 className="font-title text-2xl font-bold text-primary-navy">{info.headline}</h2>
          <p className="max-w-md text-body-md text-text-secondary">{info.instruction}</p>

          {info.showQr ? (
            <div className="flex w-full max-w-sm flex-col items-center gap-3 rounded-2xl border-2 border-dashed border-action-blue bg-surface-bg p-6">
              <div className="flex h-36 w-36 items-center justify-center rounded-xl border border-border-default bg-surface text-primary-navy">
                <QrCode className="h-24 w-24" aria-hidden="true" />
              </div>
              <div className="font-mono text-xs font-bold text-primary-navy">
                MÃ VIETQR THANH TOÁN NHANH • {formatVnd(info.fee)} • PHIÊN #{displaySessionCode}
              </div>
            </div>
          ) : (
            <div className="flex w-full max-w-sm items-center justify-center gap-2 rounded-2xl bg-surface-bg p-5 text-sm font-semibold text-primary-navy">
              <ShieldCheck className="h-5 w-5 text-success" aria-hidden="true" />
              <span>
                {mode === "exception"
                  ? "Đã gửi cảnh báo tới thiết bị nhân viên trực cổng"
                  : "Trạng thái an ninh hợp lệ — Đang chờ xác nhận xe qua làn"}
              </span>
            </div>
          )}
        </section>
      </main>

      <footer className="flex flex-wrap items-center justify-between gap-3 border-t border-white/15 px-6 py-3 text-xs text-white/75">
        <div className="flex items-center gap-2">
          <PhoneCall className="h-4 w-4 text-brand-yellow" aria-hidden="true" />
          <span>Hỗ trợ bãi xe 24/7: 1900 6868</span>
        </div>
        <span>Màn hình công khai tại làn — Không hiển thị thông tin cá nhân hay số dư ví.</span>
      </footer>
    </div>
  );
}
