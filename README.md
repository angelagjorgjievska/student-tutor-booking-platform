# TutorFlow

TutorFlow is a full-stack web application prototype for connecting students with tutors and organizing individual online lessons. Students can find tutors, book and manage lessons, and access shared materials. Tutors manage their availability and lesson outcomes, while administrators review subject requests and reported issues.

## Features

- Tutor search with subject, price, rating, and availability filters
- Lesson booking, rescheduling, cancellation, and booking history
- Google Meet links for confirmed bookings
- Tutor profiles and availability management
- Lesson materials, student reviews, and tutor replies
- Subject requests and reported issue management
- Email notifications and simulated payments

## Technology stack

| Area | Technologies |
| --- | --- |
| Frontend | React, JavaScript, Vite, CSS, React Router, Axios |
| Backend | Java 21, Spring Boot, Spring Data JPA, Spring Security |
| Database | PostgreSQL, Flyway |
| Integrations | Google Meet, Gmail SMTP |
| Tooling | Maven, ESLint |

## Project structure

```text
backend/          Spring Boot API and database migrations
frontend/         React application, organized by feature
```

The frontend contains application setup in `src/app/`, features in `src/features/`, and shared components and utilities in `src/shared/`.

The backend is organized into controllers, services, repositories, entities, and DTOs. Database migrations are stored in `backend/src/main/resources/db/migration/`.

## Local setup

### Requirements

- Java 21
- Node.js 20.19+ on the 20.x line, or 22.12+ on newer versions
- npm
- PostgreSQL

The project root is the directory containing `backend/` and `frontend/`. Maven is provided through the wrapper in `backend/`.

### Create the database

Start PostgreSQL and create a development database. The examples use port `5433` and the user `postgres`. Adjust these values to match your installation.

```bash
createdb -h localhost -p 5433 -U postgres tutordb_dev
```

The `createdb` and `psql` commands require PostgreSQL command-line tools on your PATH. You can also create the database using pgAdmin or IntelliJ's Database tool.

### Start the backend

Set the database credentials and JWT secret in your terminal or IntelliJ run configuration. Replace `your-local-password` with the password for your PostgreSQL user.

`JWT_SECRET` must be a Base64-encoded key containing at least 32 decoded bytes. The commands below generate a local key. Save it in your local run configuration to reuse it across restarts. The macOS and Linux command requires OpenSSL.

On Windows PowerShell, run the following commands from the project root.

```powershell
cd backend
$env:DB_URL = "jdbc:postgresql://localhost:5433/tutordb_dev"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "your-local-password"
$jwtKeyBytes = New-Object byte[] 32
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$random.GetBytes($jwtKeyBytes)
$random.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, run the following commands from the project root.

```bash
cd backend
export DB_URL=jdbc:postgresql://localhost:5433/tutordb_dev
export DB_USERNAME=postgres
export DB_PASSWORD='your-local-password'
export JWT_SECRET=$(openssl rand -base64 32)
sh ./mvnw spring-boot:run
```

Flyway creates and updates the database schema on startup. The backend runs on `http://localhost:7070`.

Environment variables must be available to the backend process. A `.env` file is not automatically loaded by Maven.

### Start the frontend

Leave the backend running. In a second terminal, run these commands from the project root.

```bash
cd frontend
npm ci
npm run dev
```

Open the address printed by Vite, normally `http://localhost:5173`.

The backend API address is configured in `frontend/src/shared/config/api.js`.

## Development data

After the backend has started successfully, load the demo data from another terminal at the project root.

```bash
psql -h localhost -p 5433 -U postgres -d tutordb_dev -v ON_ERROR_STOP=1 -f backend/src/main/resources/db/dev/seed.sql
```

You can also run `seed.sql` against `tutordb_dev` using pgAdmin or IntelliJ's Database tool.

The seed includes sample students, tutors, subjects, available slots, six bookings, payments, reviews, materials, and a reported issue. All prices and payments are in USD.

| Role | Email | Example data |
| --- | --- | --- |
| Student | `petar.student@tutorflow.test` | Completed and not-held programming lessons, a review, and a shared material |
| Tutor | `elena.tutor@tutorflow.test` | Subjects, availability, bookings, a student review, and a shared material |
| Administrator | `admin@tutorflow.test` | Subject requests and a reported issue |

See the [demo database instructions](backend/src/main/resources/db/dev/README.md) for the demo password and additional accounts.

The script preserves existing demo bookings when run again. It adds available slots relative to the current date. Existing bookings keep their original dates.

Use the seed only with a local development database.

## External integrations

### Google Meet

Showing bookable slots and creating a new booking require a configured Google Meet integration and a connected Google account for the tutor. Demo tutors start without a connected Google account.

Create a Google Cloud project, enable the Google Meet API, configure the OAuth consent screen, and create an OAuth client for a web application.

Set the following backend environment variables.

- `GOOGLE_MEET_CLIENT_ID`
- `GOOGLE_MEET_CLIENT_SECRET`
- `GOOGLE_MEET_TOKEN_ENCRYPTION_KEY`

The encryption key must be a Base64-encoded 32-byte key.

Register the following callback address in the Google OAuth client.

```text
http://localhost:7070/api/integrations/google/callback
```

The tutor can then connect their Google account through Settings.

The existing seed bookings use `demo://` placeholder links. These bookings can be explored without creating a Google Meet meeting.

### Gmail SMTP

Email notifications and contact form messages use Gmail SMTP through Spring Mail.

Configure the following backend environment variables.

- `CONTACT_MAIL_FROM` — sender Gmail address
- `SMTP_APP_PASSWORD` — Gmail App Password
- `CONTACT_MAIL_TO` — contact form recipient

### Payments

Payments are simulated. An external payment provider is not required.

Use the following demo card numbers.

| Card number | Result |
| --- | --- |
| `1111 2222 3333 4444` | Approved payment |
| `5555 6666 7777 8888` | Declined payment |

Enter a cardholder name, a future expiry date in `MM/YY` format, and a three-digit CVC.

## Checks

### Frontend

Run the following commands from `frontend/`.

```bash
npm run lint
npm run build
npm test
```

### Backend

Integration and HTTP tests use a separate PostgreSQL database, `tutordb_test` by default.

Create the database if it does not already exist.

```bash
createdb -h localhost -p 5433 -U postgres tutordb_test
```

Set the test database credentials in the terminal where you will run Maven.

On Windows PowerShell, run these commands from the project root.

```powershell
cd backend
$env:TEST_DB_URL = "jdbc:postgresql://localhost:5433/tutordb_test"
$env:TEST_DB_USERNAME = "postgres"
$env:TEST_DB_PASSWORD = "your-local-password"
$jwtKeyBytes = New-Object byte[] 32
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$random.GetBytes($jwtKeyBytes)
$random.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
.\mvnw.cmd test
```

On macOS or Linux, run these commands from the project root.

```bash
cd backend
export TEST_DB_URL=jdbc:postgresql://localhost:5433/tutordb_test
export TEST_DB_USERNAME=postgres
export TEST_DB_PASSWORD='your-local-password'
export JWT_SECRET=$(openssl rand -base64 32)
sh ./mvnw test
```

Flyway applies the migrations before the integration tests run.

## Prototype scope

Payments are simulated, and uploaded lesson materials are stored locally. Real payment processing and cloud file storage are possible future extensions.
