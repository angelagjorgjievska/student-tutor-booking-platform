alter table if exists subjects
    add column if not exists reviewed_by_id bigint;

alter table if exists subjects
    add column if not exists reviewed_at timestamp;

alter table if exists subjects
    add column if not exists admin_message varchar(1000);

do $$
begin
    if not exists (
        select 1
        from information_schema.table_constraints
        where constraint_name = 'fk_subjects_reviewed_by'
          and table_name = 'subjects'
    ) then
        alter table subjects
            add constraint fk_subjects_reviewed_by
            foreign key (reviewed_by_id) references users(id);
    end if;
end $$;
