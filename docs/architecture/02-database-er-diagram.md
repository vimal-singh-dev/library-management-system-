# LibraryOS — Database Entity-Relationship Diagram

The database uses **PostgreSQL 16** with `UUID` primary keys (`gen_random_uuid()`), `TIMESTAMPTZ` UTC timestamps, `NUMERIC(12,2)` for financial columns, and `@Version` optimistic locking on concurrent entities.

```mermaid
erDiagram
    INSTITUTIONS ||--o{ BRANCHES : owns
    INSTITUTIONS ||--o{ ROLES : defines
    INSTITUTIONS ||--o{ DEPARTMENTS : organizes
    INSTITUTIONS ||--o{ HOLIDAYS : observes
    INSTITUTIONS ||--o{ BORROWING_POLICIES : configures
    INSTITUTIONS ||--o{ APPLICATION_SETTINGS : stores

    BRANCHES ||--o{ SHELVES : contains
    BRANCHES ||--o{ BOOK_COPIES : houses
    BRANCHES ||--o{ LOANS : processes
    BRANCHES ||--o{ RESERVATIONS : queues
    BRANCHES ||--o{ INVENTORY_AUDITS : conducts

    USERS ||--o{ USER_ROLES : assigned
    ROLES ||--o{ USER_ROLES : granted
    ROLES ||--o{ ROLE_PERMISSIONS : has
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : maps
    USERS ||--o{ REFRESH_TOKENS : holds
    USERS ||--o{ LOGIN_HISTORY : records
    USERS ||--o| MEMBERS : linked_profile

    DEPARTMENTS ||--o{ COURSES : offers
    MEMBERS ||--o{ MEMBERSHIPS : holds
    MEMBERS ||--o{ LOANS : borrows
    MEMBERS ||--o{ RESERVATIONS : requests
    MEMBERS ||--o{ FINES : owes
    MEMBERS ||--o{ PAYMENTS : pays
    MEMBERS ||--o{ READING_LISTS : curates

    AUTHORS ||--o{ BOOK_AUTHORS : wrote
    BOOK_TITLES ||--o{ BOOK_AUTHORS : authored_by
    CATEGORIES ||--o{ BOOK_TITLES : classifies
    BOOK_TITLES ||--o{ BOOK_EDITIONS : published_as
    PUBLISHERS ||--o{ BOOK_EDITIONS : publishes
    BOOK_EDITIONS ||--o{ BOOK_COPIES : instantiated_as
    SHELVES ||--o{ BOOK_COPIES : locates
    BOOK_COPIES ||--o{ COPY_STATE_HISTORY : tracks
    BOOK_COPIES ||--o{ BOOK_TRANSFERS : moved_via

    BOOK_COPIES ||--o{ LOANS : lent_in
    LOANS ||--o{ LOAN_RENEWALS : extended_by
    BOOK_TITLES ||--o{ RESERVATIONS : reserved_for
    RESERVATIONS ||--o| RESERVATION_ALLOCATIONS : fulfilled_by
    BOOK_COPIES ||--o{ RESERVATION_ALLOCATIONS : allocated_copy

    LOANS ||--o{ FINES : incurs
    FINES ||--o{ PAYMENT_ALLOCATIONS : settled_by
    PAYMENTS ||--o{ PAYMENT_ALLOCATIONS : allocates
    PAYMENTS ||--o{ REFUNDS : refunded_via

    SUPPLIERS ||--o{ PURCHASE_ORDERS : fulfills
    PURCHASE_ORDERS ||--o{ PURCHASE_ORDER_ITEMS : contains
    PURCHASE_ORDERS ||--o{ ACQUISITIONS : creates

    BOOK_TITLES ||--o{ DIGITAL_RESOURCES : linked_to
    DIGITAL_RESOURCES ||--o{ RESOURCE_ACCESS_LOGS : audited_in

    READING_LISTS ||--o{ READING_LIST_ITEMS : includes
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ NOTIFICATION_PREFERENCES : configures
    OUTBOX_EVENTS ||--o{ NOTIFICATIONS : dispatches
    USERS ||--o{ AUDIT_LOGS : triggers
```
