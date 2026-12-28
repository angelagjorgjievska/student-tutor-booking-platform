alter table tutor_google_connections
    add column status varchar(32) not null default 'CONNECTED',
    add constraint chk_tutor_google_connection_status
        check (status in ('CONNECTED', 'RECONNECT_REQUIRED'));