"use client";

// SRS Traceability: U18-U24 (Booking & Capacity Hold)
import { useState, type FormEvent } from "react";
import { AlertBanner } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";

export default function GoBookingPage() {
  const [lot, setLot] = useState("SmartPark Cầu Giấy");
  const [timeSlot, setTimeSlot] = useState("14:00 hôm nay");
  const [confirmed, setConfirmed] = useState(false);

  function handleBook(e: FormEvent) {
    e.preventDefault();
    setConfirmed(true);
  }

  return (
    <GoShell
      headerTitle="Đặt chỗ giữ suất"
      headerSubtitle="Giữ suất theo sức chứa bãi xe"
      backHref="/discover"
      showBottomNav={false}
    >
      {confirmed ? (
        <AlertBanner tone="success" title="Đã giữ suất thành công">
          Mã đặt chỗ #BK-402 tại {lot} ({timeSlot}). Suất giữ sẽ tự chuyển thành phiên gửi khi xe
          qua cổng vào.
        </AlertBanner>
      ) : null}

      <form
        onSubmit={handleBook}
        className="flex flex-col gap-4 rounded-2xl border border-border-default bg-surface p-5"
      >
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold">Bãi gửi xe</span>
          <select
            value={lot}
            onChange={(e) => setLot(e.target.value)}
            className="min-h-[48px] rounded-lg border border-border-strong bg-surface px-3"
          >
            <option value="SmartPark Cầu Giấy">SmartPark Cầu Giấy (Còn 24 chỗ)</option>
            <option value="Bãi Công viên Nghĩa Đô">Bãi Công viên Nghĩa Đô (Còn 75 chỗ)</option>
          </select>
        </label>
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold">Giờ dự kiến vào cổng</span>
          <select
            value={timeSlot}
            onChange={(e) => setTimeSlot(e.target.value)}
            className="min-h-[48px] rounded-lg border border-border-strong bg-surface px-3"
          >
            <option value="14:00 hôm nay">14:00 hôm nay</option>
            <option value="16:00 hôm nay">16:00 hôm nay</option>
            <option value="08:00 ngày mai">08:00 ngày mai</option>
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
