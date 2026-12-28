create table if not exists lesson_materials (
    id bigserial primary key,
    booking_id bigint not null references bookings(id),
    tutor_id bigint not null references tutor_profiles(id),
    student_id bigint not null references users(id),
    type varchar(50) not null,
    title varchar(120) not null,
    content text,
    file_url varchar(1000),
    original_file_name varchar(255),
    created_at timestamp
);

create index if not exists idx_lesson_material_booking on lesson_materials(booking_id);
create index if not exists idx_lesson_material_tutor on lesson_materials(tutor_id);
create index if not exists idx_lesson_material_student on lesson_materials(student_id);
