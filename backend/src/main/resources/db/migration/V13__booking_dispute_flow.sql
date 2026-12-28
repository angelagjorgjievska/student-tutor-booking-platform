alter table bookings
    add column if not exists issue_type varchar(50),
    add column if not exists issue_reported_by varchar(50),
    add column if not exists issue_description varchar(1000);

alter table bookings
    drop constraint if exists bookings_status_check;

alter table bookings
    add constraint bookings_status_check
        check (status in (
            'BOOKED',
            'IN_PROGRESS',
            'AWAITING_STUDENT_CONFIRMATION',
            'COMPLETED',
            'CANCELLED',
            'DISPUTED'
        ));
