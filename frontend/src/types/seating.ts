export interface Building {
  id: string;
  institutionId: string;
  branchId: string;
  code: string;
  name: string;
  address?: string;
}

export interface Floor {
  id: string;
  buildingId: string;
  floorNumber: number;
  name: string;
}

export interface ReadingRoom {
  id: string;
  floorId: string;
  code: string;
  name: string;
  roomType: string;
  widthPx: number;
  heightPx: number;
  gridSize: number;
}

export interface SeatingZone {
  id: string;
  readingRoomId: string;
  code: string;
  name: string;
  zoneType: string;
  colorHex: string;
}

export interface SeatType {
  id: string;
  code: string;
  name: string;
  baseMonthlyFee: number;
  isAc: boolean;
  isCabin: boolean;
  hasPowerSocket: boolean;
  description?: string;
}

export type FloorObjectType =
  | "SEAT"
  | "CHAIR"
  | "SHARED_TABLE"
  | "CABIN"
  | "BOOKSHELF"
  | "RECEPTION"
  | "DOOR"
  | "WINDOW"
  | "WALL"
  | "PARTITION"
  | "CHARGING_SOCKET"
  | "WATER_DISPENSER"
  | "RESTROOM"
  | "EMERGENCY_EXIT"
  | "LOCKER"
  | "AC_UNIT"
  | "FAN"
  | "AISLE"
  | "ACCESSIBLE_SEAT";

export interface FloorPlanObjectItem {
  objectKey: string;
  objectType: FloorObjectType;
  seatId?: string;
  seatNumber?: string;
  zoneId?: string;
  seatTypeId?: string;
  label?: string;
  xPos: number;
  yPos: number;
  width: number;
  height: number;
  rotation: number;
  visible: boolean;
  hasPower?: boolean;
  hasLocker?: boolean;
  isAccessible?: boolean;
}

export interface FloorPlanVersion {
  id: string;
  floorPlanId: string;
  versionNumber: number;
  status: "DRAFT" | "PUBLISHED" | "ARCHIVED";
  canvasWidth: number;
  canvasHeight: number;
  gridSize: number;
  layoutJson: FloorPlanObjectItem[];
  notes?: string;
  publishedAt?: string;
  createdAt: string;
}

export interface LiveSeatView {
  seatId: string;
  seatNumber: string;
  displayLabel?: string;
  readingRoomId: string;
  zoneId?: string;
  zoneName?: string;
  zoneColor?: string;
  seatTypeId?: string;
  seatTypeName?: string;
  xPos: number;
  yPos: number;
  width: number;
  height: number;
  rotation: number;
  isAccessible: boolean;
  hasPower: boolean;
  hasLocker: boolean;
  physicalCondition: "GOOD" | "MAINTENANCE" | "CLOSED";
  bookingAvailability: "AVAILABLE" | "ASSIGNED" | "RESERVED" | "MAINTENANCE" | "CLOSED";
  membershipStatus: string;
  attendanceStatus: "CHECKED_IN" | "ABSENT" | "NONE";
  paymentStatus: "PAID" | "DUE" | "OVERDUE" | "NONE";
  reservationStatus: string;
  visualStatus:
    | "AVAILABLE"
    | "ASSIGNED"
    | "OCCUPIED"
    | "RESERVED"
    | "PAYMENT_OVERDUE"
    | "EXPIRING_SOON"
    | "MAINTENANCE"
    | "CLOSED";
  currentMembershipId?: string;
  assignedMemberId?: string;
  memberCode?: string;
  memberName?: string;
  memberPhone?: string;
  memberEmail?: string;
  planName?: string;
  shiftName?: string;
  membershipStartAt?: string;
  membershipEndAt?: string;
  outstandingBalance: number;
  nextDueAt?: string;
  lastCheckInAt?: string;
}

export interface ShiftDefinition {
  id: string;
  code: string;
  name: string;
  startTime: string;
  endTime: string;
  crossesMidnight: boolean;
  isFullDay: boolean;
}

export interface MembershipPlan {
  id: string;
  code: string;
  name: string;
  durationType: string;
  durationDays: number;
  durationHours?: number;
  seatMode: "FIXED" | "FLEXIBLE";
  shiftId?: string;
  seatTypeId?: string;
  baseFee: number;
  joiningFee: number;
  securityDeposit: number;
  taxPercent: number;
  graceDays: number;
  includesLocker: boolean;
  autoReleaseOnOverdue: boolean;
}
