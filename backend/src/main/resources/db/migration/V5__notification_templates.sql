-- V5: Notification Templates & System Defaults

CREATE TABLE notification_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    event_type VARCHAR(64) NOT NULL,
    channel VARCHAR(24) NOT NULL DEFAULT 'EMAIL',
    subject_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_notif_template UNIQUE (institution_id, event_type, channel)
);

INSERT INTO notification_templates (institution_id, event_type, channel, subject_template, body_template) VALUES
(NULL, 'REGISTRATION_VERIFICATION', 'EMAIL', 'Verify your LibraryOS account', 'Hello {{name}}, verify your email using token: {{token}} or link: {{url}}'),
(NULL, 'PASSWORD_RESET', 'EMAIL', 'LibraryOS password reset request', 'Hello {{name}}, reset your password using token: {{token}} (valid 1 hour).'),
(NULL, 'SUSPICIOUS_LOGIN', 'EMAIL', 'New sign-in alert on your LibraryOS account', 'A login from IP {{ip}} ({{userAgent}}) occurred at {{timestamp}}.'),
(NULL, 'BOOK_ISSUED', 'EMAIL', 'Book issued: {{title}}', 'Book "{{title}}" ({{accession}}) issued. Due date: {{dueDate}}. Receipt: {{receipt}}'),
(NULL, 'UPCOMING_DUE_DATE', 'EMAIL', 'Reminder: "{{title}}" due on {{dueDate}}', 'Please return or renew "{{title}}" before {{dueDate}} to avoid overdue fines.'),
(NULL, 'OVERDUE_REMINDER', 'EMAIL', 'Overdue notice: "{{title}}"', '"{{title}}" ({{accession}}) is overdue since {{dueDate}}.'),
(NULL, 'BOOK_RETURNED', 'EMAIL', 'Book returned: {{title}}', 'Returned "{{title}}" ({{accession}}). Condition: {{condition}}. Fine generated: INR {{fineAmount}}'),
(NULL, 'FINE_GENERATED', 'EMAIL', 'Library fine assessed: INR {{amount}}', 'A fine of INR {{amount}} was assessed for {{reason}}.'),
(NULL, 'PAYMENT_COMPLETED', 'EMAIL', 'Payment receipt {{receipt}}', 'Received INR {{amount}} via {{method}}. Thank you.'),
(NULL, 'RESERVATION_CONFIRMED', 'EMAIL', 'Reservation confirmed: {{title}}', 'You are #{{position}} in queue for "{{title}}" at {{branch}}.'),
(NULL, 'RESERVED_BOOK_AVAILABLE', 'EMAIL', 'Reserved book ready for pickup: {{title}}', '"{{title}}" ({{accession}}) is held for you until {{pickupDeadline}}.'),
(NULL, 'RESERVATION_EXPIRED', 'EMAIL', 'Reservation expired: {{title}}', 'Your hold for "{{title}}" expired and the copy has been released.'),
(NULL, 'MEMBERSHIP_EXPIRY', 'EMAIL', 'Membership expiring soon', 'Your LibraryOS membership expires on {{expiryDate}}. Please renew at your branch.');
