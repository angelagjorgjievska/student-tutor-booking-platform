create table if not exists reviews (
    id bigserial primary key,
    booking_id bigint not null unique references bookings(id),
    tutor_id bigint not null references tutor_profiles(id),
    student_id bigint not null references users(id),
    rating integer not null,
    comment varchar(255),
    created_at timestamp
);

create table if not exists payments (
    id bigserial primary key,
    booking_id bigint not null unique references bookings(id),
    amount double precision not null,
    currency varchar(255) not null,
    status varchar(50) not null,
    provider_reference varchar(255),
    created_at timestamp
);

create index if not exists idx_review_tutor on reviews(tutor_id);
create index if not exists idx_payment_booking on payments(booking_id);
