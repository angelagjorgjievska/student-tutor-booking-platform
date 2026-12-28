alter table subjects
    add column if not exists status varchar(50) not null default 'APPROVED';

alter table subjects
    add column if not exists proposed_by_id bigint references users(id);

create index if not exists idx_subject_status on subjects(status);
