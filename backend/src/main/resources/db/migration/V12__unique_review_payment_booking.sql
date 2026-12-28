do $$
begin
    if not exists (
        select 1
        from pg_constraint
        where conname = 'uk_reviews_booking'
    ) then
        alter table reviews
            add constraint uk_reviews_booking unique (booking_id);
    end if;

    if not exists (
        select 1
        from pg_constraint
        where conname = 'uk_payments_booking'
    ) then
        alter table payments
            add constraint uk_payments_booking unique (booking_id);
    end if;
end $$;
