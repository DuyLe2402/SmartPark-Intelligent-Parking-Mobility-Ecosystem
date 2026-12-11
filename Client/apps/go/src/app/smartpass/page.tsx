"use client";

// SRS Traceability: U05 (SmartPass Dynamic QR), U29 (Journey State), U08 (Find My Car)
import Link from "next/link";
import { useState, type FormEvent } from "react";
import { RefreshCw, Sparkles, UserCheck, Wallet, WifiOff } from "lucide-react";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoSmartPassPage() {
  const { sessionPaid, parkingNote, setParkingNote } = useGo();
  const [qrVersion, setQrVersion] = useState(1);
  const [noteInput, setNoteInput] = useState(parkingNote);
  const [noteSaved, setNoteSaved] = useState(false);

  function handleSaveNote(e: FormEvent) {
    e.preventDefault();
    setParkingNote(noteInput);
    setNoteSaved(true);
  }

  return (
    <GoShell
      headerTitle="SmartPass hành trình"
      headerSubtitle="Nguyễn Minh An • SP-849201"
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

      {/* High-Contrast QR Card — Stitch V22 U05/U29 */}
      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border-default bg-surface p-5 text-center shadow-sm">
        <div className="flex w-full items-center justify-between text-label-sm">
          <span className="rounded-sm bg-yellow-tint px-2 py-1 font-label text-on-yellow-tint">
            29-B1 123.45 • Xe máy
          </span>
          <span className="rounded-sm bg-success-bg px-2 py-1 font-label text-on-success-bg">
            QR sẵn sàng #{qrVersion}
          </span>
        </div>

        <div className="relative flex h-48 w-48 items-center justify-center rounded-xl border-2 border-primary-navy bg-surface p-3">
          <svg
            viewBox="0 0 100 100"
            className="h-full w-full text-primary-navy"
            aria-label={`Mã QR SmartPass phiên bản ${qrVersion}`}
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

        <button
          type="button"
          onClick={() => setQrVersion((v) => v + 1)}
          className="flex min-h-[44px] items-center gap-2 rounded-lg border border-border-strong bg-surface-bg px-4 py-2 font-label text-label-sm"
        >
          <RefreshCw className="h-4 w-4 text-action-blue" aria-hidden="true" />
          <span>Làm mới mã QR</span>
        </button>

        <p className="text-body-sm text-text-secondary">
          Tăng độ sáng màn hình khi đưa vào máy quét cổng. Mã QR tự động làm mới sau 60 giây.
        </p>
      </section>

      {/* Active Session & Find My Car */}
      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <div className="flex items-start justify-between">
          <div>
            <div className="font-title text-card-title text-text-main">Phiên đang gửi #SES-901</div>
            <div className="text-body-sm text-text-secondary">SmartPark Cầu Giấy • Vào lúc 08:15</div>
          </div>
          <span className="font-mono text-mono-lg tabular-nums text-action-blue">
            {sessionPaid ? "0 ₫" : "25.000 ₫"}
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
                setNoteSaved(false);
              }}
              className="min-h-[44px] flex-1 rounded-md border border-border-strong bg-surface px-3 text-body-sm"
            />
            <button
              type="submit"
              className="min-h-[44px] rounded-md bg-primary-navy px-3 font-label text-label-sm text-on-primary-navy"
            >
              Lưu
            </button>
          </div>
          <div className="flex items-center justify-between text-label-sm text-text-secondary">
            <span>Ảnh vị trí đỗ: Đã lưu 1 ảnh (08:18)</span>
            {noteSaved ? <span className="font-label text-success">Đã lưu ghi chú ✓</span> : null}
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
