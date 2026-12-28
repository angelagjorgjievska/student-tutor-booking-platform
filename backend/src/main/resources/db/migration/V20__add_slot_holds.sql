alter table availability_slots
    add column held_by_user_id bigint references users(id),
    add column held_until timestamp;

alter table availability_slots
    add constraint ck_slot_hold_fields
        check (
            (held_by_user_id is null and held_until is null)
                or
            (held_by_user_id is not null and held_until is not null)
            );