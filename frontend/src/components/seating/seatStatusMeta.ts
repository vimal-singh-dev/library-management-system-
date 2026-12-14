import type { LiveSeatView } from "@/types/seating";

export interface SeatVisualMeta {
  code: string;
  label: string;
  fillHex: string;
  borderHex: string;
  badgeClass: string;
  description: string;
}

export const SEAT_STATUS_META: Record<LiveSeatView["visualStatus"], SeatVisualMeta> = {
  AVAILABLE: {
    code: "AVL",
    label: "Available",
    fillHex: "#DCFCE7",
    borderHex: "#16A34A",
    badgeClass: "bg-emerald-100 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300",
    description: "Seat is ready for immediate assignment or reservation",
  },
  ASSIGNED: {
    code: "ASN",
    label: "Assigned (Absent)",
    fillHex: "#DBEAFE",
    borderHex: "#2563EB",
    badgeClass: "bg-blue-100 text-blue-800 border-blue-300 dark:bg-blue-950/60 dark:text-blue-300",
    description: "Active membership assigned; member not checked in currently",
  },
  OCCUPIED: {
    code: "IN",
    label: "Checked In",
    fillHex: "#F3E8FF",
    borderHex: "#9333EA",
    badgeClass: "bg-purple-100 text-purple-800 border-purple-300 dark:bg-purple-950/60 dark:text-purple-300",
    description: "Assigned member is physically checked in",
  },
  RESERVED: {
    code: "RSV",
    label: "Reserved",
    fillHex: "#FFEDD5",
    borderHex: "#EA580C",
    badgeClass: "bg-orange-100 text-orange-800 border-orange-300 dark:bg-orange-950/60 dark:text-orange-300",
    description: "Future or temporary booking hold active",
  },
  PAYMENT_OVERDUE: {
    code: "DUE",
    label: "Payment Overdue",
    fillHex: "#FEE2E2",
    borderHex: "#DC2626",
    badgeClass: "bg-red-100 text-red-800 border-red-300 dark:bg-red-950/60 dark:text-red-300",
    description: "Assigned seat with overdue membership invoice",
  },
  EXPIRING_SOON: {
    code: "EXP",
    label: "Expiring Soon",
    fillHex: "#FEF9C3",
    borderHex: "#CA8A04",
    badgeClass: "bg-yellow-100 text-yellow-900 border-yellow-400 dark:bg-yellow-950/60 dark:text-yellow-300",
    description: "Membership expires within 7 days",
  },
  MAINTENANCE: {
    code: "MNT",
    label: "Maintenance",
    fillHex: "#E5E7EB",
    borderHex: "#6B7280",
    badgeClass: "bg-slate-200 text-slate-800 border-slate-400 dark:bg-slate-800 dark:text-slate-300",
    description: "Temporarily disabled for repair or cleaning",
  },
  CLOSED: {
    code: "CLS",
    label: "Closed",
    fillHex: "#9CA3AF",
    borderHex: "#374151",
    badgeClass: "bg-zinc-200 text-zinc-900 border-zinc-400 dark:bg-zinc-800 dark:text-zinc-200",
    description: "Seat is closed or out of service",
  },
};
