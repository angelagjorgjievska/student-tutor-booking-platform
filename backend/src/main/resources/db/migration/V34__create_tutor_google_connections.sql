create table tutor_google_connections (
    tutor_user_id bigint primary key references users(id) on delete cascade,
    encrypted_refresh_token text not null,
    connected_at timestamp with time zone not null
);