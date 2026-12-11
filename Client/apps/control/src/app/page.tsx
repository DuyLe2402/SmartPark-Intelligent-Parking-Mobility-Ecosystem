"use client";

// SRS Traceability: S02 (Platform Dashboard), S16 (Work Queue), BR-V3-01 (Capacity formula)
import Link from "next/link";
import {
  CapacityBar,
  KpiCard,
  StatusBadge,
  computeAvailableCapacity,
  formatVnd,
} from "@smartpark/ui";
import { ControlShell } from "@/components/ControlShell";
import { INITIAL_LOTS, INITIAL_PARTNERS, INITIAL_SESSIONS } from "@/lib/mock-data";

export default function ControlDashboardPage() {
  const totalCap = INITIAL_LOTS.reduce((acc, l) => acc + l.snapshot.capacity, 0);
  const totalPresent = INITIAL_LOTS.reduce((acc, l) => acc + l.snapshot.present, 0);
  const totalHeld = INITIAL_LOTS.reduce((acc, l) => acc + l.snapshot.held, 0);
  const totalAvailable = computeAvailableCapacity({
    capacity: totalCap,
    present: totalPresent,
    held: totalHeld,
  });
  const totalRevenue = INITIAL_PARTNERS.reduce((acc, p) => acc + p.monthlyRevenue, 0);
  const pendingPartners = INITIAL_PARTNERS.filter((p) => p.status === "PENDING_APPROVAL").length;

  return (
    <ControlShell
      title="Tổng quan điều hành toàn mạng lưới"
      subtitle="Giám sát sức chứa thời gian thực, hàng đợi phê duyệt và dòng tiền nền tảng"
    >
      <section aria-label="Chỉ số điều hành chính" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard
          label="Tổng chỗ còn nhận toàn mạng"
          value={`${totalAvailable} / ${totalCap}`}
          hint={`Hiện diện: ${totalPresent} • Giữ chỗ: ${totalHeld}`}
          tone="blue"
        />
        <KpiCard
          label="Doanh thu đối tác (T12/2026)"
          value={formatVnd(totalRevenue)}
          hint={`${INITIAL_PARTNERS.length} đối tác đang hoạt động`}
          tone="success"
        />
        <KpiCard
          label="Hồ sơ bãi xe chờ duyệt"
          value={String(pendingPartners)}
          hint="Cần kiểm tra giấy phép & biểu phí"
          tone="warning"
        />
        <KpiCard
          label="Ngoại lệ phiên gửi đang mở"
          value={String(INITIAL_SESSIONS.filter((s) => s.state === "EXCEPTION").length)}
          hint="Cần kiểm tra xác nhận xe ra cổng"
          tone="error"
        />
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-5 lg:col-span-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-title text-base font-semibold text-primary-navy">
              Tình trạng sức chứa theo bãi xe
            </h2>
            <Link href="/lots" className="text-sm font-semibold text-action-blue hover:underline">
              Xem tất cả bãi &amp; phiên →
            </Link>
          </div>
          <div className="flex flex-col gap-4">
            {INITIAL_LOTS.map((lot) => (
              <div key={lot.id} className="rounded-lg border border-border-default bg-surface-bg p-4">
                <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="font-semibold text-text-main">{lot.name}</div>
                    <div className="text-xs text-text-secondary">
                      {lot.partnerName} • {lot.indoor ? "Trong nhà" : "Ngoài trời"}
                    </div>
                  </div>
                  <StatusBadge tone={lot.status === "ONLINE" ? "success" : "warning"}>
                    {lot.status === "ONLINE" ? "Trực tuyến" : "Cảnh báo thiết bị"}
                  </StatusBadge>
                </div>
                <CapacityBar snapshot={lot.snapshot} />
              </div>
            ))}
          </div>
        </section>

        <section className="flex flex-col gap-4 rounded-xl border border-border-default bg-surface p-5">
          <h2 className="font-title text-base font-semibold text-primary-navy">
            Hàng đợi công việc ưu tiên
          </h2>
          <ul className="flex flex-col gap-3 text-sm">
            <li className="rounded-lg border border-border-default p-3">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold">Duyệt bãi hộ gia đình Ngõ 68</span>
                <StatusBadge tone="warning">Chờ duyệt</StatusBadge>
              </div>
              <p className="mt-1 text-xs text-text-secondary">Chủ bãi: Phạm Minh Tuấn • Chế độ thủ công</p>
              <Link href="/partners" className="mt-2 inline-block text-xs font-semibold text-action-blue hover:underline">
                Mở hồ sơ phê duyệt →
              </Link>
            </li>
            <li className="rounded-lg border border-border-default p-3">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold">Tài khoản nợ quá hạn &gt; 30 ngày</span>
                <StatusBadge tone="error">Công nợ</StatusBadge>
              </div>
              <p className="mt-1 text-xs text-text-secondary">Trần Quốc Bảo (SP-772104) • 285.000 ₫</p>
              <Link href="/postpaid" className="mt-2 inline-block text-xs font-semibold text-action-blue hover:underline">
                Xử lý công nợ →
              </Link>
            </li>
            <li className="rounded-lg border border-border-default p-3">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold">Phiên ngoại lệ chưa đóng cổng</span>
                <StatusBadge tone="info">Ngoại lệ</StatusBadge>
              </div>
              <p className="mt-1 text-xs text-text-secondary">#SES-905 • 29-E1 999.01 • An Phát</p>
              <Link href="/lots" className="mt-2 inline-block text-xs font-semibold text-action-blue hover:underline">
                Kiểm tra phiên gửi xe →
              </Link>
            </li>
          </ul>
        </section>
      </div>
    </ControlShell>
  );
}
