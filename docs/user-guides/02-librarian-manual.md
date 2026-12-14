# LibraryOS — Librarian Manual

## 1. Circulation Desk (`/librarian`)
- **Issuing a Book**: Scan the member's QR digital pass (or enter their Member Code) -> verify `ACTIVE` status -> scan or enter the copy Accession Number (`ACC-2026-...`) -> click **Issue Book** and print the transaction receipt.
- **Returning a Book**: Scan the copy barcode/accession -> select observed physical condition (`NEW`, `GOOD`, `FAIR`, `POOR`, or `DAMAGED`) -> click **Complete Return & Allocate Queue**. Overdue fines are automatically assessed (excluding holidays), and waiting reservations are automatically promoted.

## 2. Catalog & Bulk Operations (`/librarian/books`)
- Register new titles with optional ISBN-13 external lookup.
- Upload CSV/XLSX bulk imports using **Preview Import** to inspect duplicate ISBNs or validation errors before committing.
- Export catalog snapshots in CSV, Excel, or MARC21 format.

## 3. Inventory, Stock Audits & Fine Collection
- Manage copy lifecycle states (`AVAILABLE`, `UNDER_REPAIR`, `DAMAGED`, `LOST`, `WITHDRAWN`) in `/librarian/inventory` and run branch stock verification audits.
- Collect offline `CASH` / `UPI` / `CARD` fine payments in `/librarian/fines` and print PDF receipts.
