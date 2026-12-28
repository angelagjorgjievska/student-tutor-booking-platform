alter table subjects
    add column if not exists proposal_reason varchar(1000);
