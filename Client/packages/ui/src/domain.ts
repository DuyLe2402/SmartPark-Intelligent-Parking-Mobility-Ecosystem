/**
 * SmartPark V4.2 — Shared Domain Contracts (SRS V4.2 compliant)
 * Enforces capacity-based parking (available = capacity - present - held)
 * and strict separation of PaymentState (PAID) vs GateExitState (EXITED).
 */

export type PlatformRole = "SYS_ADMIN" | "SYS_ACCOUNTANT" | "SYS_SUPPORT";
export type PartnerRole = "OWNER" | "MANAGER" | "GUARD";
export type DriverRole = "DRIVER" | "GUEST";
export type SmartParkRole = PlatformRole | PartnerRole | DriverRole;

export type LotType =
  | "HOUSEHOLD"
  | "MINI_APARTMENT"
  | "RESIDENTIAL"
  | "OFFICE"
  | "COMMERCIAL"
  | "PUBLIC";

export type OperatingMode = "MANUAL" | "SEMI_AUTO" | "AUTOMATED";

export type VehicleType = "MOTORBIKE" | "CAR" | "E_BIKE";

export type SessionLifecycleState =
  | "ENTRY_PENDING"
  | "ACTIVE"
  | "AWAITING_PAYMENT"
  | "PAID_PENDING_EXIT" // Explicitly separate from EXITED (PAID !== EXITED)
  | "EXIT_AUTHORIZED"
  | "EXITED"
  | "EXCEPTION";

export interface CapacitySnapshot {
  readonly capacity: number;
  readonly present: number;
  readonly held: number;
}

export function computeAvailableCapacity(snapshot: CapacitySnapshot): number {
  return Math.max(0, snapshot.capacity - snapshot.present - snapshot.held);
}

export function formatVnd(amount: number): string {
  return `${amount.toLocaleString("vi-VN")} ₫`;
}

export const SUNNY_MOBILITY_TOKENS = {
  primaryNavy: "#142D50",
  primaryNavyHover: "#1E3F6E",
  brandYellow: "#FFD43B",
  actionBlue: "#2563EB",
  actionBlueHover: "#1D4ED8",
  surfaceBg: "#F5F7FA",
  surface: "#FFFFFF",
  surfaceSubtle: "#EFF1F4",
  borderDefault: "#E2E8F0",
  borderStrong: "#CBD5E1",
  textMain: "#0F172A",
  textSecondary: "#64748B",
  success: "#15803D",
  warning: "#D97706",
  error: "#DC2626",
} as const;
