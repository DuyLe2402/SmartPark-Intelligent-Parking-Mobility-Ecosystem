"use client";

// SRS Traceability: U18-U24 (Booking & Capacity Hold)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoBookingPage() {
  const { publicLots, createReservationLive } = useGo();
  const [selectedLotId, setSelectedLotId] = useState("SmartPark Cầu Giấy");
  const [timeSlot, setTimeSlot] = useState("30");
  const [result, setResult] = useState<{ tone: "success" | "error"; title: string; text: string } | null>(null);

  useEffect(() => {
    if (publicLots.length > 0 && !publicLots.some((l) => l.id === selectedLotId)) {
      setSelectedLotId(publicLots[0]!.id);
    }
  }, [publicLots, selectedLotId]);

  async function handleBook(e: FormEvent) {
    e.preventDefault();
    const matchedLot = publicLots.find((l) => l.id === selectedLotId);
    const res = await createReservationLive(selectedLotId, Number(timeSlot));
    if (!res.ok) {
      setResult({ tone: "error", title: "Không thể giữ suất", text: res.message });
      return;
    }
    const lotLabel = matchedLot ? matchedLot.name : selectedLotId;
    setResult({
      tone: "success",
      title: "Đã giữ suất thành công",
      text: `${res.message} Bãi: ${lotLabel} (dự kiến vào sau ${timeSlot} phút). Suất giữ sẽ tự chuyển thành phiên gửi khi xe qua cổng vào.`,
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
              <>
                <option value="SmartPark Cầu Giấy">SmartPark Cầu Giấy (Còn 24 chỗ)</option>
                <option value="Bãi Công viên Nghĩa Đô">Bãi Công viên Nghĩa Đô (Còn 75 chỗ)</option>
              </>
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
          className="min-h-[52px] rounded-xl bg-action-blue font-title text-card-title text-on-action-blue"
        >
          Xác nhận giữ suất
        </button>
      </form>
    </GoShell>
  );
}
