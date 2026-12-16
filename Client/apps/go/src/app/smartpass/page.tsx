"use client";

// SRS Traceability: U05 (SmartPass Dynamic QR 60s single-use), U29 (Journey State), U08 (Find My Car)
import Link from "next/link";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Copy, RefreshCw, Sparkles, UserCheck, Wallet, WifiOff } from "lucide-react";
import { formatVnd, type LiveSmartPassQrResponse } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoSmartPassPage() {
  const {
    backendConnected,
    userFullName,
    userSmartId,
    sessionPaid,
    activeSession,
    vehicles,
    parkingNote,
    saveParkingNoteLive,
    issueSmartPassQrLive,
  } = useGo();

  const [qrData, setQrData] = useState<LiveSmartPassQrResponse | null>(null);
  const [secondsLeft, setSecondsLeft] = useState(60);
  const [qrLoading, setQrLoading] = useState(false);
  const [copied, setCopied] = useState(false);
  const [noteInput, setNoteInput] = useState(parkingNote);
  const [noteStatus, setNoteStatus] = useState<{ ok: boolean; text: string } | null>(null);

  const fetchFreshQr = useCallback(async () => {
    setQrLoading(true);
    setCopied(false);
    const res = await issueSmartPassQrLive();
    setQrLoading(false);
    if (res.ok && res.data) {
      setQrData(res.data);
      setSecondsLeft(res.data.ttlSeconds || 60);
    }
  }, [issueSmartPassQrLive]);

  useEffect(() => {
    if (!backendConnected) return;
    void fetchFreshQr();
  }, [backendConnected, fetchFreshQr]);

  useEffect(() => {
    if (!qrData) return;
    const timer = window.setInterval(() => {
      setSecondsLeft((prev) => {
        if (prev <= 1) {
          void fetchFreshQr();
          return 60;
        }
        return prev - 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [qrData, fetchFreshQr]);

  useEffect(() => {
    setNoteInput(parkingNote);
  }, [parkingNote]);

  const primaryPlate = activeSession?.plate ?? vehicles[0]?.plate ?? "Chưa có biển số";
  const primaryType =
    (activeSession?.vehicleType ?? vehicles[0]?.vehicleType) === "CAR"
      ? "Ô tô"
      : (activeSession?.vehicleType ?? vehicles[0]?.vehicleType) === "EBIKE"
        ? "Xe điện"
        : "Xe máy";

  async function handleSaveNote(e: FormEvent) {
    e.preventDefault();
    const res = await saveParkingNoteLive(noteInput);
    setNoteStatus({ ok: res.ok, text: res.message });
  }

  async function handleCopyQr() {
    if (!qrData?.qrToken) return;
    try {
      await navigator.clipboard.writeText(qrData.qrToken);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  }

  return (
    <GoShell
      headerTitle="SmartPass hành trình"
      headerSubtitle={`${userFullName} • ${userSmartId}`}
      headerRight={
        <Link
          href="/wallet"
          className="rounded-md bg-primary-navy-hover px-3 py-2 font-label text-label-sm"
        >
          Lịch sử
        </Link>
      }
    >
      <section className="flex items-center justify-between gap-2 rounded-xl border border-border-default bg-surface p-3">
        <span className="font-label text-label-sm text-text-secondary">Trạng thái hành trình</span>
        <span
          className={`rounded-sm px-2 py-1 font-label text-label-sm ${
            sessionPaid
              ? "bg-success-bg text-on-success-bg"
              : "bg-action-tint text-on-action-tint"
          }`}
        >
          {sessionPaid ? "Đã thanh toán • Chờ ra cổng" : "Đang gửi xe"}
        </span>
      </section>

      {/* High-Contrast Dynamic QR Card — Stitch V22 U05/U29 */}
      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border-default bg-surface p-5 text-center shadow-sm">
        <div className="flex w-full items-center justify-between text-label-sm">
          <span className="rounded-sm bg-yellow-tint px-2 py-1 font-label text-on-yellow-tint">
            {primaryPlate} • {primaryType}
          </span>
          <span className="rounded-sm bg-success-bg px-2 py-1 font-mono font-semibold text-on-success-bg">
            Hiệu lực {secondsLeft}s
          </span>
        </div>

        <div className="relative flex h-48 w-48 items-center justify-center rounded-xl border-2 border-primary-navy bg-surface p-3">
          <svg
            viewBox="0 0 100 100"
            className="h-full w-full text-primary-navy"
            aria-label={`Mã QR SmartPass ${qrData?.qrToken ?? "đang tạo"}`}
          >
            <rect x="6" y="6" width="28" height="28" fill="none" stroke="currentColor" strokeWidth="6" />
            <rect x="14" y="14" width="12" height="12" fill="currentColor" />
            <rect x="66" y="6" width="28" height="28" fill="none" stroke="currentColor" strokeWidth="6" />
            <rect x="74" y="14" width="12" height="12" fill="currentColor" />
            <rect x="6" y="66" width="28" height="28" fill="none" stroke="currentColor" strokeWidth="6" />
            <rect x="14" y="74" width="12" height="12" fill="currentColor" />
            <rect x="42" y="10" width="14" height="14" fill="currentColor" />
            <rect x="42" y="34" width="16" height="16" fill="currentColor" />
            <rect x="10" y="42" width="20" height="12" fill="currentColor" />
            <rect x="66" y="42" width="24" height="14" fill="currentColor" />
            <rect x="44" y="64" width="22" height="12" fill="currentColor" />
            <rect x="74" y="66" width="18" height="24" fill="currentColor" />
          </svg>
        </div>

        <div className="flex w-full items-center justify-between gap-2 rounded-lg border border-border-default bg-surface-bg px-3 py-2">
          <div className="text-left">
            <div className="text-[11px] text-text-secondary">Mã QR động 1 lần (đưa bảo vệ quét tại cổng)</div>
            <div className="font-mono text-sm font-bold tracking-wider text-primary-navy">
              {qrData?.qrToken ?? (qrLoading ? "Đang cấp mã từ Backend..." : "Chưa kết nối")}
            </div>
          </div>
          <button
            type="button"
            disabled={!qrData?.qrToken}
            onClick={handleCopyQr}
            className="inline-flex min-h-[36px] items-center gap-1 rounded-md border border-border-strong bg-surface px-2.5 text-xs font-semibold text-text-main hover:bg-surface-subtle disabled:opacity-50"
          >
            <Copy className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{copied ? "Đã chép" : "Sao chép"}</span>
          </button>
        </div>

        <button
          type="button"
          disabled={qrLoading}
          onClick={() => void fetchFreshQr()}
          className="flex min-h-[44px] items-center gap-2 rounded-lg border border-border-strong bg-surface-bg px-4 py-2 font-label text-label-sm disabled:opacity-50"
        >
          <RefreshCw className={`h-4 w-4 text-action-blue ${qrLoading ? "animate-spin" : ""}`} aria-hidden="true" />
          <span>{qrLoading ? "Đang làm mới..." : "Làm mới mã QR"}</span>
        </button>

        <p className="text-body-sm text-text-secondary">
          Mã SmartPass QR chỉ có hiệu lực 60 giây, dùng 1 lần chống chụp lại và phải khớp cùng biển số xe tại cổng ra.
        </p>
      </section>

      {/* Active Session & Find My Car */}
      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <div className="flex items-start justify-between">
          <div>
            <div className="font-title text-card-title text-text-main">
              {activeSession ? `Phiên đang gửi #${activeSession.shortCode}` : "Chưa có phiên gửi đang hoạt động"}
            </div>
            <div className="text-body-sm text-text-secondary">
              {activeSession
                ? `${activeSession.lotName} • Vào lúc ${activeSession.entryTime}`
                : "Đưa mã QR SmartPass khi đi qua cổng vào để bắt đầu phiên gửi"}
            </div>
          </div>
          <span className="font-mono text-mono-lg tabular-nums text-action-blue">
            {activeSession ? (sessionPaid ? "0 ₫" : formatVnd(activeSession.fee)) : "0 ₫"}
          </span>
        </div>

        <form onSubmit={handleSaveNote} className="flex flex-col gap-2 rounded-lg bg-surface-bg p-3">
          <label className="font-label text-label-sm text-text-main">
            Ghi nhớ vị trí đỗ (tự ghi chú)
          </label>
          <div className="flex gap-2">
            <input
              type="text"
              aria-label="Ghi chú vị trí đỗ xe"
              value={noteInput}
              onChange={(e) => {
                setNoteInput(e.target.value);
                setNoteStatus(null);
              }}
              className="min-h-[44px] flex-1 rounded-md border border-border-strong bg-surface px-3 text-body-sm"
            />
            <button
              type="submit"
              disabled={!activeSession}
              className="min-h-[44px] rounded-md bg-primary-navy px-3 font-label text-label-sm text-on-primary-navy disabled:opacity-50"
            >
              Lưu
            </button>
          </div>
          <div className="flex items-center justify-between text-label-sm text-text-secondary">
            <span>Ghi chú vị trí giúp tìm xe nhanh trong hầm gửi</span>
            {noteStatus ? (
              <span className={`font-label ${noteStatus.ok ? "text-success" : "text-error"}`}>
                {noteStatus.text}
              </span>
            ) : null}
          </div>
        </form>

        <div className="grid grid-cols-2 gap-2">
          <Link
            href="/payment"
            className="flex min-h-[52px] items-center justify-center gap-2 rounded-xl bg-action-blue font-label text-label-md text-on-action-blue"
          >
            <Wallet className="h-5 w-5" aria-hidden="true" />
            <span>{sessionPaid ? "Biên nhận" : "Thanh toán"}</span>
          </Link>
          <Link
            href="/booking"
            className="flex min-h-[52px] items-center justify-center gap-2 rounded-xl border border-border-strong font-label text-label-md text-text-main"
          >
            <Sparkles className="h-5 w-5 text-warning-text" aria-hidden="true" />
            <span>Đặt chỗ</span>
          </Link>
        </div>
      </section>

      <div className="grid grid-cols-2 gap-3">
        <Link
          href="/profile"
          className="flex min-h-[48px] items-center justify-center gap-2 rounded-xl border border-border-default bg-surface px-3 font-label text-label-sm"
        >
          <UserCheck className="h-4 w-4 text-primary-navy" aria-hidden="true" />
          <span>Ủy quyền lấy xe</span>
        </Link>
        <Link
          href="/offline-voucher"
          className="flex min-h-[48px] items-center justify-center gap-2 rounded-xl border border-border-default bg-surface px-3 font-label text-label-sm"
        >
          <WifiOff className="h-4 w-4 text-warning-text" aria-hidden="true" />
          <span>Phiếu ra Offline</span>
        </Link>
      </div>
    </GoShell>
  );
}
