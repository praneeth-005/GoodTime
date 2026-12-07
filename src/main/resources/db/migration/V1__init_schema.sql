CREATE TABLE visitors (
    id UUID PRIMARY KEY,
    visitor_token VARCHAR(64) NOT NULL UNIQUE,
    active_profile_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE user_profiles (
    id UUID PRIMARY KEY,
    visitor_id UUID NOT NULL REFERENCES visitors(id) ON DELETE CASCADE,
    profile_name VARCHAR(80) NOT NULL,
    language_code VARCHAR(16) NOT NULL,
    dob DATE,
    birth_nakshatra VARCHAR(40) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    timezone VARCHAR(64) NOT NULL,
    location_label VARCHAR(160) NOT NULL,
    tradition VARCHAR(40) NOT NULL,
    show_yoga BOOLEAN NOT NULL,
    show_karana BOOLEAN NOT NULL,
    show_gulika BOOLEAN NOT NULL,
    rahu_rule VARCHAR(16) NOT NULL CHECK (rahu_rule IN ('NOT_USED','OKAY','NOT_GOOD')),
    yama_rule VARCHAR(16) NOT NULL CHECK (yama_rule IN ('NOT_USED','OKAY','NOT_GOOD')),
    gulika_rule VARCHAR(16) NOT NULL CHECK (gulika_rule IN ('NOT_USED','OKAY','NOT_GOOD')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (visitor_id, id)
);
CREATE INDEX ix_profiles_by_visitor ON user_profiles(visitor_id, created_at, id);
ALTER TABLE visitors ADD CONSTRAINT fk_visitor_active_profile
    FOREIGN KEY (id, active_profile_id) REFERENCES user_profiles(visitor_id, id);

CREATE TABLE panchang_daily_cache (
    id BIGSERIAL PRIMARY KEY,
    panchang_date DATE NOT NULL,
    lat_grid NUMERIC(6,2) NOT NULL,
    lng_grid NUMERIC(6,2) NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    tradition VARCHAR(40) NOT NULL,
    panchang_payload JSONB NOT NULL,
    computed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (panchang_date, lat_grid, lng_grid, timezone, tradition)
);

CREATE TABLE festivals (
    id BIGSERIAL PRIMARY KEY,
    festival_date DATE NOT NULL,
    name VARCHAR(150) NOT NULL,
    tradition VARCHAR(40),
    description TEXT NOT NULL,
    localized_names JSONB NOT NULL,
    UNIQUE (festival_date, name, tradition)
);
CREATE INDEX ix_festival_date ON festivals(festival_date);

CREATE TABLE contact_messages (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    visitor_token VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
