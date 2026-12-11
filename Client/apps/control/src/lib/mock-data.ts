import type {
  CapacitySnapshot,
  LotType,
  OperatingMode,
  PlatformRole,
  SessionLifecycleState,
} from "@smartpark/ui";

export interface PartnerItem {
  id: string;
  name: string;
  ownerName: string;
  lotType: LotType;
  operatingMode: OperatingMode;
  status: "ACTIVE" | "PENDING_APPROVAL" | "SUSPENDED";
  lotsCount: number;
  monthlyRevenue: number;
}

export interface ParkingLotItem {
  id: string;
  name: string;
  partnerName: string;
  lotType: LotType;
  operatingMode: OperatingMode;
  indoor: boolean;
  snapshot: CapacitySnapshot;
  status: "ONLINE" | "DEGRADED" | "MAINTENANCE";
}

export interface SystemSessionItem {
  id: string;
  plate: string;
  customer: string;
  smartId: string;
  lotName: string;
  entryTime: string;
  fee: number;
  state: SessionLifecycleState;
}

export interface PostpaidAccountItem {
  smartId: string;
  customerName: string;
  tier: string;
  limit: number;
  currentDebt: number;
  overdueDays: number;
  status: "ACTIVE" | "POSTPAID_LOCKED" | "ACCOUNT_SUSPENDED";
}

export interface AuditLogItem {
  id: string;
  timestamp: string;
  actorRole: PlatformRole;
  screenCode: string;
  action: string;
  target: string;
}

export const INITIAL_PARTNERS: PartnerItem[] = [
  {
    id: "PTN-001",
    name: "Hệ thống Bãi xe Cầu Giấy",
    ownerName: "Nguyễn Văn Hùng",
    lotType: "COMMERCIAL",
    operatingMode: "AUTOMATED",
    status: "ACTIVE",
    lotsCount: 4,
    monthlyRevenue: 148500000,
  },
  {
    id: "PTN-002",
    name: "Chung cư Mini An Phát",
    ownerName: "Lê Thị Mai",
    lotType: "MINI_APARTMENT",
    operatingMode: "MANUAL",
    status: "ACTIVE",
    lotsCount: 2,
    monthlyRevenue: 32400000,
  },
  {
    id: "PTN-003",
    name: "Bãi xe Hộ gia đình Ngõ 68",
    ownerName: "Phạm Minh Tuấn",
    lotType: "HOUSEHOLD",
    operatingMode: "MANUAL",
    status: "PENDING_APPROVAL",
    lotsCount: 1,
    monthlyRevenue: 0,
  },
  {
    id: "PTN-004",
    name: "Tòa nhà Văn phòng Horizon",
    ownerName: "Trần Đức Anh",
    lotType: "OFFICE",
    operatingMode: "SEMI_AUTO",
    status: "ACTIVE",
    lotsCount: 3,
    monthlyRevenue: 215000000,
  },
];

export const INITIAL_LOTS: ParkingLotItem[] = [
  {
    id: "LOT-CG01",
    name: "SmartPark Cầu Giấy",
    partnerName: "Hệ thống Bãi xe Cầu Giấy",
    lotType: "COMMERCIAL",
    operatingMode: "AUTOMATED",
    indoor: true,
    snapshot: { capacity: 120, present: 84, held: 12 },
    status: "ONLINE",
  },
  {
    id: "LOT-AP01",
    name: "Nhà xe Chung cư An Phát",
    partnerName: "Chung cư Mini An Phát",
    lotType: "MINI_APARTMENT",
    operatingMode: "MANUAL",
    indoor: true,
    snapshot: { capacity: 60, present: 52, held: 4 },
    status: "ONLINE",
  },
  {
    id: "LOT-HZ01",
    name: "Hầm B1 Tòa nhà Horizon",
    partnerName: "Tòa nhà Văn phòng Horizon",
    lotType: "OFFICE",
    operatingMode: "SEMI_AUTO",
    indoor: true,
    snapshot: { capacity: 240, present: 218, held: 18 },
    status: "DEGRADED",
  },
  {
    id: "LOT-PB01",
    name: "Bãi Công cộng Công viên Nghĩa Đô",
    partnerName: "Hệ thống Bãi xe Cầu Giấy",
    lotType: "PUBLIC",
    operatingMode: "AUTOMATED",
    indoor: false,
    snapshot: { capacity: 180, present: 95, held: 10 },
    status: "ONLINE",
  },
];

export const INITIAL_SESSIONS: SystemSessionItem[] = [
  {
    id: "SES-901",
    plate: "29-B1 123.45",
    customer: "Nguyễn Minh An",
    smartId: "SP-849201",
    lotName: "SmartPark Cầu Giấy",
    entryTime: "10/12 08:15",
    fee: 25000,
    state: "PAID_PENDING_EXIT",
  },
  {
    id: "SES-902",
    plate: "30G-882.19",
    customer: "Vũ Thị Lan",
    smartId: "SP-612093",
    lotName: "Hầm B1 Tòa nhà Horizon",
    entryTime: "10/12 08:40",
    fee: 45000,
    state: "ACTIVE",
  },
  {
    id: "SES-903",
    plate: "29-D2 456.78",
    customer: "Khách vãng lai",
    smartId: "GUEST-TMP",
    lotName: "Bãi Công cộng Công viên Nghĩa Đô",
    entryTime: "10/12 09:05",
    fee: 15000,
    state: "AWAITING_PAYMENT",
  },
  {
    id: "SES-904",
    plate: "30H-109.22",
    customer: "Đỗ Hoàng Nam",
    smartId: "SP-509112",
    lotName: "SmartPark Cầu Giấy",
    entryTime: "10/12 07:30",
    fee: 30000,
    state: "EXITED",
  },
  {
    id: "SES-905",
    plate: "29-E1 999.01",
    customer: "Trần Quốc Bảo",
    smartId: "SP-772104",
    lotName: "Nhà xe Chung cư An Phát",
    entryTime: "10/12 06:50",
    fee: 0,
    state: "EXCEPTION",
  },
];

export const INITIAL_POSTPAID_ACCOUNTS: PostpaidAccountItem[] = [
  {
    smartId: "SP-849201",
    customerName: "Nguyễn Minh An",
    tier: "Hạng Vàng",
    limit: 500000,
    currentDebt: 120000,
    overdueDays: 0,
    status: "ACTIVE",
  },
  {
    smartId: "SP-772104",
    customerName: "Trần Quốc Bảo",
    tier: "Hạng Bạc",
    limit: 300000,
    currentDebt: 285000,
    overdueDays: 32,
    status: "ACTIVE",
  },
  {
    smartId: "SP-612093",
    customerName: "Vũ Thị Lan",
    tier: "Hạng Kim Cương",
    limit: 1000000,
    currentDebt: 190000,
    overdueDays: 5,
    status: "ACTIVE",
  },
];

export const INITIAL_AUDIT_LOGS: AuditLogItem[] = [
  {
    id: "AUD-1042",
    timestamp: "2026-12-11 08:12:04",
    actorRole: "SYS_ADMIN",
    screenCode: "Đối tác",
    action: "Phê duyệt hồ sơ bãi xe mới",
    target: "LOT-CG01 (SmartPark Cầu Giấy)",
  },
  {
    id: "AUD-1041",
    timestamp: "2026-12-11 07:55:19",
    actorRole: "SYS_ACCOUNTANT",
    screenCode: "Tài chính",
    action: "Xuất báo cáo đối soát kỳ T12/2026",
    target: "SETTLEMENT-2026-12-W2",
  },
  {
    id: "AUD-1040",
    timestamp: "2026-12-11 07:31:08",
    actorRole: "SYS_SUPPORT",
    screenCode: "CSKH",
    action: "Cập nhật trạng thái khiếu nại #DISP-408",
    target: "SP-849201 • Phiên #SES-889",
  },
];

export const TOPUP_DENOMINATIONS_SANDBOX = [
  { pay: 10000, main: 10000, bonus: 0, points: 10, label: "—" },
  { pay: 50000, main: 50000, bonus: 0, points: 50, label: "—" },
  { pay: 100000, main: 100000, bonus: 2000, points: 100, label: "Phổ biến" },
  { pay: 200000, main: 200000, bonus: 5000, points: 200, label: "Tiết kiệm" },
  { pay: 500000, main: 500000, bonus: 15000, points: 500, label: "Khuyên dùng" },
];
