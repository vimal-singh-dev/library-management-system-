# LibraryOS — UI/UX Design System

## 1. Visual Identity & Design Principles
- **Aesthetic**: Clean enterprise SaaS — calm neutral surfaces, crisp hairline borders, high-contrast typography, zero decorative clutter.
- **Typography**: `Inter` (UI/body) + `JetBrains Mono` (accession numbers, ISBNs, receipts, API codes).
- **Accessibility Target**: **WCAG 2.2 Level AA** (`>= 4.5:1` normal text contrast, visible 2px focus rings, full keyboard navigation, `prefers-reduced-motion` support, minimum 44x44px mobile touch targets).

## 2. Color Tokens (Light & Dark Themes)

| Token | Light Mode | Dark Mode | Usage |
| --- | --- | --- | --- |
| `--bg-canvas` | `#F8FAFC` | `#0B1120` | App canvas background |
| `--bg-surface` | `#FFFFFF` | `#111827` | Cards, drawers, tables |
| `--bg-muted` | `#F1F5F9` | `#1E293B` | Table headers, secondary badges |
| `--text-primary` | `#0F172A` | `#F8FAFC` | Headings, body text |
| `--text-secondary` | `#475569` | `#94A3B8` | Metadata, helper text |
| `--primary` | `#3730A3` (Indigo 800) | `#6366F1` (Indigo 500) | Primary CTAs, active nav |
| `--primary-hover` | `#312E81` | `#4F46E5` | Button hover states |
| `--border` | `#E2E8F0` | `#1F2937` | Card & input borders |
| `--success` | `#15803D` | `#22C55E` | `AVAILABLE`, `PAID`, `ACTIVE` |
| `--warning` | `#B45309` | `#F59E0B` | `RESERVED`, `DUE_SOON`, `PARTIALLY_PAID` |
| `--danger` | `#B91C1C` | `#EF4444` | `OVERDUE`, `LOST`, `SUSPENDED` |

## 3. Spacing, Radius & Elevation
- **Scale**: `4px` base grid (`4, 8, 12, 16, 20, 24, 32, 48, 64`).
- **Radius**: `6px` inputs/buttons (`rounded-md`), `10px` cards (`rounded-xl`), `9999px` status pills.
- **Elevation**: Prefer `1px solid var(--border)` over heavy drop shadows; reserve subtle `shadow-sm`/`shadow-lg` for popovers, modals, and command bars.

## 4. Reusable Component Library (`frontend/src/components/`)
- `AppShell` (collapsible sidebar, top bar with branch selector, theme toggle, notification bell, command palette shortcut)
- `DataTable` (server-side pagination, sortable headers, search, skeleton loading rows, accessible empty state)
- `StatusBadge` (semantic color + accessible icon/text — never color alone)
- `BookCard` & `AvailabilityPill`
- `ConfirmDialog` (mandatory confirmation for destructive actions like withdrawal, suspension, fine waiver)
- `BarcodeScannerInput` (supports USB HID scanner rapid Enter submission + camera QR/barcode fallback)
- `ReceiptModal` (printable loan & payment receipt)
- `DigitalMemberCard` (QR membership ID card with branch & validity)
- `ErrorBoundary` & `FormFieldError`
