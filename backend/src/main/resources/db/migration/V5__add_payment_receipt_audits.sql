CREATE SEQUENCE IF NOT EXISTS speakit_acc.payment_receipt_audit_seq
    START WITH 1
    INCREMENT BY 50;

CREATE TABLE IF NOT EXISTS speakit_acc.t_payment_receipt_audits (
    id                 BIGINT PRIMARY KEY DEFAULT nextval('speakit_acc.payment_receipt_audit_seq'),
    payment_id         BIGINT       NOT NULL,
    user_id            BIGINT       NOT NULL,
    action_type        VARCHAR(30)  NOT NULL,
    recipient_email    VARCHAR(255),
    status             VARCHAR(20)  NOT NULL,
    ip_address         VARCHAR(64),
    user_agent         VARCHAR(500),
    error_message      VARCHAR(1000),
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_end_date TIMESTAMP,
    version            BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_payment_receipt_audits_payment_id
    ON speakit_acc.t_payment_receipt_audits (payment_id);

CREATE INDEX IF NOT EXISTS idx_payment_receipt_audits_user_id
    ON speakit_acc.t_payment_receipt_audits (user_id);

CREATE INDEX IF NOT EXISTS idx_payment_receipt_audits_action_type
    ON speakit_acc.t_payment_receipt_audits (action_type);

CREATE INDEX IF NOT EXISTS idx_payment_receipt_audits_created_at
    ON speakit_acc.t_payment_receipt_audits (created_at);
