# Dihadi: Local Job & Skill Matching Portal for Daily-Wage Workers

**Work today. Paid today.** Dihadi is a web app that connects unskilled and semi-skilled workers (masons, helpers, painters, cooks, loaders and 10 other trades) with jobs nearby. The backend is Java 17+ and Spring Boot. The frontend is plain HTML, CSS and JavaScript served by Spring Boot, with no build step. Every person, job and payment is simulated, and a background simulator keeps the city active while you use it.

## Run

You only need **JDK 17 or newer**. Maven is not required: the included Maven Wrapper downloads it on first run.

```powershell
# Windows (PowerShell)
.\mvnw.cmd spring-boot:run
```

```bash
# macOS / Linux
./mvnw spring-boot:run
```

Open http://localhost:8080. To build a jar instead, run `mvnw package`, then `java -jar target/dihadi.jar`. To change the port, set the `PORT` environment variable (PowerShell: `$env:PORT=9000`).

There is no database and nothing else to set up.

## What makes it different

| Problem daily-wage workers face | What Dihadi does |
|---|---|
| Employers pay late or not at all | **Escrow wages.** Hiring locks the full wage from the employer's wallet. When the employer confirms the work, the money reaches the worker's wallet instantly. If the employer never confirms, the wage is released automatically and the employer's pay score drops. |
| Many workers have no smartphone or data | **SMS line.** Workers can do everything with Hinglish keywords: `KAAM` (jobs), `HAAN 1` (apply), `AAYA` (check in), `PAISA` (balance), `REGISTER Raju MASON Jayanagar` (sign up). |
| Employers offer exploitative wages | **Fair Wage Guard.** A post below the legal minimum for its trade is blocked. Wages are labelled *at minimum*, *fair* or *above market*. |
| Only workers get rated | **Two-way trust.** Every employer shows a public pay-on-time score. A payment watchlist lists the slowest payers. |
| Years of work leave no record | **Kaam Patra (work passport).** A history built only from escrow-settled jobs, with monthly income, skill endorsements and a code a bank or landlord can check at `#/verify`. |
| Job apps rank jobs without explanation | **Explainable matching.** Each match score is split into named factors: skill, distance, wage, employer trust and timing. Workers also see take-home pay after bus fare and the commute time, and can have a job read aloud (EN/Hindi). |

## Demo profiles

| Profile | Role | Try this |
|---|---|---|
| Ramesh Kumar (W101) | Mason, Koramangala | Accept BuildRight's offer, check in, view the Kaam Patra |
| Lakshmi Devi (W102) | Housekeeping, SMS only | SMS line: send `STATUS`, then `HAAN` to accept Priya's offer |
| Salim Khan (W103) | Electrician | Already on site for BuildRight |
| Priya Sharma (E201) | Household | Post a job, invite nearby workers |
| BuildRight Contractors (E202) | Contractor | Hire applicants, release pay, rate workers |
| Hotel Annapoorna (E203) | Business | Cook and cleaning jobs |

The demo identifies the acting profile with an `X-User` header. A production build would use OTP login.

## Architecture

```
src/main/java/com/dihadi
├── model/        Skill (min wages), Area (city map), Worker, Employer, Job, Engagement (state machine), Txn, Activity
├── store/        DataStore: in-memory repository, single lock for consistency
├── service/
│   ├── MarketplaceService   apply → hire (escrow lock) → check-in → release / auto-release / no-show refund
│   ├── MatchingEngine       two-sided, explainable scoring (haversine distance, commute and fare model)
│   ├── WageService          Fair Wage Guard: legal minimum + live market average
│   ├── SmsGateway           keyword parser for feature phones, numbered replies
│   ├── PassportService      Kaam Patra built from settled engagements, SHA-256 verification codes
│   ├── InsightsService      demand vs supply, wage compliance, payment trends
│   ├── ActivityFeed         Server-Sent Events live feed
│   ├── DataSeeder           153 workers, 44 employers, ~4 months of history, today's jobs
│   └── Simulator            other workers and employers act every few seconds
└── web/          REST controllers + error handling
src/main/resources/static   SPA (index.html, css/app.css, js/*.js)
```

Engagement lifecycle:

```
APPLIED ──hire──▶ HIRED ──check-in──▶ WORKING ──release──▶ PAID
OFFERED ──accept─┘   └──absent──▶ NO_SHOW (escrow refunded)
```

## Main API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/workers/{id}/jobs?skill=&maxKm=` | Ranked, explained job matches |
| POST | `/api/workers/{id}/apply/{jobId}` | Apply |
| POST | `/api/workers/{id}/engagements/{eid}/{accept\|decline\|checkin\|rate}` | Worker actions |
| POST | `/api/employers/{id}/jobs` | Post a job (blocked below minimum wage) |
| GET | `/api/employers/{id}/jobs/{jobId}/candidates` | Applicants plus suggested nearby workers |
| POST | `/api/employers/{id}/engagements/{eid}/{hire\|reject\|release\|noshow\|rate}` | Employer actions |
| POST | `/api/sms` `{phone, text}` | SMS gateway webhook |
| GET | `/api/passport/verify/{code}` | Verify a Kaam Patra |
| GET | `/api/insights`, `/api/stream` | City analytics, live SSE feed |

Settings in `application.properties`: `dihadi.simulator.enabled`, `dihadi.simulator.interval-ms`.
