# Collaborative Task Management System

A full-stack task manager where a team creates projects, assigns tasks on a
To Do / In Progress / Done board, comments on tasks, and sees each other's
changes **live** (no page refresh) via WebSockets.

Built as **one deployable service**: the React frontend is built into Spring
Boot's static folder, so a single jar (or one Docker image) serves both the
REST API and the UI. No microservices, no extra infrastructure to run.

## Features

- Register / login with **BCrypt**-hashed passwords and **JWT** authentication
  (JWT signing/validation implemented with the JDK's HMAC-SHA256 — see
  `security/JwtService.java`, no extra dependency)
- **Role-based access (RBAC):** `ADMIN` can delete projects/tasks and manage
  members; `MEMBER` can create projects, tasks and comments and move tasks
  between statuses. Enforced in the service layer and reflected in the UI
  (delete buttons are hidden for members)
- Projects with members (added by registered email)
- Task board grouped by status, with priority (LOW/MEDIUM/HIGH) and assignee
- Comments per task
- **Real-time updates:** STOMP over WebSocket — task/project/comment changes
  are broadcast to all connected browsers, which refetch and show a
  "live update" toast. Open the app in two tabs to see it work
- Seed demo data (below) so the app is explorable immediately
- Runs on in-memory H2 by default; switches to PostgreSQL with env vars

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3 (Web, Data JPA, Security, WebSocket, Validation) |
| Frontend | React 18 + Vite (plain JavaScript, plain CSS, `@stomp/stompjs`) |
| Database | H2 (default) or PostgreSQL (via env vars) |
| Auth | BCrypt + hand-rolled HS256 JWT, stateless Spring Security filter chain |
| Build / CI | Maven, GitHub Actions |
| Deploy | Multi-stage Dockerfile, Render (`render.yaml`) |

## Architecture

```
Browser (React SPA)
   |  REST  /api/**   (Authorization: Bearer <JWT>)
   |  STOMP /ws       (subscribe /topic/projects)
   v
Spring Boot (single jar)
   controller -> service (RBAC rules here) -> repository (Spring Data JPA)
   security: JwtAuthFilter validates the token on every request
   BroadcastService -> SimpMessagingTemplate -> /topic/projects/{id}
   serves the built React app from src/main/resources/static
   |
   v
H2 (default)  or  PostgreSQL (SPRING_DATASOURCE_* env vars)
```

Packages under `com.praveen.taskmanager`: `config`, `controller`, `dto`
(records for every request/response — entities are never exposed directly),
`model` (JPA entities), `repository`, `security`, `service`.

## Demo credentials

Seeded automatically when the database is empty:

| Role | Email | Password |
|---|---|---|
| ADMIN | `admin@demo.com` | `Admin@123` |
| MEMBER | `member@demo.com` | `Member@123` |

They come with a sample project, **Website Launch**, with tasks in every
status. New registrations are created as `MEMBER`.

## Run locally

Prerequisites: Java 21, Maven, Node 20+.

```bash
# 1. Build the frontend (output goes into src/main/resources/static)
cd frontend
npm install
npm run build
cd ..

# 2. Run the backend (serves API + UI on http://localhost:8080)
mvn spring-boot:run
```

Or package and run the jar:

```bash
mvn package
java -jar target/collaborative-task-management-system-1.0.0.jar
```

Then open <http://localhost:8080> and log in with a demo account.
For frontend development with hot reload, run `npm run dev` in `frontend/`
(Vite proxies `/api` and `/ws` to Spring Boot on port 8080).

Run the tests with `mvn test`.

## API

| Method | Endpoint | Notes |
|---|---|---|
| POST | `/api/auth/register` | `{name, email, password}` → `{token, user}` |
| POST | `/api/auth/login` | `{email, password}` → `{token, user}` |
| GET | `/api/auth/me` | current user from JWT |
| GET / POST | `/api/projects` | list (admin: all, member: own) / create |
| GET / PUT / DELETE | `/api/projects/{id}` | delete is ADMIN only |
| POST | `/api/projects/{id}/members` | `{email}` — ADMIN only |
| DELETE | `/api/projects/{id}/members/{userId}` | ADMIN only |
| GET / POST | `/api/projects/{id}/tasks` | list / create task |
| PUT / DELETE | `/api/tasks/{id}` | delete is ADMIN only |
| PATCH | `/api/tasks/{id}/status` | `{status: TODO\|IN_PROGRESS\|DONE}` |
| GET / POST | `/api/tasks/{id}/comments` | list / add comment |
| GET | `/api/users` | id, name, email, role (for pickers) |
| GET | `/api/health` | public health check |

All endpoints except `/api/auth/**`, `/api/health`, the static UI and `/ws`
require `Authorization: Bearer <JWT>`.

## WebSocket live updates

- Endpoint: `/ws` (plain WebSocket, STOMP protocol; simple broker on `/topic`)
- On task create/update/delete/status change, comment add, and project
  create/update/delete/member change, the backend broadcasts a small JSON
  event `{type, projectId, taskId, message, actor}` to
  `/topic/projects/{projectId}` and `/topic/projects`
- The React client subscribes with `@stomp/stompjs`, refetches the affected
  data over REST, and shows a toast — so another open tab reflects the change
  without refreshing
- Simplification: the WebSocket handshake does not require a JWT (events only
  say "something changed"; all actual data still comes through the secured
  REST API). Adding JWT validation on the STOMP CONNECT frame is the natural
  next hardening step

## PostgreSQL configuration

By default the app uses in-memory H2 (data resets on restart — fine for a
demo). To use PostgreSQL, set:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:5432/<database>
SPRING_DATASOURCE_USERNAME=<user>
SPRING_DATASOURCE_PASSWORD=<password>
JWT_SECRET=<a-long-random-secret>
```

`PORT` controls the HTTP port (default 8080) and `JPA_DDL_AUTO` the Hibernate
schema mode (default `update`).

## Deploy to Render

This repo includes a `Dockerfile` (multi-stage: Node builds the frontend,
Maven builds the jar with the UI inside, a small JRE image runs it) and a
`render.yaml` blueprint (free web service, Docker runtime, health check on
`/api/health`, generated `JWT_SECRET`).

1. Push this repo to GitHub.
2. On [Render](https://render.com): **New → Blueprint**, select the repo —
   Render reads `render.yaml` and creates the
   `collaborative-task-management-system` web service.
   (Or **New → Web Service**, choose Docker, and Render will use the
   `Dockerfile` directly.)
3. Deploy. First build takes a few minutes; the free tier sleeps when idle,
   so the first request after a pause is slow.
4. Optional: create a Render PostgreSQL instance and set the
   `SPRING_DATASOURCE_*` env vars above for persistent data. Without it, H2
   in-memory data (including registrations) resets on every restart/redeploy,
   and the demo accounts are re-seeded.

GitHub Actions CI (`.github/workflows/ci.yml`) builds the frontend and runs
`mvn test package` on every push and pull request.

## Interview talking points

- "It's a single Spring Boot service that also serves the React build, so
  deployment is one Docker image — I kept the architecture deliberately
  simple: controller → service → repository layers."
- "Authentication is stateless JWT. I implemented HS256 signing myself with
  the JDK's `Mac` HMAC so I understand exactly what a JWT is — header,
  payload, signature — and passwords are stored as BCrypt hashes."
- "Authorization is role-based: ADMIN vs MEMBER checks live in the service
  layer, so the API returns 403 even if someone calls it directly; the UI
  just hides buttons members can't use."
- "For real-time updates I used STOMP over WebSocket. When a task changes,
  the service broadcasts a small event to a topic and every connected
  browser refetches and shows a toast — you can see it by opening two tabs."
- "The API only returns DTO records, never JPA entities, which avoids
  leaking password hashes and JSON serialization loops from bidirectional
  relationships."
- "It runs anywhere with zero setup on in-memory H2, and switches to
  PostgreSQL purely through environment variables, which is how it's
  configured on Render."
