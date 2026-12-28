# Employee Helpdesk & Ticketing System

Spring Boot 3 (Java 17) + MySQL 8 + JWT. Implements the four roles ADMIN, HR, AGENT, EMPLOYEE,
manual ticket assignment, a status workflow and a full ticket history.

## Run it

1. Create the database and sample data:
   `mysql -u root -p < database/schema.sql`   (drops and recreates the helpdesk tables)
2. Set environment variables (the app refuses to start without a JWT secret):
   ```
   export DB_PASSWORD=your_mysql_password
   export JWT_SECRET=$(openssl rand -base64 48)
   # optional: DB_URL, DB_USERNAME
   ```
3. `gradle bootRun`  (or `./gradlew bootRun` if you add the wrapper) -> http://localhost:8080
4. Tests (H2 in memory, no MySQL needed): `gradle test`

## Sample logins (password for all: `Password@123`)

| Role     | Email                       | Department     |
|----------|-----------------------------|----------------|
| ADMIN    | admin@company.com           | Administration |
| HR       | priya.hr@company.com        | HR             |
| AGENT    | amit.it@company.com         | IT             |
| AGENT    | neha.finance@company.com    | Finance        |
| AGENT    | suresh.admin@company.com    | Administration |
| AGENT    | anita.hr@company.com        | HR             |
| EMPLOYEE | karan@company.com           | Operations     |
| EMPLOYEE | divya@company.com           | Finance        |

## Try it

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"karan@company.com","password":"Password@123"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')

curl -X POST localhost:8080/api/tickets -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"categoryId":5,"subject":"Mouse not working","description":"USB mouse is dead","priority":"LOW"}'
```

## API

| Method & path | Who | What |
|---|---|---|
| POST `/api/auth/login` | public | returns a JWT |
| GET `/api/auth/me` | any | current user |
| POST `/api/users` | ADMIN | create user (role + department) |
| GET `/api/users`, `/api/users/{id}` | ADMIN | list / view users |
| PUT `/api/users/{id}` | ADMIN | change name, password, role, department, active |
| GET `/api/users/agents?departmentId=` | ADMIN, HR | active agents to pick from |
| GET/POST/PUT `/api/roles` | ADMIN | manage roles |
| GET `/api/departments`, `/api/categories?departmentId=` | any | active departments / categories |
| GET `/api/departments/all`, `/api/categories/all` | ADMIN | include inactive |
| POST/PUT `/api/departments`, `/api/categories` | ADMIN | create / update |
| POST `/api/tickets` | any | raise a ticket (starts OPEN, department from category) |
| GET `/api/tickets/my` | any | tickets I raised |
| GET `/api/tickets/assigned` | ADMIN, HR, AGENT | tickets assigned to me |
| GET `/api/tickets` | ADMIN, HR | all tickets; filters `status, priority, departmentId, categoryId, assignedTo, createdBy, page, size` |
| GET `/api/tickets/escalated?days=3` | ADMIN, HR | OPEN and unassigned for N days |
| GET `/api/tickets/{id}` | owner, assigned agent, HR, ADMIN | ticket details |
| PUT `/api/tickets/{id}/assign` | ADMIN, HR | assign / reassign `{ "agentId": 3, "note": "..." }` |
| PATCH `/api/tickets/{id}/status` | see below | `{ "status": "RESOLVED", "comment": "..." }` |
| POST/GET `/api/tickets/{id}/comments` | owner, assigned agent, HR, ADMIN | conversation |
| GET `/api/tickets/{id}/history` | owner, assigned agent, HR, ADMIN | timeline |

## Status workflow

```
OPEN --(HR/Admin assigns)--> ASSIGNED --> IN_PROGRESS <--> PENDING_EMPLOYEE
                                              |
                                           RESOLVED --(employee / HR / admin)--> CLOSED
                                              |
                                              +--(employee / HR / admin rejects)--> IN_PROGRESS
```

* ASSIGNED -> IN_PROGRESS, IN_PROGRESS -> PENDING_EMPLOYEE / RESOLVED: the assigned agent, HR or admin.
* PENDING_EMPLOYEE -> IN_PROGRESS: agent/HR/admin, or the employee (replying with a comment does this automatically).
* RESOLVED -> CLOSED: the employee who raised it, HR or admin. **Agents cannot close.**
* A comment is required for RESOLVED and PENDING_EMPLOYEE.
* Reassignment keeps the current status. Assignment requires an active AGENT of the ticket's department.
* Every change writes a `ticket_history` row in the same transaction.

## Notes and decisions

* Permissions are fixed in code per role (`@PreAuthorize`). The roles API manages the role records only.
* The JWT carries only the email; the role is read from the database on each request, so deactivating a user
  or changing a role takes effect immediately.
* Hibernate `ddl-auto=none`: `database/schema.sql` owns the schema.
* Not included (listed as future work in the requirement doc): e-mail notifications, automatic assignment, SLA.
  `/api/tickets/escalated` gives HR the escalation list; a scheduled e-mail on top of it is a small addition.
