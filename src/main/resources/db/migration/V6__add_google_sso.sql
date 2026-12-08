CREATE TABLE google_accounts (
    id UUID PRIMARY KEY,
    google_sub VARCHAR(128) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL,
    display_name VARCHAR(160),
    avatar_url TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE visitors ADD COLUMN google_account_id UUID REFERENCES google_accounts(id) ON DELETE SET NULL;
CREATE INDEX ix_visitors_google_account ON visitors(google_account_id);
