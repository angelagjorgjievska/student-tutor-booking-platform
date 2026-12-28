# Development database

The setup examples use `tutordb_dev` for local development and `tutordb_test` for integration tests. Set `DB_URL` to the development database before starting the backend.

Create the database before starting the backend. Flyway applies the schema migrations automatically when the application or integration tests start.

## Demo data

The seed includes sample students, tutors, subjects, availability, bookings, payments, reviews, materials, and a reported issue. All prices and payments are in USD.

Load the demo data with the following steps.

1. Start the backend with `DB_URL` pointing to `tutordb_dev`.
2. Open `tutordb_dev` in IntelliJ's Database tool or pgAdmin.
3. Open `seed.sql` from this directory.
4. Run the entire script.

The script can be run again on the same database. Existing demo bookings are kept, and additional available slots are added for the current dates.

All demo accounts use the following password.

```text
password123
```

Use these accounts to explore each role.

| Role | Email |
| --- | --- |
| Student | `petar.student@tutorflow.test` |
| Tutor | `elena.tutor@tutorflow.test` |
| Administrator | `admin@tutorflow.test` |

The `demo://` meeting links are placeholders. Booking a new lesson requires the tutor to connect a Google account.

Use this seed only with a local development database.
