CREATE TABLE location_label_cache (
    lat_grid NUMERIC(6,3) NOT NULL,
    lng_grid NUMERIC(6,3) NOT NULL,
    label VARCHAR(160) NOT NULL,
    state VARCHAR(80) NOT NULL,
    country VARCHAR(80) NOT NULL,
    PRIMARY KEY (lat_grid, lng_grid)
);

CREATE TABLE location_search_cache (
    query VARCHAR(100) PRIMARY KEY,
    results TEXT NOT NULL
);

ALTER TABLE user_profiles ADD COLUMN tradition_override BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE user_profiles SET tradition_override = TRUE
WHERE tradition <> 'GENERAL' AND NOT location_fallback;
