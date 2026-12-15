"use client";

// SRS Traceability: A03 (Employee Directory & Role), A33-A35 (Staff & Shifts)
import { useEffect, useState, type FormEvent } from "react";
import { AlertBanner, StatusBadge } from "@smartpark/ui";
import { PartnerShell } from "@/components/PartnerShell";
import { usePartner } from "@/components/PartnerContext";

interface StaffItem {
  id: string;
  name: string;
  email: string;
  phone: string;
  role: "OWNER" | "MANAGER" | "GUARD";
  active: boolean;
}

const ROLE_LABELS: Record<StaffItem["role"], string> = {
  OWNER: "Chủ bãi xe",
  MANAGER: "Quản lý bãi",
  GUARD: "Bảo vệ trực cổng",
};

const INITIAL_STAFF: StaffItem[] = [
  { id: "STF-1", name: "Lê Văn Hùng", email: "owner.alpha@smartpark.local", phone: "0900000002", role: "OWNER", active: true },
  { id: "STF-2", name: "Nguyễn Thị Lan", email: "manager.alpha@smartpark.local", phone: "0900000021", role: "MANAGER", active: true },
  { id: "STF-3", name: "Phạm Tuấn Kiệt", email: "guard.alpha@smartpark.local", phone: "0900000022", role: "GUARD", active: true },
];

export default function PartnerStaffPage() {
  const { role, backendConnected, liveStaff, createStaffLive, updateStaffStatusLive } = usePartner();
  const [staff, setStaff] = useState<StaffItem[]>(INITIAL_STAFF);
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [staffRole, setStaffRole] = useState<"MANAGER" | "GUARD">("GUARD");
  const [notice, setNotice] = useState<{ tone: "success" | "error"; text: string } | null>(null);

  useEffect(() => {
    if (!backendConnected || liveStaff.length === 0) return;
    setStaff(
      liveStaff.map((s) => ({
        id: s.roleGrantId,
        name: s.fullName,
        email: s.email,
        phone: s.phone,
        role: s.role,
        active: s.status === "ACTIVE",
      }))
    );
  }, [backendConnected, liveStaff]);

  const isOwner = role === "OWNER";

  async function handleAddStaff(e: FormEvent) {
    e.preventDefault();
    if (!isOwner) {
      setNotice({ tone: "error", text: "Chỉ Chủ bãi xe mới có quyền thêm nhân sự mới." });
      return;
    }
    if (!fullName.trim() || !email.includes("@") || !phone.trim()) {
      setNotice({ tone: "error", text: "Vui lòng nhập đầy đủ họ tên, email và số điện thoại." });
      return;
    }
    if (backendConnected) {
      const res = await createStaffLive({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        role: staffRole,
      });
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setFullName("");
      setEmail("");
      setPhone("");
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setStaff((prev) => [
      ...prev,
      { id: `STF-${Date.now()}`, name: fullName.trim(), email: email.trim(), phone: phone.trim(), role: staffRole, active: true },
    ]);
    setFullName("");
    setEmail("");
    setPhone("");
    setNotice({ tone: "success", text: "Đã thêm nhân sự bãi xe mới." });
  }

  async function handleToggleStatus(item: StaffItem) {
    if (!isOwner) {
      setNotice({ tone: "error", text: "Chỉ Chủ bãi xe mới có quyền thay đổi trạng thái nhân sự." });
      return;
    }
    const nextActive = !item.active;
    setStaff((prev) => prev.map((s) => (s.id === item.id ? { ...s, active: nextActive } : s)));
    if (backendConnected && !item.id.startsWith("STF-")) {
      const res = await updateStaffStatusLive(item.id, nextActive ? "ACTIVE" : "SUSPENDED");
      if (!res.ok) {
        setNotice({ tone: "error", text: res.message });
        return;
      }
      setNotice({ tone: "success", text: res.message });
      return;
    }
    setNotice({ tone: "success", text: `Đã ${nextActive ? "kích hoạt" : "tạm khóa"} nhân sự ${item.name}.` });
  }

  return (
    <PartnerShell title="Nhân sự bãi xe & Ca trực">
      {notice ? <AlertBanner tone={notice.tone}>{notice.text}</AlertBanner> : null}

      <section className="rounded-lg border border-border-default bg-surface p-4">
        <h2 className="mb-3 font-title text-base font-semibold text-primary-navy">
          Thêm nhân sự vận hành bãi xe
        </h2>
        <form onSubmit={handleAddStaff} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Họ và tên</span>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Nguyễn Văn B"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Email công vụ</span>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="guard2@smartpark.local"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Số điện thoại</span>
            <input
              type="text"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="0912345678"
              className="min-h-[40px] rounded-md border border-border-strong px-3 text-sm"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs">
            <span className="font-semibold">Vai trò</span>
            <select
              value={staffRole}
              onChange={(e) => setStaffRole(e.target.value as "MANAGER" | "GUARD")}
              aria-label="Chọn vai trò nhân sự"
              className="min-h-[40px] rounded-md border border-border-strong bg-surface px-3 text-sm"
            >
              <option value="GUARD">Bảo vệ trực cổng</option>
              <option value="MANAGER">Quản lý bãi</option>
            </select>
          </label>
          <div className="flex items-end">
            <button
              type="submit"
              disabled={!isOwner}
              className="min-h-[40px] w-full rounded-md bg-action-blue px-3 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50"
            >
              Thêm nhân sự
            </button>
          </div>
        </form>
      </section>

      <section className="overflow-x-auto rounded-lg border border-border-default bg-surface">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border-default bg-surface-subtle text-label-md text-on-surface-subtle">
              <th scope="col" className="px-4 py-3">Họ và tên</th>
              <th scope="col" className="px-4 py-3">Vai trò</th>
              <th scope="col" className="px-4 py-3">Liên hệ</th>
              <th scope="col" className="px-4 py-3">Trạng thái</th>
              <th scope="col" className="px-4 py-3 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border-default">
            {staff.map((m) => (
              <tr key={m.id} className="hover:bg-surface-bg">
                <td className="px-4 py-3 font-semibold">{m.name}</td>
                <td className="px-4 py-3">{ROLE_LABELS[m.role]}</td>
                <td className="px-4 py-3 font-mono text-xs text-text-secondary">
                  <div>{m.email}</div>
                  <div>{m.phone}</div>
                </td>
                <td className="px-4 py-3">
                  <StatusBadge tone={m.active ? "success" : "warning"}>
                    {m.active ? "Đang trực" : "Tạm khóa"}
                  </StatusBadge>
                </td>
                <td className="px-4 py-3 text-right">
                  {m.role === "OWNER" ? (
                    <span className="text-xs text-text-secondary">Chủ bãi chính</span>
                  ) : (
                    <button
                      type="button"
                      disabled={!isOwner}
                      onClick={() => handleToggleStatus(m)}
                      className="min-h-[36px] rounded-md border border-border-strong px-2.5 text-xs font-semibold hover:bg-surface-subtle disabled:opacity-50"
                    >
                      {m.active ? "Tạm khóa" : "Mở lại"}
                    </button>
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
