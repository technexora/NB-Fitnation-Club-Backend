# FIT NATION CLUB — Java Spring Boot Backend

Complete REST API backend built to match every single **Admin** and **User (Member)** screen in the Flutter app.

## Tech Stack
- **Java 21** + **Spring Boot 3.4.5**
- **Spring Security 6 + JWT** (BCrypt passwords, `ROLE_ADMIN` / `ROLE_USER`, **no public signup**)
- **Spring Data JPA + Hibernate**
- **PostgreSQL** (production) + **H2** (`dev` profile for zero-setup instant testing)
- **JPA Auditing** — **EVERY table has `created_at` & `updated_at`** via `BaseEntity` (`@CreatedDate`, `@LastModifiedDate`, `@PrePersist`, `@PreUpdate`)
- **Swagger / OpenAPI 3** (`/swagger-ui.html`)
- **OpenPDF** (real PDF export) + **Apache POI** (real `.xlsx` Excel export)

## Database Tables (All include `created_at` & `updated_at`)
| Table | Purpose |
|---|---|
| `users` | Auth accounts (`ADMIN` / `USER`), username, BCrypt password hash, status |
| `members` | Gym members (`FNC-1001`..), phone, email, joining date, status |
| `member_faces` | Registered face photo metadata/path (captured by Admin or uploaded by User) + reserved `face_embedding` column for future ML |
| `attendance_records` | Daily punch-in / punch-out logs, duration, selfie path, face match score, time validity flag |
| `gym_settings` | Club name, valid check-in hours (`05:00` – `22:30`), face match threshold, timezone |
| `notifications` | Admin dashboard notifications |

SQL DDL is provided in [schema.sql](src/main/resources/schema.sql).

## First-Time Dynamic Setup (No Static / Seeded Data)
All demo seeders have been removed — **100% of data is dynamic from PostgreSQL (`Gym`)**.

Create your very first **Admin** account once via:
`POST /api/auth/bootstrap-admin`
```json
{
  "username": "your-admin-username",
  "password": "your-strong-password",
  "displayName": "Club Admin",
  "email": "admin@yourgym.com",
  "phone": "+91 ..."
}
```
> Once the first Admin exists in the `users` table, `/api/auth/bootstrap-admin` automatically locks with HTTP `403 ADMIN_ALREADY_EXISTS`. After that, log in via `POST /api/auth/login` and add all Members, Face Photos, and Attendance dynamically.

## How to Run

### Option 1: Instant Dev Mode (H2 — no PostgreSQL required)
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console`

### Option 2: PostgreSQL Production Mode
Create database `Gym` in PostgreSQL (configured in [application.properties](src/main/resources/application.properties)):
- `spring.datasource.url=jdbc:postgresql://localhost:5432/Gym`
- `spring.datasource.username=postgres`
- Set `DB_PASSWORD` to your local PostgreSQL password.
- Override `JWT_SECRET` environment variable in production.

### Render deployment

Create a Docker Web Service with the directory containing Dockerfile as its root.
Set these environment variables using your PostgreSQL connection details.

| Variable | Value |
|---|---|
| SPRING_DATASOURCE_URL | `jdbc:postgresql://HOST:5432/DATABASE` |
| SPRING_DATASOURCE_USERNAME | Database username |
| DB_PASSWORD | Database password |
| JWT_SECRET | A unique random secret of at least 32 bytes |

Use the internal database host when available. Render supplies PORT.
Keep the dev profile disabled. Mount persistent storage at `/app/uploads`
with write access for UID 10001 to retain photos across deployments.

```bash
cd backend
mvn spring-boot:run
```

## Complete API Endpoints

### Auth (`/api/auth`)
- `POST /api/auth/bootstrap-admin` — One-time first Admin creation (auto-locked once an Admin exists)
- `POST /api/auth/login` — Login (`username`, `password`) → returns JWT + user profile + `faceRegistered`
- `GET /api/auth/me` — Get current authenticated user session

### Admin Dashboard (`/api/admin/dashboard` — `ADMIN` only)
- `GET /api/admin/dashboard/summary` — Total, active, inactive, today present/absent, %, weekly chart, recent activity
- `GET /api/admin/dashboard/weekly-chart` — 7-day attendance points

### Admin Member Management (`/api/admin/members` — `ADMIN` only)
- `GET /api/admin/members?search=&status=ACTIVE|INACTIVE`
- `GET /api/admin/members/next-id` — Auto-generated ID (`FNC-1013`)
- `POST /api/admin/members` — Add member (supports optional `facePhotoBase64`)
- `GET /api/admin/members/{memberCode}` — Member details + attendance summary + recent logs
- `PUT /api/admin/members/{memberCode}` — Edit member info / password / status
- `PATCH /api/admin/members/{memberCode}/status` — Activate / Deactivate
- `DELETE /api/admin/members/{memberCode}` — Delete member
- `POST /api/admin/members/{memberCode}/face` — Upload/capture/update registered face photo (`multipart/form-data`, field `file`)
- `GET /api/admin/members/{memberCode}/face` — Get registered face photo bytes
- `DELETE /api/admin/members/{memberCode}/face` — Remove registered face photo

### Admin Attendance (`/api/admin/attendance` — `ADMIN` only)
- `GET /api/admin/attendance?filter=TODAY|YESTERDAY|THIS_WEEK|THIS_MONTH|CUSTOM&date=YYYY-MM-DD&search=`
- `GET /api/admin/attendance/history` — Full history newest first

### Admin Reports & Exports (`/api/admin/reports` — `ADMIN` only)
- `GET /api/admin/reports?period=DAILY|WEEKLY|MONTHLY`
- `GET /api/admin/reports/export/pdf?period=DAILY|WEEKLY|MONTHLY` — Downloads real PDF
- `GET /api/admin/reports/export/excel?period=DAILY|WEEKLY|MONTHLY` — Downloads real `.xlsx`

### Admin Notifications & Gym Settings (`ADMIN` only)
- `GET /api/admin/notifications`
- `PATCH /api/admin/notifications/{id}/read`
- `GET /api/admin/settings` — Gym hours (`5:00 AM – 10:30 PM`) & face match threshold
- `PUT /api/admin/settings` — Update gym hours & threshold

### Member Attendance & Face (`/api/member` — `USER` / `ADMIN`)
- `GET /api/member/profile` — Profile + `faceRegistered`
- `GET /api/member/attendance/today` — State (`NOT_CHECKED_IN` / `CHECKED_IN` / `CHECKED_OUT`), live server time, `withinGymHours`, `gymHoursLabel`, `faceRegistered`
- `POST /api/member/attendance/check-in` — Multipart selfie (`selfie`) → checks **Gym Time Validity** (`OUTSIDE_GYM_HOURS`) + **Face Registration** (`FACE_NOT_REGISTERED`) + **Face Match** (`FACE_MISMATCH`)
- `POST /api/member/attendance/check-in/base64` — Same check-in via JSON base64
- `POST /api/member/attendance/check-out` — Check out & calculate exact duration
- `GET /api/member/attendance/today/selfie` — Get today's verified check-in selfie
- `POST /api/member/face` — Upload/update own registered selfie (`multipart/form-data`, field `file`)
- `GET /api/member/face` — Fetch own registered selfie
- `DELETE /api/member/face` — Remove own registered selfie

> **Real ML Face Recognition Hook:** Replace the body of `FaceMatchService.verify()` with your FaceNet / ArcFace / AWS Rekognition / Azure Face API call — all controllers, tables, and storage paths are already wired.
