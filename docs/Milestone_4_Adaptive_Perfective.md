# Milestone 4 — Adaptive and Perfective Maintenance

**Due:** End of Week 8  
**Goal:** Improve compatibility and user experience / performance.  
**Report date:** 30 Nov 2026  
**Branch / PR:** `farouk` → `master`, PR #3 (PR #2 carried the implementation code)

This milestone covers **all eight** Adaptive and Perfective requests completed during the Milestone 2 cycle: four adaptive (MR-02, MR-08, MR-20, MR-24) and four perfective (MR-01, MR-03, MR-05, MR-21). No new feature code was needed for the deliverables; the changes were already implemented, merged and verified in the repository. This report classifies them, records the documented user need and impact, and links the evidence.

---

## 1. Adaptive changes (4)

### A1 — Responsive mobile navigation (MR-02)

| | |
|---|---|
| **Maintenance type** | Adaptive — responsive interface |
| **Documented user need** | Milestone 2 finding: `components.js` hid the navbar links below 768 px with no replacement, so phone users could not reach Home / Browse / About Us. |
| **Change** | `frontend/src/components/components.js` adds a `#mobile-nav-toggle` button and `#mobile-nav-menu` with `bindMobileNav()`; `frontend/src/pages/login.js` was also adjusted to stop horizontal overflow on narrow screens. |
| **Impact** | All primary navigation is reachable on a 390 px-wide phone; the menu opens with `aria-expanded="true"` and the page has **no horizontal overflow**. |
| **Evidence** | `evidence/M4-adaptive-mobile-nav.png` — 390×844 viewport with the mobile menu open. |
| **Commits** | `206486a`, `353cab8`; merged into `farouk` in `85b533f`. |

![Mobile navigation at 390×844 with the menu open](evidence/M4-adaptive-mobile-nav.png)

### A2 — Environment-compatible API base URL (MR-20)

| | |
|---|---|
| **Maintenance type** | Adaptive — supported browser/environment compatibility |
| **Documented user need** | `api/auth.js` fixed every request to `http://localhost:8080/api/v1`, which breaks when the frontend is served from the unified Spring Boot JAR or from a Vite dev server on another port. |
| **Change** | `frontend/src/api/auth.js` now uses a relative `/api/v1` base and an optional `VITE_API_URL` override; `frontend/vite.config.js` proxies `/api` to the backend port from `PORT`. |
| **Impact** | The same frontend build works in development (Vite + proxy) and in production (single JAR). The live evidence run used Vite on 5173 proxying to the backend on 8081 with no code changes. |
| **Evidence** | `evidence/M4-MR-20-network.txt` — captured API calls all use the relative `/api/v1` base on the page origin; `npm run build` succeeds. |
| **Commit** | `4d951e9`; merged into `farouk` in `02e42f5`. |

### A3 — Production profile and externalised configuration (MR-08)

| | |
|---|---|
| **Maintenance type** | Adaptive — supported environment compatibility |
| **Documented user need** | `application.properties` fell back to `postgres/password`, left SQL logging on and had no production profile, so deploying to a real environment was unsafe and environment-specific. |
| **Change** | New `application-prod.properties`: no default DB credentials, SQL logging off, `ddl-auto=validate`, CORS origin from `CORS_ALLOWED_ORIGINS`; JWT key from `JWT_SECRET`. |
| **Impact** | Production starts only when external configuration is supplied; logs stay quiet; the schema is validated instead of silently mutated. Verified live with a PostgreSQL 16 backend driven entirely by environment variables. |
| **Evidence** | `evidence/M4-MR-08-production-profile.txt` — profile properties plus `ProductionProfileTest` result (2/2 PASS). |
| **Commits** | `17306ff`, `dbecdb2`; merged into `farouk` in `878c326`. |

### A4 — Flyway migration for enum CHECK constraints (MR-24)

| | |
|---|---|
| **Maintenance type** | Adaptive — database/environment compatibility |
| **Documented user need** | Hibernate adds narrow string-enum CHECK constraints and `ddl-auto=update` never widens them, so an existing database would reject the new `CANCELLED` order status and `WAITLIST` notification type. |
| **Change** | `V1__widen_enum_check_constraints.sql` drops only narrow Hibernate constraints and adds correct ones; `V2__create_waiting_list_entries.sql` creates the waiting-list table; `EnumCheckConstraintRunner` applies V1 after Hibernate creates tables on a fresh DB. |
| **Impact** | Both new enum values are accepted on an existing database and on a fresh one; the migration is idempotent. |
| **Evidence** | `evidence/M4-MR-24-postgres.txt` — run against PostgreSQL 16 with baseline tables; constraints widened, `waiting_list_entries` created, re-run without error. |
| **Commit** | `290d171`; merged into `farouk` in `02e42f5`. |

---

## 2. Perfective improvements (4)

### P1 — Waiting list for out-of-stock products (MR-21)

| | |
|---|---|
| **Maintenance type** | Perfective — new capability (High / P2 in the Milestone 2 log) |
| **Documented user need** | The cart answered "Out of stock" with HTTP 404 and the customer had no way to be told when stock returned. Milestone 2 section 6 defines AC-1…AC-12 for a waiting list. |
| **Change** | `WaitingListEntry` entity + repository + service + REST controller (`/api/v1/waitlist`), `WAITLIST` notification type, a `Notify me` / `On waiting list` UI on cards, list rows, the detail drawer and the product page. |
| **Impact** | A customer can join once, leave, see only their own entries, and receives exactly one notification when stock returns from zero (including stock restored by a cancelled unpaid order). An admin can read a per-product count. |
| **Evidence** | `evidence/M4-perfective-waiting-list.png`, `M4-perfective-notification-toast.png`; 30/30 live API checks; 11 automated waiting-list tests. |
| **Commits** | `9d4c199` (backend), `e87b562` (UI + migration). |

![Sold-out product with Notify me](evidence/M4-perfective-waiting-list.png)

![Waiting-list restock notification toast](evidence/M4-perfective-notification-toast.png)

### P2 — Real top reviews on the homepage (MR-01)

| | |
|---|---|
| **Maintenance type** | Perfective — clearer, trustworthy product information |
| **Documented user need** | The homepage rendered four invented fixed quotes (`data.js` 102–128), so shoppers could not see real customer feedback. |
| **Change** | `home.js` loads real reviews from `GET /api/v1/reviews/top` and renders them as escaped plain text. |
| **Impact** | Homepage social proof is backed by actual stored reviews and is safe against injected HTML. |
| **Evidence** | `evidence/M4-MR-01-real-top-reviews.png` — a real review rendered on the homepage in the live run. |
| **Commit** | `ed72ff6`, merged into `master` and then `farouk`. |

![Real top review rendered on the homepage](evidence/M4-MR-01-real-top-reviews.png)

### P3 — Top reviews endpoint (MR-05)

| | |
|---|---|
| **Maintenance type** | Perfective — capability supporting P2 |
| **Documented user need** | `ReviewController` had no top-reviews route, so the frontend had no API for real social proof. |
| **Change** | Public `GET /api/v1/reviews/top?limit=n` returning the highest-rated reviews. |
| **Impact** | The homepage can display genuine reviews without authentication; the endpoint is documented in Swagger. |
| **Evidence** | `evidence/M4-MR-05-swagger-top-reviews.png` — the endpoint listed under the Review tag; `ReviewTopReviewsTest` (2 tests) passes. |
| **Commit** | `043dd32`, merged into `master` in `bff9e15`. |

![Swagger listing the top reviews endpoint](evidence/M4-MR-05-swagger-top-reviews.png)

### P4 — Cart drawer on the product page (MR-03)

| | |
|---|---|
| **Maintenance type** | Perfective — navigation / user experience |
| **Documented user need** | `product.js` added to the cart but offered no way to view it without leaving the page. |
| **Change** | Shared cart drawer reused on the product page, with guest actions redirected to login. |
| **Impact** | Fewer navigation steps between browsing and checkout. |
| **Evidence** | `evidence/M4-MR-03-cart-drawer.png` — drawer opened over the product page in the live run. |
| **Commits** | `0a63525`, `c2528dd`; merged in `ab48a63` / `85b533f`. |

![Cart drawer opened from the product page](evidence/M4-MR-03-cart-drawer.png)

---

## 3. Rationale and impact summary

| ID | MR | Type | Change | User need addressed | Measured / observed impact |
|---|---|---|---|---|---|
| A1 | MR-02 | Adaptive | Mobile navigation | Links hidden below 768 px | Menu verified open at 390×844; zero horizontal overflow |
| A2 | MR-20 | Adaptive | Configurable API base | Hard-coded localhost broke other environments | Dev (5173) → backend (8081) live run; production build succeeds |
| A3 | MR-08 | Adaptive | Production profile | Unsafe DB defaults and noisy SQL logs | External config required; 2/2 profile tests pass |
| A4 | MR-24 | Adaptive | Flyway enum migration | New enum values rejected by existing DB | Constraints widened on PostgreSQL 16; idempotent |
| P1 | MR-21 | Perfective | Waiting list | No path for out-of-stock customers | 30/30 live checks; 11 tests; exactly one notice per waiter |
| P2 | MR-01 | Perfective | Real top reviews | Invented testimonials | Real escaped review rendered on homepage |
| P3 | MR-05 | Perfective | Reviews API | No top-reviews route | Public endpoint visible in Swagger; 2 tests pass |
| P4 | MR-03 | Perfective | Cart drawer | Extra navigation to view cart | Drawer verified over the product page |

---

## 4. Functional and regression test evidence

### Auth / withdrawal smoke test (live backend, 30 Nov 2026)

"Withdrawal" is interpreted as customer account withdrawal/deletion (`DELETE /users/{id}`).

| Workflow | Expected | Actual | Result |
|---|---|---|---|
| Admin login | 200 | 200 | PASS |
| Registration | 201 | 201 | PASS |
| Login after registration | 200 | 200 | PASS |
| Catalog browse still works | 200 | 200 | PASS |
| Withdrawal / account deletion | 204 | 204 | PASS |
| Login after withdrawal | 401 | 401 | PASS |

Raw output: `evidence/M4-auth-regression.txt`.

### Other verification

| Check | Result |
|---|---|
| `./mvnw test` (backend) | **83 tests, 0 failures, 0 errors** |
| `npm ci && npm run build` (frontend) | Build succeeds; JS 153.60 kB (31.82 kB gzip), CSS 82.30 kB (12.83 kB gzip) |
| `ProductionProfileTest` | 2/2 PASS |
| Flyway V1 + V2 on PostgreSQL 16 | Enum CHECK constraints widened; `waiting_list_entries` created; re-run idempotent |
| Waiting-list end-to-end (TC-15…TC-24) | **30/30 API checks PASS**, plus browser walkthrough |
| Screenshots / logs | `docs/evidence/M4-*` (6 images, 4 text logs) |

---

## 5. Documentation and maintenance log

- This report: `docs/Milestone_4_Adaptive_Perfective.md` (PDF: same name with `.pdf`)
- Running log: `docs/Maintenance_Log.md`
- Screenshots and logs: `docs/evidence/`
- README links added under "Maintenance milestones".

---

## 6. Repository evidence

- Branch: `farouk`, commit `b4dcc21` at PDF generation (latest doc commit).
- PR #2 (implementation code): https://github.com/AhmedLouay-coder21/Reco-Maintenance/pull/2 — merged into `master`.
- PR #3 (this report and evidence): https://github.com/AhmedLouay-coder21/Reco-Maintenance/pull/3 — open, mergeable.
- No new feature code was introduced for this report; it documents and evidences the already-merged adaptive and perfective work.
