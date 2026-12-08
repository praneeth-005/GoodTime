ALTER TABLE location_label_cache ADD COLUMN timezone VARCHAR(64);
ALTER TABLE location_label_cache ALTER COLUMN state DROP NOT NULL;
ALTER TABLE location_label_cache ALTER COLUMN state TYPE VARCHAR(160);
ALTER TABLE location_label_cache ALTER COLUMN country TYPE VARCHAR(160);
UPDATE location_label_cache SET timezone = 'Asia/Kolkata' WHERE country = 'India';
DELETE FROM location_search_cache;
