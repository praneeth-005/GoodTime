ALTER TABLE contact_messages ADD COLUMN visitor_id UUID;
UPDATE contact_messages
SET visitor_id = (SELECT id FROM visitors WHERE visitors.visitor_token = contact_messages.visitor_token)
WHERE visitor_token IS NOT NULL;
ALTER TABLE contact_messages DROP COLUMN visitor_token;
