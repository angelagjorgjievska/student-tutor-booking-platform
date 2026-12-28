ALTER TABLE reviews
    ADD COLUMN tutor_reply VARCHAR(1000),
    ADD COLUMN tutor_replied_at TIMESTAMP;