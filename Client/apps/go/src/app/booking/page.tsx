"use client";

// SRS Traceability: U18-U24 (Booking, Capacity Hold & Cancellation)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge, formatShortVnTime } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

const RES_STATUS_VI: Record<string, { label: string; tone: "success" | "warning" | "error" | "neutral" }> = {
  CONFIRMED: { label: "Đang giữ suất", tone: "success" },
  PENDING: { label: "Chờ xác nhận", tone: "warning" },
  CHECKED_IN: { label: "Đã vào bãi", tone: "neutral" },
  CANCELLED: { label: "Đã hủy", tone: "error" },
  EXPIRED: { label: "Hết hạn", tone: "neutral" },
  NO_SHOW: { label: "Không đến", tone: "error" },
};

export default function GoBookingPage() {
  const { publicLots, vehicles, reservations, createReservationLive, cancelReservationLive } = useGo();
  const [selectedLotId, setSelectedLotId] = useState("");
  const [selectedVehicleId, setSelectedVehicleId] = useState("");
  const [timeSlot, setTimeSlot] = useState("30");
  const [submitting, setSubmitting] = useState(false);
  const [cancellingId, setCancellingId] = useState<string | null>(null);
  const [result, setResult] = useState<{ tone: "success" | "error"; title: string; text: string } | null>(null);

  useEffect(() => {
    if (publicLots.length > 0 && !publicLots.some((l) => l.id === selectedLotId)) {
      setSelectedLotId(publicLots[0]!.id);
    }
  }, [publicLots, selectedLotId]);

  useEffect(() => {
    if (vehicles.length > 0 && !vehicles.some((v) => v.id === selectedVehicleId)) {
      setSelectedVehicleId(vehicles[0]!.id);
    }
  }, [vehicles, selectedVehicleId]);

  async function handleBook(e: FormEvent) {
    e.preventDefault();
    if (!selectedLotId) return;
    setSubmitting(true);
    const matchedLot = publicLots.find((l) => l.id === selectedLotId);
    const res = await createReservationLive(selectedLotId, Number(timeSlot), selectedVehicleId || undefined);
    setSubmitting(false);
    if (!res.ok) {
      setResult({ tone: "error", title: "Không thể giữ suất", text: res.message });
      return;
    }
    const lotLabel = matchedLot ? matchedLot.name : selectedLotId;
    setResult({
      tone: "success",
      title: "Đã giữ suất thành công",
      text: `${res.message} Bãi: ${lotLabel} (dự kiến vào sau ${timeSlot} phút).`,
    });
  }

  async function handleCancel(reservationId: string) {
    setCancellingId(reservationId);
    const res = await cancelReservationLive(reservationId);
    setCancellingId(null);
    setResult({
      tone: res.ok ? "success" : "error",
      title: res.ok ? "Đã hủy đặt chỗ" : "Không thể hủy đặt chỗ",
      text: res.message,
    });
  }

  return (
    <GoShell
      headerTitle="Đặt chỗ giữ suất"
      headerSubtitle="Giữ suất theo sức chứa bãi xe"
      backHref="/discover"
      showBottomNav={false}
    >
      {result ? (
        <AlertBanner tone={result.tone} title={result.title}>
          {result.text}
        </AlertBanner>
      ) : null}

      <form
        onSubmit={handleBook}
        className="flex flex-col gap-4 rounded-2xl border border-border-default bg-surface p-5"
      >
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold">Bãi gửi xe</span>
          <select
            value={selectedLotId}
            onChange={(e) => setSelectedLotId(e.target.value)}
            className="min-h-[48px] rounded-lg border border-border-strong bg-surface px-3"
          >
            {publicLots.length > 0 ? (
              publicLots.map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name} (Còn {l.available}/{l.capacity} chỗ)
                </option>
              ))
            ) : (
              <option value="">Đang tải danh sách bãi xe từ PostgreSQL...</option>
            )}
          </select>
        </label>

        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold">Phương tiện giữ suất</span>
          <select
            value={selectedVehicleId}
            onChange={(e) => setSelectedVehicleId(e.target.value)}
            className="min-h-[48px] rounded-lg border border-border-strong bg-surface px-3"
          >
            {vehicles.length > 0 ? (
              vehicles.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.plate} ({v.vehicleType === "CAR" ? "Ô tô" : v.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy"})
                </option>
              ))
            ) : (
              <option value="">Chưa có phương tiện đăng ký</option>
            )}
          </select>
        </label>

        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold">Giờ dự kiến vào cổng</span>
          <select
            value={timeSlot}
            onChange={(e) => setTimeSlot(e.target.value)}
            className="min-h-[48px] rounded-lg border border-border-strong bg-surface px-3"
          >
            <option value="30">Sau 30 phút (hôm nay)</option>
            <option value="60">Sau 1 giờ (hôm nay)</option>
            <option value="120">Sau 2 giờ (hôm nay)</option>
          </select>
        </label>

        <button
          type="submit"
          disabled={submitting || !selectedLotId || vehicles.length === 0}
          className="min-h-[52px] rounded-xl bg-action-blue font-title text-card-title text-on-action-blue disabled:opacity-50"
        >
          {submitting ? "Đang giữ suất..." : "Xác nhận giữ suất"}
        </button>
      </form>

      <section className="flex flex-col gap-3 rounded-2xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Lịch sử đặt chỗ của bạn ({reservations.length})</h2>
        {reservations.length === 0 ? (
          <p className="text-body-sm text-text-secondary">Bạn chưa có đặt chỗ nào.</p>
        ) : (
          <div className="flex flex-col gap-2.5">
            {reservations.map((r) => {
              const meta = RES_STATUS_VI[r.status] ?? { label: r.status, tone: "neutral" as const };
              const canCancel = r.status === "CONFIRMED" || r.status === "PENDING";
              return (
                <div key={r.id} className="flex flex-col gap-2 rounded-xl bg-surface-bg p-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-semibold text-text-main">{r.lotName}</div>
                      <div className="font-mono text-xs text-text-secondary">
                        {r.plate} • Dự kiến: {formatShortVnTime(r.arrivalAt)}
                      </div>
                      <div className="text-xs text-text-secondary">
                        Giữ suất đến: {formatShortVnTime(r.holdUntil)}
                      </div>
                    </div>
                    <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
                  </div>
                  {canCancel ? (
                    <button
                      type="button"
                      disabled={cancellingId === r.id}
                      onClick={() => void handleCancel(r.id)}
                      className="min-h-[40px] rounded-lg border border-error/50 bg-surface px-3 text-xs font-semibold text-error hover:bg-error-bg disabled:opacity-50"
                    >
                      {cancellingId === r.id ? "Đang hủy..." : "Hủy đặt chỗ & trả suất"}
                    </button>
                  ) : null}
                </div>
              );
            })}
          </div>
        )}
      </section>
    </GoShell>
  );
}
