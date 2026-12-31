-- Identity module: people who can sign in.
-- The table is called app_user because "user" is a reserved word in PostgreSQL.
-- Only the minimum personal data is stored (GDPR).

CREATE TABLE app_user
(
    id                     UUID                     NOT NULL,
    email                  VARCHAR(254)             NOT NULL,
    display_name           VARCHAR(100)             NOT NULL,
    phone                  VARCHAR(30),
    password_hash          VARCHAR(255)             NOT NULL,
    role                   VARCHAR(20)              NOT NULL,
    consent_policy_version VARCHAR(20),
    consent_accepted_at    TIMESTAMP WITH TIME ZONE,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT app_user_email_key UNIQUE (email),
    -- E-mails are stored normalized, so uniqueness is case-insensitive in practice.
    CONSTRAINT app_user_email_lowercase CHECK (email = lower(email)),
    -- Consent is either fully recorded or absent (staff accounts).
    CONSTRAINT app_user_consent_complete
        CHECK ((consent_policy_version IS NULL) = (consent_accepted_at IS NULL))
);
