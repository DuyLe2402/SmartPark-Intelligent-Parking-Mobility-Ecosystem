"use client";

// SRS Traceability: U30-U41 (Profile, Vehicles, Theft Lock, Real Logout)
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { Lock, LogOut, ShieldAlert, Trash2, Unlock } from "lucide-react";
import { AlertBanner, StatusBadge, formatVnd } from "@smartpark/ui";
import { GoShell } from "@/components/GoShell";
import { useGo } from "@/components/GoContext";

export default function GoProfilePage() {
  const router = useRouter();
  const {
    userFullName,
    userSmartId,
    userEmail,
    userPhone,
    creditSummary,
    reservations,
    vehicles,
    addVehicleLive,
    toggleTheftLockLive,
    removeVehicleLive,
    logoutGo,
  } = useGo();
  const [plate, setPlate] = useState("");
  const [vehicleType, setVehicleType] = useState("MOTORBIKE");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  async function handleAddVehicle(e: FormEvent) {
    e.preventDefault();
    if (!plate.trim()) {
      setNotice({ tone: "error", text: "Vui lòng nhập biển số phương tiện." });
      return;
    }
    const res = await addVehicleLive(plate.trim(), vehicleType);
    if (!res.ok) {
      setNotice({ tone: "error", text: res.message });
      return;
    }
    setPlate("");
    setNotice({ tone: "success", text: res.message });
  }

  async function handleToggleLock(id: string, nextLock: boolean) {
    const res = await toggleTheftLockLive(id, nextLock);
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleRemove(id: string) {
    const res = await removeVehicleLive(id);
    setNotice({ tone: res.ok ? "success" : "error", text: res.message });
  }

  async function handleLogout() {
    await logoutGo();
    router.push("/login");
  }

  const activeReservationsCount = reservations.filter(
    (r) => r.status === "CONFIRMED" || r.status === "PENDING"
  ).length;

  return (
    <GoShell headerTitle="Cá nhân & Phương tiện" headerSubtitle={`${userFullName} • ${userSmartId}`}>
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="flex flex-col gap-3 rounded-xl border border-border-default bg-surface p-4">
        <h2 className="font-title text-card-title">Phương tiện đã đăng ký ({vehicles.length})</h2>
        <div className="flex flex-col gap-2.5">
          {vehicles.map((v) => (
            <div key={v.id} className="flex flex-col gap-2 rounded-lg bg-surface-bg p-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="font-mono font-semibold text-primary-navy">{v.plate}</div>
                  <div className="text-xs text-text-secondary">
                    {v.vehicleType === "CAR" ? "Ô tô" : v.vehicleType === "EBIKE" ? "Xe điện" : "Xe máy"}
                  </div>
                </div>
                <div className="flex flex-wrap justify-end gap-1.5">
                  <StatusBadge tone={v.verified ? "success" : "warning"}>
                    {v.verified ? "Đã xác minh" : "Chờ duyệt KYC"}
                  </StatusBadge>
                  {v.theftLocked ? (
                    <StatusBadge tone="error">Khóa chống trộm</StatusBadge>
                  ) : null}
                </div>
              </div>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => void handleToggleLock(v.id, !v.theftLocked)}
                  className="inline-flex min-h-[38px] items-center gap-1.5 rounded-md border border-border-strong bg-surface px-3 text-xs font-semibold text-text-main"
                >
                  {v.theftLocked ? (
                    <>
                      <Unlock className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>Tắt khóa chống trộm</span>
                    </>
                  ) : (
                    <>
                      <Lock className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>Bật khóa chống trộm</span>
                    </>
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => void handleRemove(v.id)}
                  className="inline-flex min-h-[38px] items-center gap-1.5 rounded-md border border-error/40 bg-surface px-3 text-xs font-semibold text-error"
                >
                  <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Gỡ xe</span>
                </button>
              </div>
            </div>
          ))}
        </div>

        <form onSubmit={handleAddVehicle} className="mt-2 flex flex-col gap-2.5 border-t border-border-default pt-3">
          <div className="flex items-center gap-1.5 text-xs font-semibold text-primary-navy">
            <ShieldAlert className="h-4 w-4" aria-hidden="true" />
            <span>Thêm phương tiện mới (gửi duyệt KYC sang Control)</span>
          </div>
          <label className="flex flex-col gap-1 text-xs">
            <span className="sr-only">Biển số xe mới</span>
            <input
              type="text"
              value={plate}
              onChange={(e) => setPlate(e.target.value)}
              placeholder="Nhập biển số mới (VD: 29P1-668.88)..."
              className="min-h-[44px] rounded-lg border border-border-strong bg-surface px-3 text-sm"
            />
          </label>
          <div className="flex gap-2">
            <label className="flex-1 text-xs">
              <span className="sr-only">Loại phương tiện</span>
              <select
                value={vehicleType}
                onChange={(e) => setVehicleType(e.target.value)}
                aria-label="Chọn loại phương tiện mới"
                className="min-h-[44px] w-full rounded-lg border border-border-strong bg-surface px-3 text-sm"
              >
                <option value="MOTORBIKE">Xe máy</option>
                <option value="CAR">Ô tô</option>
                <option value="EBIKE">Xe điện</option>
              </select>
            </label>
            <button
              type="submit"
              className="min-h-[44px] rounded-lg bg-action-blue px-4 text-xs font-semibold text-white"
            >
              Đăng ký xe
            </button>
          </div>
        </form>
      </section>

      <section className="flex flex-col gap-2.5 rounded-xl border border-border-default bg-surface p-4 text-body-sm">
        <h2 className="font-title text-card-title">Thông tin tài khoản thật</h2>
        <div className="flex items-center justify-between">
          <span className="text-text-secondary">Email</span>
          <span className="font-mono text-xs">{userEmail || "—"}</span>
        </div>
        <div className="flex items-center justify-between">
          <span className="text-text-secondary">Số điện thoại</span>
          <span className="font-mono text-xs">{userPhone || "—"}</span>
        </div>
        <div className="flex items-center justify-between">
          <span className="text-text-secondary">Đặt chỗ đang giữ suất</span>
          <StatusBadge tone={activeReservationsCount > 0 ? "info" : "neutral"}>
            {activeReservationsCount} đặt chỗ
          </StatusBadge>
        </div>
        <div className="flex items-center justify-between">
          <span className="text-text-secondary">Hạn mức ví trả sau</span>
          <span className="font-mono text-xs font-semibold">{formatVnd(creditSummary.creditLimit)}</span>
        </div>
      </section>

      <button
        type="button"
        onClick={() => void handleLogout()}
        className="flex min-h-[48px] items-center justify-center gap-2 rounded-xl border border-error text-label-md font-semibold text-error hover:bg-error-bg"
      >
        <LogOut className="h-4 w-4" aria-hidden="true" />
        <span>Đăng xuất tài khoản</span>
      </button>
    </GoShell>
  );
}
