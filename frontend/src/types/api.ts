export type RoleCode =
  | "SUPER_ADMIN"
  | "LIBRARY_ADMIN"
  | "LIBRARIAN"
  | "FACULTY"
  | "STUDENT"
  | "GUEST";

export interface UserProfile {
  id: string;
  institutionId: string;
  branchId: string | null;
  email: string;
  fullName: string;
  phone: string | null;
  status: string;
  emailVerified: boolean;
  mfaEnabled: boolean;
  roles: RoleCode[];
  permissions: string[];
}

export interface AuthResult {
  mfaRequired: boolean;
  user: UserProfile | null;
  message: string;
}

export interface Branch {
  id: string;
  institutionId: string;
  code: string;
  name: string;
  address: string | null;
  phone: string | null;
  email: string | null;
  main: boolean;
  active: boolean;
}

export interface Category {
  id: string;
  code: string;
  name: string;
  description: string | null;
}

export interface BookSummary {
  id: string;
  title: string;
  subtitle: string | null;
  deweyCode: string | null;
  subject: string | null;
  resourceType: string;
  categoryId: string | null;
  authors: string[];
  primaryIsbn13: string | null;
  publicationYear: number | null;
  language: string;
  totalCopies: number;
  availableCopies: number;
}

export interface BookCopy {
  id: string;
  editionId: string;
  branchId: string;
  shelfId: string | null;
  accessionNumber: string;
  barcode: string;
  qrCode: string;
  status:
    | "AVAILABLE"
    | "RESERVED"
    | "ISSUED"
    | "IN_TRANSIT"
    | "LOST"
    | "DAMAGED"
    | "UNDER_REPAIR"
    | "WITHDRAWN";
  physicalCondition: string;
  acquisitionDate: string | null;
  acquisitionCost: number;
}

export interface BookDetail {
  title: {
    id: string;
    title: string;
    subtitle: string | null;
    deweyCode: string | null;
    subject: string | null;
    keywords: string | null;
    description: string | null;
    resourceType: string;
    authors: { id: string; name: string }[];
  };
  editions: {
    id: string;
    isbn10: string | null;
    isbn13: string | null;
    editionLabel: string | null;
    publicationYear: number | null;
    language: string;
    pages: number | null;
  }[];
  copies: BookCopy[];
  relatedBooks: BookSummary[];
}

export interface LoanDto {
  id: string;
  receiptNumber: string;
  copyId: string;
  accessionNumber: string;
  titleId: string | null;
  bookTitle: string;
  branchId: string;
  memberId: string;
  memberCode: string;
  issuedAt: string;
  dueAt: string;
  returnedAt: string | null;
  status: string;
  renewalCount: number;
  issueCondition: string;
  returnCondition: string | null;
  fineAssessed: number;
}

export interface ReservationDto {
  id: string;
  titleId: string;
  bookTitle: string;
  branchId: string;
  memberId: string;
  status: string;
  queuePosition: number;
  queuedAt: string;
  expiresAt: string | null;
  allocatedCopyId: string | null;
}

export interface Fine {
  id: string;
  memberId: string;
  loanId: string | null;
  fineType: string;
  currency: string;
  amount: number;
  paidAmount: number;
  waivedAmount: number;
  remainingBalance: number;
  status: string;
  description: string | null;
  createdAt: string;
}

export interface Payment {
  id: string;
  memberId: string;
  amount: number;
  currency: string;
  method: string;
  provider: string;
  providerOrderId: string | null;
  status: string;
  receiptNumber: string;
  paidAt: string | null;
  createdAt: string;
}

export interface MemberSummary {
  id: string;
  userId: string;
  branchId: string;
  memberCode: string;
  memberType: string;
  fullName: string;
  email: string;
  qrToken: string;
  status: string;
  suspensionReason: string | null;
  membershipEndDate: string | null;
}

export interface DigitalResource {
  id: string;
  title: string;
  description: string | null;
  resourceType: string;
  originalFilename: string;
  mimeType: string;
  fileSizeBytes: number;
  accessLevel: string;
  licenseInfo: string | null;
  copyrightHolder: string | null;
  createdAt: string;
}

export interface NotificationItem {
  id: string;
  eventType: string;
  title: string;
  body: string;
  read: boolean;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface AnalyticsOverview {
  kpis: {
    totalTitles: number;
    totalCopies: number;
    availableCopies: number;
    issuedCopies: number;
    reservedCopies: number;
    lostAndDamagedCopies: number;
    activeLoans: number;
    overdueLoans: number;
    activeMembers: number;
    suspendedMembers: number;
    outstandingFines: number;
    totalFinesCollected: number;
    branchCount: number;
  };
  mostBorrowed: { label: string; count: number }[];
  popularCategories: { label: string; count: number }[];
  branchPerformance: {
    branchCode: string;
    branchName: string;
    totalCopies: number;
    issuedCopies: number;
    activeLoans: number;
  }[];
}
