import type { ReactNode } from "react";
import { AlertTriangle, CheckCircle2, Info, ShieldAlert } from "lucide-react";
import { computeAvailableCapacity, type CapacitySnapshot } from "./domain";

export type BadgeTone = "success" | "warning" | "error" | "info" | "neutral" | "yellow";

const BADGE_CLASSES: Record<BadgeTone, string> = {
  success: "bg-success-bg text-on-success-bg",
  warning: "bg-warning-bg text-on-warning-bg",
  error: "bg-error-bg text-on-error-bg",
  info: "bg-action-tint text-on-action-tint",
  neutral: "bg-surface-subtle text-on-surface-subtle",
  yellow: "bg-brand-yellow text-on-brand-yellow",
};

export function StatusBadge({
  tone,
  children,
}: {
  tone: BadgeTone;
  children: ReactNode;
}) {
  return (
    <span
      role="status"
      className={`inline-flex items-center gap-1 rounded-sm px-2.5 py-1 text-xs font-semibold ${BADGE_CLASSES[tone]}`}
    >
      {children}
    </span>
  );
}

export function KpiCard({
  label,
  value,
  hint,
  tone = "default",
}: {
  label: string;
  value: string;
  hint?: string;
  tone?: "default" | "success" | "warning" | "error" | "blue";
}) {
  const valueClass =
    tone === "success"
      ? "text-success"
      : tone === "warning"
        ? "text-warning-text"
        : tone === "error"
          ? "text-error"
          : tone === "blue"
            ? "text-action-blue"
            : "text-primary-navy";

  return (
    <div className="rounded-xl border border-border-default bg-surface p-5 shadow-xs">
      <div className="text-xs font-medium text-text-secondary">{label}</div>
      <div className={`mt-1.5 font-mono text-2xl font-bold tabular-nums ${valueClass}`}>
        {value}
      </div>
      {hint ? <div className="mt-1 text-xs text-text-secondary">{hint}</div> : null}
    </div>
  );
}

export function AlertBanner({
  tone,
  title,
  children,
}: {
  tone: "info" | "warning" | "error" | "success";
  title?: string;
  children: ReactNode;
}) {
  const styles = {
    info: "bg-action-tint text-on-action-tint border-action-blue/25",
    warning: "bg-yellow-tint text-on-yellow-tint border-warning/30",
    error: "bg-error-bg text-on-error-bg border-error/30",
    success: "bg-success-bg text-on-success-bg border-success/30",
  }[tone];

  const Icon =
    tone === "warning"
      ? AlertTriangle
      : tone === "error"
        ? ShieldAlert
        : tone === "success"
          ? CheckCircle2
          : Info;

  return (
    <div
      role="alert"
      className={`flex items-start gap-3 rounded-xl border p-4 text-sm ${styles}`}
    >
      <Icon className="mt-0.5 h-5 w-5 shrink-0" aria-hidden="true" />
      <div className="min-w-0 flex-1">
        {title ? <div className="font-semibold">{title}</div> : null}
        <div>{children}</div>
      </div>
    </div>
  );
}

export function CapacityBar({ snapshot }: { snapshot: CapacitySnapshot }) {
  const available = computeAvailableCapacity(snapshot);
  const usedPct =
    snapshot.capacity > 0
      ? Math.min(100, Math.round(((snapshot.present + snapshot.held) / snapshot.capacity) * 100))
      : 0;
  const barColor =
    usedPct >= 95 ? "bg-error" : usedPct >= 80 ? "bg-warning" : "bg-action-blue";

  return (
    <div className="flex flex-col gap-1.5">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-mono tabular-nums">
        <span className="text-text-secondary">
          Sức chứa: <strong className="text-text-main">{snapshot.capacity}</strong> • Hiện diện:{" "}
          <strong className="text-text-main">{snapshot.present}</strong> • Giữ chỗ:{" "}
          <strong className="text-text-main">{snapshot.held}</strong>
        </span>
        <span className="font-semibold text-action-blue">Còn nhận: {available}</span>
      </div>
      <div
        className="h-2 w-full overflow-hidden rounded-full bg-surface-subtle"
        role="progressbar"
        aria-valuenow={usedPct}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-label={`Tỷ lệ lấp đầy sức chứa ${usedPct}%`}
      >
        <div className={`h-full rounded-full ${barColor}`} style={{ width: `${usedPct}%` }} />
      </div>
    </div>
  );
}

export function EmptyState({
  title,
  description,
}: {
  title: string;
  description: string;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-border-strong bg-surface p-8 text-center">
      <div className="font-title text-base font-semibold text-text-main">{title}</div>
      <p className="mt-1 max-w-md text-sm text-text-secondary">{description}</p>
    </div>
  );
}
