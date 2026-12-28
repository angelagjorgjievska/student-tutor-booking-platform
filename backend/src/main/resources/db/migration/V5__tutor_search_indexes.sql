create index if not exists idx_tutor_subjects_subject_id
    on tutor_subjects(subject_id);

create index if not exists idx_tutor_subjects_tutor_profile_id
    on tutor_subjects(tutor_profile_id);

create index if not exists idx_availability_slots_tutor_start_booked
    on availability_slots(tutor_id, start_time, booked);

create index if not exists idx_reviews_tutor_id
    on reviews(tutor_id);

create index if not exists idx_bookings_status
    on bookings(status);
