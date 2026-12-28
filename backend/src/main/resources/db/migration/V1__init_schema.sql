create table if not exists users (
    id bigserial primary key,
    name varchar(255),
    surname varchar(255),
    date_of_birth date,
    username varchar(255) not null unique,
    email varchar(255) not null unique,
    password varchar(255) not null,
    role varchar(50),
    created_at timestamp
);

create table if not exists tutor_profiles (
    id bigserial primary key,
    user_id bigint not null unique references users(id),
    bio varchar(255),
    headline varchar(255),
    profile_image_url varchar(255),
    average_rating double precision,
    total_sessions integer
);

create table if not exists subjects (
    id bigserial primary key,
    name varchar(255) not null unique
);

create table if not exists tutor_subjects (
    id bigserial primary key,
    tutor_profile_id bigint not null references tutor_profiles(id),
    subject_id bigint not null references subjects(id),
    price double precision not null,
    constraint uk_tutor_subject unique (tutor_profile_id, subject_id)
);

create table if not exists availability_slots (
    id bigserial primary key,
    tutor_id bigint references tutor_profiles(id),
    start_time timestamp,
    end_time timestamp,
    booked boolean not null default false
);

create table if not exists bookings (
    id bigserial primary key,
    tutor_id bigint not null references tutor_profiles(id),
    student_id bigint not null references users(id),
    slot_id bigint not null unique references availability_slots(id),
    subject_id bigint not null references subjects(id),
    topic varchar(255),
    meet_link varchar(255),
    status varchar(50) not null,
    created_at timestamp
);

create index if not exists idx_tutor_subject_subject on tutor_subjects(subject_id);
create index if not exists idx_booking_student on bookings(student_id);
create index if not exists idx_booking_tutor on bookings(tutor_id);
create index if not exists idx_slot_tutor_booked on availability_slots(tutor_id, booked);
