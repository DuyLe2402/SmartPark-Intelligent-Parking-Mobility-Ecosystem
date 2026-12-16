"use client";

// SRS Traceability: A05-A06 (Vehicle Entry/Exit, PAID !== EXITED, FR-M3-04 Plate + QR + Theft-Lock), A16 (Camera Evidence)
import Link from "next/link";
import { useState } from "react";
import { Camera, Monitor, QrCode, ShieldAlert, WifiOff } from "lucide-react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

export default function PartnerOperationsPage() {
  const {
    sessions,
    offlineMode,
    setOfflineMode,
    markSessionPaidLive,
    confirmVehicleExitedLive,
    saveEvidence,
  } = usePartner();

  const [selectedSessionId, setSelectedSessionId] = useState<string>("");
  const [exitPlate, setExitPlate] = useState("");
  const [qrToken, setQrToken] = useState("");
  const [manualOverride, setManualOverride] = useState(false);
  const [overrideReason, setOverrideReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  const openSessions = sessions.filter((s) => s.state !== "EXITED");
  const selectedSession =
    openSessions.find((s) => s.id === selectedSessionId) ?? openSessions[0] ?? null;

  function selectSessionForExit(sessionId: string, plate: string, ticketQr: string, requiresSmartPassQr: boolean) {
    setSelectedSessionId(sessionId);
    setExitPlate(plate);
    setQrToken(requiresSmartPassQr ? "" : ticketQr);
    setManualOverride(false);
    setOverrideReason("");
    setFeedback(null);
  }

  async function handleStep1Pay() {
    if (!selectedSession) return;
    setBusy(true);
    const res = await markSessionPaidLive(selectedSession.id, {
      exitPlate,
      qrToken: manualOverride ? undefined : qrToken,
      manualOverrideReason: manualOverride ? overrideReason : undefined,
    });
    setBusy(false);
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleStep2Exit() {
    if (!selectedSession) return;
    setBusy(true);
    const res = await confirmVehicleExitedLive(selectedSession.id, {
      exitPlate,
      qrToken: manualOverride ? undefined : qrToken,
      manualOverrideReason: manualOverride ? overrideReason : undefined,
    });
    setBusy(false);
    setFeedback({ tone: res.ok ? "success" : "error", text: res.message });
    if (res.ok) {
      setQrToken("");
      setOverrideReason("");
      setManualOverride(false);
    }
  }

  return (
    <PartnerShell
      title="Vận hành bãi xe & Cổng vào/ra"
      actions={
        <>
          <button
            type="button"
            onClick={() => setOfflineMode(!offlineMode)}
            className={`inline-flex min-h-[44px] items-center gap-2 rounded-md border px-3.5 text-label-sm ${
              offlineMode
                ? "border-warning bg-warning-bg text-on-warning-bg"
                : "border-border-strong bg-surface text-text-main"
            }`}
          >
            <WifiOff className="h-4 w-4" aria-hidden="true" />
            <span>{offlineMode ? "Tắt chế độ Ngoại tuyến" : "Giả lập mất mạng"}</span>
          </button>
          <Link
            href="/gate/simulator"
            className="inline-flex min-h-[44px] items-center gap-2 rounded-md bg-primary-navy px-4 text-label-sm text-white"
          >
            <Monitor className="h-4 w-4" aria-hidden="true" />
            <span>Mở giả lập cổng</span>
          </Link>
        </>
      }
    >
      <AlertBanner tone="info" title="Xác thực 2 yếu tố bắt buộc tại cổng ra (Biển số + Mã QR)">
        Mọi lượt xe ra khỏi bãi phải <strong>đối chiếu khớp biển số vào/ra</strong>, <strong>quét mã QR</strong> (SmartPass QR động 60s của tài xế Go hoặc QR vé lượt cho khách vãng lai) và <strong>không bị bật Khóa chống trộm</strong>. Thanh toán (Bước 1) luôn tách biệt với xác nhận xe qua cổng (Bước 2).
      </AlertBanner>

      {feedback ? <AlertBanner tone={feedback.tone}>{feedback.text}</AlertBanner> : null}

      {/* Gate Exit 2-Factor Verification Console */}
      <section className="rounded-xl border border-border-default bg-surface p-5">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Trạm kiểm soát cổng ra — Quét Biển số &amp; Mã QR
            </h2>
            <p className="text-xs text-text-secondary">
              Chọn phiên xe đang gửi bên dưới hoặc nhập trực tiếp biển số + mã QR từ điện thoại khách hàng để xác thực với Backend.
            </p>
          </div>
          {selectedSession?.theftLocked ? (
            <span className="inline-flex items-center gap-1.5 rounded-md bg-error-bg px-3 py-1.5 text-xs font-bold text-error">
              <ShieldAlert className="h-4 w-4" aria-hidden="true" />
              XE ĐANG BẬT KHÓA CHỐNG TRỘM — CẤM MỞ CỔNG
            </span>
          ) : null}
        </div>

        {!selectedSession ? (
          <p className="text-sm text-text-secondary">Hiện không có phiên xe nào đang chờ xử lý tại bãi.</p>
        ) : (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
            <div className="flex flex-col gap-3 lg:col-span-4">
              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold">Phiên xe đang xử lý</span>
                <select
                  value={selectedSession.id}
                  onChange={(e) => {
                    const found = openSessions.find((x) => x.id === e.target.value);
                    if (found) {
                      selectSessionForExit(found.id, found.plate, found.ticketQrCode, found.requiresSmartPassQr);
                    }
                  }}
                  className="min-h-[42px] rounded-md border border-border-strong bg-surface px-3 text-sm font-mono"
                >
                  {openSessions.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.plate} — {s.customer} ({s.state === "PAID_PENDING_EXIT" ? "Đã thu phí" : "Đang gửi"})
                    </option>
                  ))}
                </select>
              </label>

              <div className="rounded-lg border border-border-default bg-surface-bg p-3 text-xs">
                <div className="flex justify-between">
                  <span className="text-text-secondary">Loại xác thực QR:</span>
                  <span className="font-semibold text-primary-navy">
                    {selectedSession.requiresSmartPassQr ? "SmartPass QR động (App Go)" : "QR Vé lượt tại bãi"}
                  </span>
                </div>
                {!selectedSession.requiresSmartPassQr ? (
                  <div className="mt-1 flex justify-between">
                    <span className="text-text-secondary">Mã QR vé lượt đã cấp:</span>
                    <span className="font-mono font-bold text-action-blue">{selectedSession.ticketQrCode}</span>
                  </div>
                ) : null}
                <div className="mt-1 flex justify-between">
                  <span className="text-text-secondary">Trạng thái QR cổng ra:</span>
                  <span className={selectedSession.exitQrVerified ? "font-semibold text-success" : "font-semibold text-warning-text"}>
                    {selectedSession.exitQrVerified ? "Đã xác thực QR ✓" : "Chưa quét QR"}
                  </span>
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:col-span-5">
              <label className="flex flex-col gap-1 text-xs">
                <span className="font-semibold">1. Biển số quét tại cổng ra *</span>
                <input
                  type="text"
                  value={exitPlate}
                  onChange={(e) => setExitPlate(e.target.value)}
                  placeholder="Nhập/quét lại biển số (VD: 29B1-888.99)"
                  className="min-h-[42px] rounded-md border border-border-strong px-3 font-mono text-sm uppercase"
                />
              </label>

              <label className="flex flex-col gap-1 text-xs">
                <span className="inline-flex items-center gap-1 font-semibold">
                  <QrCode className="h-3.5 w-3.5 text-action-blue" aria-hidden="true" />
                  <span>2. Mã QR SmartPass / Vé lượt *</span>
                </span>
                <input
                  type="text"
                  disabled={manualOverride || selectedSession.exitQrVerified}
                  value={selectedSession.exitQrVerified ? "ĐÃ XÁC THỰC QR" : qrToken}
                  onChange={(e) => setQrToken(e.target.value)}
                  placeholder={selectedSession.requiresSmartPassQr ? "Dán mã SP-QR-... từ SmartPark Go" : selectedSession.ticketQrCode}
                  className="min-h-[42px] rounded-md border border-border-strong px-3 font-mono text-sm disabled:bg-surface-bg"
                />
              </label>

              <div className="sm:col-span-2">
                <label className="inline-flex items-center gap-2 text-xs text-text-secondary">
                  <input
                    type="checkbox"
                    checked={manualOverride}
                    onChange={(e) => setManualOverride(e.target.checked)}
                    className="h-4 w-4 rounded border-border-strong"
                  />
                  <span>Ngoại lệ khẩn cấp (khách mất điện thoại / mất vé giấy — bắt buộc ghi lý do kiểm toán)</span>
                </label>
                {manualOverride ? (
                  <input
                    type="text"
                    value={overrideReason}
                    onChange={(e) => setOverrideReason(e.target.value)}
                    placeholder="Nhập lý do ngoại lệ tối thiểu 10 ký tự (VD: Đã đối chiếu CCCD và giấy đăng ký xe gốc)"
                    className="mt-2 min-h-[40px] w-full rounded-md border border-warning bg-warning-bg/30 px-3 text-xs"
                  />
                ) : null}
              </div>
            </div>

            <div className="flex flex-col justify-end gap-2 lg:col-span-3">
              {selectedSession.state === "ACTIVE" && selectedSession.fee > 0 ? (
                <button
                  type="button"
                  disabled={busy}
                  onClick={handleStep1Pay}
                  className="min-h-[44px] w-full rounded-md bg-brand-yellow px-4 text-xs font-bold text-on-brand-yellow hover:opacity-90 disabled:opacity-50"
                >
                  {busy ? "Đang xác thực..." : `Bước 1: Xác thực & Thu phí (${formatVnd(selectedSession.fee)})`}
                </button>
              ) : null}
              <button
                type="button"
                disabled={busy}
                onClick={handleStep2Exit}
                className="min-h-[44px] w-full rounded-md bg-action-blue px-4 text-xs font-bold text-white hover:bg-action-blue-hover disabled:opacity-50"
              >
                {busy ? "Đang xử lý..." : "Bước 2: Xác nhận xe qua cổng ra"}
              </button>
            </div>
          </div>
        )}
      </section>

      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Biển số / Phiên</th>
              <th scope="col" className="px-4 py-3">Khách hàng &amp; QR</th>
              <th scope="col" className="px-4 py-3 text-right">Phí gửi xe</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác cổng</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {sessions.map((s) => (
              <tr
                key={s.id}
                className={`hover:bg-surface-bg ${selectedSession?.id === s.id ? "bg-primary-tint/30" : ""}`}
              >
                <td className="px-4 py-3">
                  <div className="flex items-center gap-2">
                    <span className="font-mono font-semibold text-primary-navy">{s.plate}</span>
                    {s.theftLocked ? (
                      <span className="rounded bg-error-bg px-1.5 py-0.5 text-[10px] font-bold text-error">
                        KHÓA CHỐNG TRỘM
                      </span>
                    ) : null}
                  </div>
                  <div className="font-mono text-xs text-text-secondary">
                    #{s.id.slice(0, 8).toUpperCase()} • {s.evidenceSaved ? "Đã có ảnh xe" : "Chưa có ảnh"}
                  </div>
                </td>
                <td className="px-4 py-3">
                  <div className="font-medium text-text-main">{s.customer}</div>
                  <div className="font-mono text-xs text-text-secondary">
                    {s.requiresSmartPassQr ? `App Go (${s.smartId}) • Yêu cầu SmartPass QR` : `Vé lượt: ${s.ticketQrCode}`}
                  </div>
                </td>
                <td className="px-4 py-3 text-right font-mono tabular-nums">{formatVnd(s.fee)}</td>
                <td className="px-4 py-3">
                  <StatusBadge
                    tone={
                      s.state === "EXITED"
                        ? "neutral"
                        : s.state === "PAID_PENDING_EXIT"
                          ? "success"
                          : "info"
                    }
                  >
                    {s.state === "EXITED"
                      ? "Đã ra khỏi bãi"
                      : s.state === "PAID_PENDING_EXIT"
                        ? "Bước 1: Đã thanh toán"
                        : "Đang gửi"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {s.state === "EXITED" ? (
                    <span className="text-xs text-text-secondary">Phiên đã đóng</span>
                  ) : (
                    <div className="inline-flex flex-wrap justify-end gap-2">
                      {!s.evidenceSaved ? (
                        <button
                          type="button"
                          onClick={() => {
                            saveEvidence(s.id);
                            setFeedback({
                              tone: "success",
                              text: `Đã lưu ảnh bằng chứng cho xe ${s.plate}.`,
                            });
                          }}
                          className="inline-flex min-h-[38px] items-center gap-1.5 rounded-md border border-border-strong px-3 text-xs font-semibold text-text-main"
                        >
                          <Camera className="h-3.5 w-3.5" aria-hidden="true" />
                          <span>Chụp ảnh</span>
                        </button>
                      ) : null}
                      <button
                        type="button"
                        onClick={() => selectSessionForExit(s.id, s.plate, s.ticketQrCode, s.requiresSmartPassQr)}
                        className="min-h-[38px] rounded-md bg-primary-navy px-3 text-xs font-semibold text-white hover:bg-primary-navy-hover"
                      >
                        Chọn quét ra cổng
                      </button>
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </PartnerShell>
  );
}
