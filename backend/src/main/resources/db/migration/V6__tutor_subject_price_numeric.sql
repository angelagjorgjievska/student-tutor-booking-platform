alter table tutor_subjects
    alter column price type numeric(10, 2)
    using price::numeric(10, 2);
