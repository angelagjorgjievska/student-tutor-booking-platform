alter table bookings
    drop constraint if exists bookings_slot_id_key;

create unique index uk_bookings_non_cancelled_slot
    on bookings (slot_id)
    where status <> 'CANCELLED';