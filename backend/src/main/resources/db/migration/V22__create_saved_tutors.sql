create table saved_tutors (
                              id bigserial primary key,

                              student_id bigint not null
                                  references users(id) on delete cascade,

                              tutor_id bigint not null
                                  references tutor_profiles(id) on delete cascade,

                              created_at timestamp not null default current_timestamp,

                              constraint uk_saved_tutors_student_tutor
                                  unique (student_id, tutor_id)
);