# EduSphere — Institution Management System

Spring Boot + PostgreSQL backend and Angular + Tailwind frontend for department-wise management of HODs, teachers and students.

See **[REQUIREMENTS.md](REQUIREMENTS.md)** for roles, the permission model, implemented and planned modules, and the API reference.

## Project structure

```
backend/    Spring Boot 4.1 (Java 21) - REST API, JWT security, Flyway migrations
frontend/   Angular 21 + Tailwind CSS 4 (Teal Fresh theme)
docker-compose.yml   Local PostgreSQL (host port 5433)
```

## Run locally

### 1. Database

Use your local PostgreSQL and create the database:

```bash
createdb edusphere          # or: CREATE DATABASE edusphere;
```

Or start the bundled container (host port 5433):

```bash
docker compose up -d
```

### 2. Backend (http://localhost:8080)

```bash
cd backend
# Local PostgreSQL on 5432 - set your own credentials:
DB_USERNAME=postgres DB_PASSWORD=<your-password> ./mvnw spring-boot:run
# Docker database instead:
DB_URL=jdbc:postgresql://localhost:5433/edusphere ./mvnw spring-boot:run
```

Flyway creates the tables, and the Super Admin is created on first start.

> If Maven fails with `AccessDeniedException ... ~/.m2/repository/...`, some folders in `~/.m2` are owned by root
> (from an earlier `sudo mvn`). Fix with: `sudo chown -R $USER:$USER ~/.m2`

### 3. Frontend (http://localhost:4200)

```bash
cd frontend
npm install --legacy-peer-deps
npm start
```

## Login

| Account                    | Mobile       | Password                                                |
| -------------------------- | ------------ | ------------------------------------------------------- |
| Super Admin                | `9999999999` | `Test@123`                                              |
| Users created by Admin/HOD | their mobile | `Welcome@123` (default, must be changed at first login) |

## Configuration (environment variables)

| Variable                                              | Default                                               |
| ----------------------------------------------------- | ----------------------------------------------------- |
| `DB_URL`                                              | `jdbc:postgresql://localhost:5432/edusphere`          |
| `DB_USERNAME` / `DB_PASSWORD`                         | `postgres` / `postgres`                               |
| `JWT_SECRET`                                          | dev-only value, **change in production** (≥ 32 chars) |
| `JWT_EXPIRATION_MINUTES`                              | `480`                                                 |
| `DEFAULT_USER_PASSWORD`                               | `Welcome@123`                                         |
| `ADMIN_MOBILE` / `ADMIN_PASSWORD` / `ADMIN_FULL_NAME` | `9999999999` / `Test@123` / `Super Admin`             |
| `CORS_ALLOWED_ORIGINS`                                | `http://localhost:4200`                               |
| `SERVER_PORT`                                         | `8080`                                                |
| `UPLOAD_DIR`                                          | `./uploads` (leave attachments and task files)        |
| `APP_TIME_ZONE`                                       | `Asia/Kolkata` (decides "today" for attendance)       |
| `ATTENDANCE_LATE_AFTER`                               | `09:30` (staff check-in after this is *Late*)         |
| `TASK_OVERDUE_CRON`                                   | `0 0 8 * * *` (daily overdue task reminders)          |

## Tests

```bash
cd backend && ./mvnw test
```
