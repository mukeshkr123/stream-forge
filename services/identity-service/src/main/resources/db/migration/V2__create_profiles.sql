CREATE TABLE identity.profiles (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    maturity_policy VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_profiles_display_name
        CHECK (display_name ~ '[^[:space:]]'),

    CONSTRAINT chk_profiles_maturity_policy
        CHECK (maturity_policy IN ('KIDS', 'TEEN', 'ADULT')),

    CONSTRAINT fk_profiles_account
        FOREIGN KEY (account_id)
        REFERENCES identity.accounts(id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_profiles_account_id
    ON identity.profiles(account_id);
