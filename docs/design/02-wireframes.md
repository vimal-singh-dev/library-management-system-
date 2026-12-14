# LibraryOS — Portal Wireframes & Navigation Architecture

## 1. Responsive Breakpoints
- **Mobile (`320px–767px`)**: Single-column cards, bottom/drawer navigation, 44px touch targets.
- **Tablet (`768px–1023px`)**: Collapsible rail sidebar + 2-column grid.
- **Desktop (`1024px+`)**: Persistent 240px sidebar + 12-column responsive content area.

## 2. Public Portal Wireframe (`/`, `/catalog`, `/books/[id]`, `/login`, `/register`)

```text
+-------------------------------------------------------------------+
| [Logo: LibraryOS]  Catalog  Libraries  Help    [Theme] [Sign In]  |
+-------------------------------------------------------------------+
| Hero Search: [ Search title, author, ISBN, subject...   ] [Search]|
| Filters: [Branch v] [Category v] [Language v] [Available Only x]  |
+-------------------------------------------------------------------+
| +-----------------+ +-----------------+ +-----------------+       |
| | Book Cover      | | Book Cover      | | Book Cover      |       |
| | Clean Code      | | DDIA            | | Intro Algorithms  |       |
| | R. Martin       | | M. Kleppmann    | | Cormen et al.   |       |
| | [3 Available]   | | [0 Avail / Wait]| | [5 Available]   |       |
| +-----------------+ +-----------------+ +-----------------+       |
+-------------------------------------------------------------------+
```

## 3. Member Portal (`/member/*`)
- **Sidebar**: Dashboard, Catalog, Current Loans, Borrowing History, Reservations, Digital Library, Fines & Payments, Reading Lists, Notifications, Digital ID Card, Profile & Security, Settings.
- **Dashboard KPIs**: Active Loans (`2 / 5`), Next Due Date, Unpaid Fines (`₹0.00`), Ready Pickups.

## 4. Librarian Circulation Desk (`/librarian/*`)
- **Split-Screen Issue/Return Desk**:
  - Left pane: Member QR / Code lookup -> instantly displays Member Status, Eligibility, Active Loans, Unpaid Fines.
  - Right pane: Copy Barcode / Accession scan -> validates copy state -> **Issue Book** or **Return Book** -> prints/displays Receipt.
- **Other Tabs**: Catalog & Editions, Inventory & Stock Audits, Transfers, Members & Approvals, Reservations Queue, Overdue Follow-ups, Fine Collection, Branch Reports.

## 5. Administrator Console (`/admin/*`)
- **Analytics Overview**: Total Titles, Physical Copies, Availability Ratio, Overdue Rate, Fine Collections Chart (Recharts), Top Borrowed Categories.
- **Management Sections**: Users & Admins, Roles & Permissions Matrix, Institutions & Branches, Borrowing Policies & Holidays, Acquisitions & Suppliers, Audit Logs, Notifications Config, Integrations & AI Flag, Backups & System Health, DPDP & System Settings.
