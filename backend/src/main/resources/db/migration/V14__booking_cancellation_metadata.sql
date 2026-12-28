alter table bookings
    add column if not exists cancelled_by varchar(50),
    add column if not exists cancellation_reason varchar(1000),
    add column if not exists cancelled_at timestamp;
