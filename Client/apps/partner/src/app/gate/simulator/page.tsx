"use client";

// SRS Traceability: G01 (Gate Simulator — 2-step Entry/Exit, ALPR, QR, Optional Barrier, Offline Queue)
import Link from "next/link";
import { useState } from "react";
import {
  ArrowLeft,
  Camera,
  CheckCircle2,
  Monitor,
  QrCode,
  Radio,
  ShieldAlert,
  Wifi,
  WifiOff,
} from "lucide-react";
import { AlertBanner, CapacityBar, StatusBadge, computeAvailableCapacity, formatVnd } from "@smartpark/ui";
import { usePartner } from "@/components/PartnerContext";

interface GateLogItem {
  id: string;
  time: string;
  lane: string;
  status: "SUCCESS" | "PENDING" | "WARNING" | "ERROR";
  message: string;
}

export default function GateSimulatorPage() {
  const {
    lots,
    selectedLotId,
    setSelectedLotId,
    currentLot,
    sessions,
    offlineMode,
    setOfflineMode,
    offlineQueueCount,
    recordVehicleEntry,
    markSessionPaid,
    confirmVehicleExited,
    saveEvidence,
  } = usePartner();

  const [direction, setDirection] = useState<"ENTRY" | "EXIT">("ENTRY");
  const [gateCode, setGateCode] = useState("Cổng vào 01 — Làn xe máy");
  const [plate, setPlate] = useState("29-B1 678.90");
  const [vehicleType, setVehicleType] = useState("Xe máy");
  const [qrToken, setQrToken] = useState("SP-QR-904218");
  const [alprConfidence, setAlprConfidence] = useState<number | null>(97.4);
  const [autoBarrierEnabled, setAutoBarrierEnabled] = useState(true);
  const [barrierState, setBarrierState] = useState<"CLOSED" | "OPEN_ACK_PENDING_PASSAGE">("CLOSED");
  const [preparedPassage, setPreparedPassage] = useState<{
    passageId: string;
    plate: string;
    vehicleType: string;
  } | null>(null);
  const [selectedExitSessionId, setSelectedExitSessionId] = useState<string>("SES-901");
  const [logs, setLogs] = useState<GateLogItem[]>([
    {
      id: "LOG-0",
      time: "Khởi tạo",
      lane: "Hệ thống cổng",
      status: "SUCCESS",
      message:
        "Sẵn sàng mô phỏng làn cổng. Thanh toán luôn tách biệt với xác nhận xe đi qua thực tế.",
    },
  ]);

  const activeSessions = sessions.filter((s) => s.state !== "EXITED");
  const selectedExitSession =
    activeSessions.find((s) => s.id === selectedExitSessionId) ?? activeSessions[0] ?? null;

  const extraHeld = preparedPassage ? 1 : 0;
  const effectiveSnapshot = {
    capacity: currentLot.capacity,
    present: currentLot.present,
    held: currentLot.held + extraHeld,
  };
  const available = computeAvailableCapacity(effectiveSnapshot);

  function appendLog(status: GateLogItem["status"], message: string) {
    const now = new Date().toLocaleTimeString("vi-VN", { hour12: false });
    setLogs((prev) => [
      { id: `LOG-${Date.now()}-${prev.length}`, time: now, lane: gateCode, status, message },
      ...prev.slice(0, 11),
    ]);
  }

  function handleScanSampleQr() {
    const nextQr = `SP-QR-${Math.floor(100000 + Math.random() * 900000)}`;
    setQrToken(nextQr);
    appendLog("PENDING", `Đã quét mã SmartPass ${nextQr} (hiệu lực 60 giây, dùng 1 lần). Chưa tạo phiên cho tới khi xác nhận xe qua cổng.`);
  }

  function handleSimulateAlpr(blurry: boolean) {
    if (blurry) {
      setAlprConfidence(61.2);
      appendLog(
        "WARNING",
        `Ảnh biển số mờ (độ tin cậy 61,2% < ngưỡng). Hệ thống chuyển ngoại lệ yêu cầu bảo vệ chụp lại hoặc xác nhận nhập tay.`
      );
      return;
    }
    setAlprConfidence(97.4);
    appendLog("SUCCESS", `Nhận diện ALPR biển số ${plate.trim().toUpperCase()} đạt độ tin cậy 97,4%. Đã lưu ảnh bằng chứng.`);
  }

  function handlePrepareEntry() {
    const norm = plate.trim().toUpperCase();
    if (!norm) {
      appendLog("ERROR", "Vui lòng nhập biển số xe hợp lệ trước khi giữ suất.");
      return;
    }
    if (available <= 0) {
      appendLog("ERROR", "Bãi xe đã hết sức chứa khả dụng (còn trống = 0). Từ chối cấp suất vào cổng.");
      return;
    }
    const passageId = `PSG-${Math.floor(1000 + Math.random() * 9000)}`;
    setPreparedPassage({ passageId, plate: norm, vehicleType });
    if (autoBarrierEnabled) setBarrierState("OPEN_ACK_PENDING_PASSAGE");
    appendLog(
      "PENDING",
      `Bước 1 (Giữ suất): Đã cấp mã lượt ${passageId} cho xe ${norm} (${vehicleType}), giữ tạm 1 chỗ trong 90 giây. Chưa tạo phiên đang gửi.`
    );
  }

  function handleConfirmEntry() {
    const targetPlate = preparedPassage ? preparedPassage.plate : plate;
    const targetType = preparedPassage ? preparedPassage.vehicleType : vehicleType;
    const res = recordVehicleEntry(targetPlate, targetType);
    if (res.ok) {
      setPreparedPassage(null);
      setBarrierState("CLOSED");
      appendLog("SUCCESS", `Bước 2 (Xác nhận xe vào): ${res.message}`);
    } else {
      appendLog("ERROR", res.message);
    }
  }

  function handleQuickSimEntry() {
    const res = recordVehicleEntry(plate, vehicleType);
    appendLog(res.ok ? "SUCCESS" : "ERROR", res.message);
  }

  function handleExitStep1Pay() {
    if (!selectedExitSession) {
      appendLog("WARNING", "Không còn phiên đang gửi nào tại bãi để xử lý ra cổng.");
      return;
    }
    saveEvidence(selectedExitSession.id);
    const res = markSessionPaid(selectedExitSession.id);
    if (res.ok && autoBarrierEnabled) {
      setBarrierState("OPEN_ACK_PENDING_PASSAGE");
    }
    appendLog(res.ok ? "PENDING" : "ERROR", res.message);
  }

  function handleExitStep2Confirm() {
    if (!selectedExitSession) {
      appendLog("WARNING", "Không có phiên gửi xe nào được chọn để xác nhận ra khỏi bãi.");
      return;
    }
    const res = confirmVehicleExited(selectedExitSession.id);
    if (res.ok) {
      setBarrierState("CLOSED");
    }
    appendLog(res.ok ? "SUCCESS" : "ERROR", res.message);
  }

  function handleManualBarrierCommand() {
    if (!autoBarrierEnabled) {
      appendLog("WARNING", "Chức năng barrier tự động đang tắt (vận hành không cần phần cứng barrier).");
      return;
    }
    setBarrierState("OPEN_ACK_PENDING_PASSAGE");
    appendLog(
      "WARNING",
      "Đã gửi lệnh mở barrier (ACK). Lưu ý: Lệnh barrier không thay thế bước xác nhận xe đã đi qua cổng thực tế."
    );
  }

  return (
    <div className="flex min-h-screen flex-col bg-surface-bg text-text-main">
      <header className="flex flex-wrap items-center justify-between gap-4 bg-primary-navy px-6 py-4 text-on-primary-navy">
        <div className="flex items-center gap-3">
          <Link
            href="/operations"
            aria-label="Quay lại Vận hành"
            className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-lg bg-primary-navy-hover"
          >
            <ArrowLeft className="h-5 w-5" aria-hidden="true" />
          </Link>
          <div>
            <h1 className="font-title text-xl font-bold">Trình giả lập Cổng</h1>
            <p className="text-sm text-white/80">
              {currentLot.name} • Chế độ {currentLot.mode} • Mô phỏng ALPR, QR, thanh toán và chế độ ngoại tuyến
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <label className="flex items-center gap-2 text-xs">
            <span className="sr-only">Chọn bãi xe mô phỏng</span>
            <select
              value={selectedLotId}
              onChange={(e) => {
                setSelectedLotId(e.target.value);
                setPreparedPassage(null);
              }}
              aria-label="Chọn bãi xe mô phỏng"
              className="min-h-[44px] rounded-lg border border-white/25 bg-primary-navy-hover px-3 text-xs font-semibold text-white"
            >
              {lots.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </select>
          </label>
          <Link
            href="/gate/display"
            className="inline-flex min-h-[44px] items-center gap-2 rounded-lg bg-brand-yellow px-4 font-label text-label-md text-on-brand-yellow"
          >
            <Monitor className="h-4 w-4" aria-hidden="true" />
            <span>Mở Màn hình Cổng</span>
          </Link>
        </div>
      </header>

      <main className="mx-auto grid w-full max-w-6xl grid-cols-1 gap-6 p-6 lg:grid-cols-2">
        <section className="flex flex-col gap-5 rounded-2xl border border-border-default bg-surface p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-title text-section-title text-primary-navy">
              Cấu hình mô phỏng làn cổng
            </h2>
            <div className="inline-flex rounded-lg border border-border-default bg-surface-bg p-1">
              <button
                type="button"
                onClick={() => {
                  setDirection("ENTRY");
                  setGateCode("Cổng vào 01 — Làn xe máy");
                }}
                className={`min-h-[38px] rounded-md px-3 text-xs font-semibold ${
                  direction === "ENTRY" ? "bg-primary-navy text-white" : "text-text-secondary"
                }`}
              >
                Làn vào
              </button>
              <button
                type="button"
                onClick={() => {
                  setDirection("EXIT");
                  setGateCode("Cổng ra 01 — Làn hỗn hợp");
                }}
                className={`min-h-[38px] rounded-md px-3 text-xs font-semibold ${
                  direction === "EXIT" ? "bg-primary-navy text-white" : "text-text-secondary"
                }`}
              >
                Làn ra
              </button>
            </div>
          </div>

          <label className="flex flex-col gap-1 text-sm">
            <span className="font-semibold">Làn cổng đang trực</span>
            <select
              value={gateCode}
              onChange={(e) => setGateCode(e.target.value)}
              className="min-h-[44px] rounded-lg border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="Cổng vào 01 — Làn xe máy">Cổng vào 01 — Làn xe máy</option>
              <option value="Cổng vào 02 — Làn ô tô">Cổng vào 02 — Làn ô tô</option>
              <option value="Cổng ra 01 — Làn hỗn hợp">Cổng ra 01 — Làn hỗn hợp</option>
            </select>
          </label>

          {direction === "ENTRY" ? (
            <>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="flex flex-col gap-1 text-sm">
                  <span className="font-semibold">Biển số nhận diện</span>
                  <input
                    type="text"
                    value={plate}
                    onChange={(e) => setPlate(e.target.value)}
                    className="min-h-[44px] rounded-lg border border-border-strong px-3 font-mono"
                  />
                </label>
                <label className="flex flex-col gap-1 text-sm">
                  <span className="font-semibold">Loại phương tiện</span>
                  <select
                    value={vehicleType}
                    onChange={(e) => setVehicleType(e.target.value)}
                    className="min-h-[44px] rounded-lg border border-border-strong bg-surface px-3"
                  >
                    <option value="Xe máy">Xe máy</option>
                    <option value="Ô tô con">Ô tô con</option>
                    <option value="Xe đạp điện">Xe đạp điện</option>
                  </select>
                </label>
              </div>

              <div className="flex flex-col gap-2 rounded-xl border border-border-default bg-surface-bg p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-primary-navy">
                    Quét SmartPass QR &amp; Camera ALPR
                  </span>
                  {alprConfidence !== null ? (
                    <StatusBadge tone={alprConfidence >= 85 ? "success" : "warning"}>
                      Độ tin cậy ALPR: {alprConfidence.toFixed(1).replace(".", ",")}%
                    </StatusBadge>
                  ) : null}
                </div>
                <div className="flex flex-wrap gap-2">
                  <label className="flex-1 min-w-[160px]">
                    <span className="sr-only">Mã SmartPass QR</span>
                    <input
                      type="text"
                      value={qrToken}
                      onChange={(e) => setQrToken(e.target.value)}
                      className="min-h-[40px] w-full rounded-lg border border-border-strong bg-surface px-3 font-mono text-xs"
                    />
                  </label>
                  <button
                    type="button"
                    onClick={handleScanSampleQr}
                    className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-3 text-xs font-semibold text-primary-navy"
                  >
                    <QrCode className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Quét QR</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => handleSimulateAlpr(false)}
                    className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-3 text-xs font-semibold text-text-main"
                  >
                    <Camera className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Chụp ALPR nét</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => handleSimulateAlpr(true)}
                    className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg border border-warning px-3 text-xs font-semibold text-warning-text"
                  >
                    <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Giả lập ảnh mờ</span>
                  </button>
                </div>
              </div>

              {preparedPassage ? (
                <AlertBanner tone="info" title={`Đang giữ suất tạm (${preparedPassage.passageId})`}>
                  Đã khóa tạm 1 chỗ cho xe {preparedPassage.plate}. Vui lòng bấm{" "}
                  <strong>Bước 2: Xác nhận xe đã vào bãi</strong> khi xe thực sự đi qua làn.
                </AlertBanner>
              ) : null}

              <div className="flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={handlePrepareEntry}
                  className="min-h-[48px] flex-1 rounded-xl border border-action-blue bg-action-tint px-4 text-sm font-semibold text-on-action-tint"
                >
                  Bước 1: Giữ suất vào cổng
                </button>
                <button
                  type="button"
                  onClick={handleConfirmEntry}
                  className="min-h-[48px] flex-1 rounded-xl bg-action-blue px-4 text-sm font-semibold text-white hover:bg-action-blue-hover"
                >
                  Bước 2: Xác nhận xe vào bãi
                </button>
              </div>
              <div className="flex flex-wrap gap-3 border-t border-border-default pt-3">
                <button
                  type="button"
                  onClick={handleQuickSimEntry}
                  className="min-h-[44px] rounded-xl bg-primary-navy px-4 text-xs font-semibold text-white"
                >
                  Mô phỏng Xe vào
                </button>
                <button
                  type="button"
                  onClick={() => {
                    const next = !offlineMode;
                    setOfflineMode(next);
                    appendLog(
                      next ? "WARNING" : "SUCCESS",
                      next
                        ? "Đã bật chế độ khẩn cấp Ngoại tuyến: không trừ ví online, lưu hàng đợi đồng bộ khi có mạng."
                        : "Đã kết nối lại mạng và sẵn sàng đồng bộ hàng đợi sự kiện ngoại tuyến."
                    );
                  }}
                  className="inline-flex min-h-[44px] items-center gap-2 rounded-xl border border-border-strong px-4 text-xs font-semibold"
                >
                  {offlineMode ? (
                    <Wifi className="h-4 w-4 text-success" aria-hidden="true" />
                  ) : (
                    <WifiOff className="h-4 w-4 text-warning" aria-hidden="true" />
                  )}
                  <span>{offlineMode ? "Kết nối lại mạng" : "Giả lập mất mạng"}</span>
                </button>
              </div>
            </>
          ) : (
            <>
              <label className="flex flex-col gap-1 text-sm">
                <span className="font-semibold">Chọn phiên đang gửi tại bãi để xử lý ra cổng</span>
                <select
                  value={selectedExitSession?.id ?? ""}
                  onChange={(e) => setSelectedExitSessionId(e.target.value)}
                  className="min-h-[44px] rounded-lg border border-border-strong bg-surface px-3 font-mono text-sm"
                >
                  {activeSessions.length === 0 ? (
                    <option value="">Không có xe nào đang trong bãi</option>
                  ) : (
                    activeSessions.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.plate} • #{s.id} • {formatVnd(s.fee)} ({s.state === "PAID_PENDING_EXIT" ? "Đã thu phí" : "Đang gửi"})
                      </option>
                    ))
                  )}
                </select>
              </label>

              {selectedExitSession ? (
                <div className="rounded-xl border border-border-default bg-surface-bg p-4 text-sm">
                  <div className="flex items-center justify-between">
                    <span className="font-mono font-bold text-primary-navy">
                      {selectedExitSession.plate}
                    </span>
                    <StatusBadge
                      tone={selectedExitSession.state === "PAID_PENDING_EXIT" ? "success" : "info"}
                    >
                      {selectedExitSession.state === "PAID_PENDING_EXIT"
                        ? "Bước 1: Đã thanh toán"
                        : "Chưa thanh toán"}
                    </StatusBadge>
                  </div>
                  <div className="mt-2 flex justify-between text-xs text-text-secondary">
                    <span>Giờ vào: {selectedExitSession.entryTime}</span>
                    <span className="font-mono font-semibold text-action-blue">
                      Phí dự kiến: {formatVnd(selectedExitSession.fee)}
                    </span>
                  </div>
                </div>
              ) : null}

              <div className="flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={handleExitStep1Pay}
                  className="min-h-[48px] flex-1 rounded-xl bg-brand-yellow px-4 text-sm font-semibold text-on-brand-yellow"
                >
                  Bước 1: Tính phí &amp; Thu tiền
                </button>
                <button
                  type="button"
                  onClick={handleExitStep2Confirm}
                  className="min-h-[48px] flex-1 rounded-xl bg-action-blue px-4 text-sm font-semibold text-white hover:bg-action-blue-hover"
                >
                  Bước 2: Xác nhận xe đã ra bãi
                </button>
              </div>
              <button
                type="button"
                onClick={() => {
                  const next = !offlineMode;
                  setOfflineMode(next);
                  appendLog(
                    next ? "WARNING" : "SUCCESS",
                    next
                      ? "Đã bật chế độ khẩn cấp Ngoại tuyến: lưu biên nhận nháp chờ đồng bộ."
                      : "Đã kết nối lại mạng."
                  );
                }}
                className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl border border-border-strong px-4 text-xs font-semibold"
              >
                {offlineMode ? "Kết nối lại mạng" : "Giả lập mất mạng"}
              </button>
            </>
          )}
        </section>

        <section className="flex flex-col gap-5 rounded-2xl border border-border-default bg-surface p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-title text-section-title text-primary-navy">
              Sức chứa &amp; Kết quả cổng
            </h2>
            <div className="flex items-center gap-2">
              {offlineQueueCount > 0 ? (
                <StatusBadge tone="warning">Hàng đợi offline: {offlineQueueCount}</StatusBadge>
              ) : null}
              <span
                className={`rounded-full px-3 py-1 text-xs font-semibold ${
                  offlineMode
                    ? "bg-warning-bg text-on-warning-bg"
                    : "bg-success-bg text-on-success-bg"
                }`}
              >
                {offlineMode ? "Ngoại tuyến" : "Trực tuyến"}
              </span>
            </div>
          </div>

          <div className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface-bg p-4">
            <CapacityBar snapshot={effectiveSnapshot} />
            <div className="grid grid-cols-2 gap-2 font-mono text-xs sm:grid-cols-4">
              <div>
                Sức chứa: <strong>{effectiveSnapshot.capacity}</strong>
              </div>
              <div>
                Hiện diện: <strong>{effectiveSnapshot.present}</strong>
              </div>
              <div>
                Giữ chỗ: <strong>{effectiveSnapshot.held}</strong>
              </div>
              <div>
                Còn trống: <strong className="text-action-blue">{available}</strong>
              </div>
            </div>
          </div>

          <div className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface-bg p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Radio className="h-4 w-4 text-primary-navy" aria-hidden="true" />
                <span className="text-sm font-semibold text-primary-navy">
                  Barrier tùy chọn (không bắt buộc phần cứng)
                </span>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={autoBarrierEnabled}
                onClick={() => setAutoBarrierEnabled(!autoBarrierEnabled)}
                className={`min-h-[36px] rounded-full px-3 text-xs font-semibold ${
                  autoBarrierEnabled
                    ? "bg-success-bg text-on-success-bg"
                    : "bg-surface-subtle text-on-surface-subtle"
                }`}
              >
                {autoBarrierEnabled ? "Đã gắn Barrier" : "Chạy không cần Barrier"}
              </button>
            </div>
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-text-secondary">
              <span>
                Trạng thái:{" "}
                <strong className="text-text-main">
                  {!autoBarrierEnabled
                    ? "Vận hành thủ công (không dùng barrier)"
                    : barrierState === "OPEN_ACK_PENDING_PASSAGE"
                      ? "Đã gửi lệnh mở — Chờ xác nhận xe đi qua"
                      : "Đang đóng"}
                </strong>
              </span>
              <button
                type="button"
                onClick={handleManualBarrierCommand}
                className="min-h-[36px] rounded-lg border border-border-strong bg-surface px-3 text-xs font-semibold text-primary-navy"
              >
                Gửi lệnh mở thử
              </button>
            </div>
          </div>

          <div className="flex flex-col gap-2">
            <h3 className="text-xs font-bold uppercase tracking-wide text-text-secondary">
              Nhật ký sự kiện cổng thời gian thực
            </h3>
            <ul
              role="status"
              aria-live="polite"
              className="flex max-h-72 flex-col gap-2 overflow-y-auto pr-1"
            >
              {logs.map((item) => (
                <li
                  key={item.id}
                  className="flex items-start gap-2.5 rounded-xl border border-border-default bg-surface-bg p-3 text-xs"
                >
                  <CheckCircle2
                    className={`mt-0.5 h-4 w-4 shrink-0 ${
                      item.status === "ERROR"
                        ? "text-error"
                        : item.status === "WARNING"
                          ? "text-warning"
                          : item.status === "PENDING"
                            ? "text-action-blue"
                            : "text-success"
                    }`}
                    aria-hidden="true"
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center justify-between gap-1 text-[11px] text-text-secondary">
                      <span className="font-semibold text-primary-navy">{item.lane}</span>
                      <span className="font-mono">{item.time}</span>
                    </div>
                    <p className="mt-0.5 text-text-main">{item.message}</p>
                  </div>
                </li>
              ))}
            </ul>
          </div>
        </section>
      </main>
    </div>
  );
}
