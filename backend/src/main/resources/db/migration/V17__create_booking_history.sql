create table booking_history (
                                 id bigserial primary key,
                                 booking_id bigint not null references bookings(id),
                                 changed_by_user_id bigint not null references users(id),
                                 action varchar(50) not null,
                                 previous_slot_id bigint references availability_slots(id),
                                 new_slot_id bigint not null references availability_slots(id),
                                 previous_status varchar(50),
                                 new_status varchar(50) not null,
                                 reason varchar(1000),
                                 created_at timestamp not null
);

create index idx_booking_history_booking_created
    on booking_history (booking_id, created_at, id);