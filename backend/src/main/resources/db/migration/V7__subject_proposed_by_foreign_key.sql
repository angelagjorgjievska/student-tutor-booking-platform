alter table subjects
    drop constraint if exists subjects_proposed_by_id_fkey;

alter table subjects
    drop constraint if exists fk_subjects_proposed_by;

alter table subjects
    add constraint fk_subjects_proposed_by
        foreign key (proposed_by_id)
        references users(id);
