# Milestone 4 — Adaptive and Perfective Maintenance

**Due:** End of Week 8  
**Goal:** Improve compatibility and user experience / performance.  
**Report date:** 30 Nov 2026  
**Branch / PR:** `farouk` → `master`, PR #2

This milestone reuses the changes completed during the Milestone 2 corrective-maintenance cycle and classifies the adaptive and perfective ones against the Milestone 4 requirements. No new feature code was needed for the milestone deliverables; the work below was already implemented, merged and verified in the repository.

---

## 1. Adaptive changes

### A1 — Responsive mobile navigation (MR-02)

| | |
|---|---|
| **Maintenance type** | Adaptive — responsive interface |
| **Documented user need** | Milestone 2 finding: `components.js` hid the navbar links below 768 px with no replacement, so phone users could not reach Home / Browse / About Us. |
| **Change** | `frontend/src/components/components.js` adds a `#mobile-nav-toggle` button and `#mobile-nav-menu` with `bindMobileNav()`; `frontend/src/pages/login.js` was also adjusted to stop horizontal overflow on narrow screens. |
| **Impact** | All primary navigation is reachable on a 390 px-wide phone; the menu opens with `aria-expanded="true"` and the page has **no horizontal overflow**. |
| **Evidence** | `evidence/M4-adaptive-mobile-nav.png` — 390×844 viewport with the mobile menu open. |

![Mobile navigation at 390×844 with the menu open](evidence/M4-adaptive-mobile-nav.png)
| **Commits** | `206486a`, `353cab8`; merged into `farouk` in `85b533f`. |

### A2 — Environment-compatible API base URL (MR-20)

| | |
|---|---|
| **Maintenance type** | Adaptive — supported browser/environment compatibility |
| **Documented user need** | `api/auth.js` fixed every request to `http://localhost:8080/api/v1`, which breaks when the frontend is served from the unified Spring Boot JAR or from a Vite dev server on another port. |
| **Change** | `frontend/src/api/auth.js` now uses a relative `/api/v1` base and an optional `VITE_API_URL` override; `frontend/vite.config.js` proxies `/api` to the backend port from `PORT`. |
| **Impact** | The same frontend build works in development (Vite + proxy) and in production (single JAR). The live evidence run used Vite on 5173 proxying to the backend on 8081 with no code changes. |
| **Evidence** | Successful live run and screenshots on 5173 → 8081; successful `npm run build`. |
| **Commit** | `4d951e9`; merged into `farouk` in `02e42f5`. |

---

## 2. Perfective improvements

### P1 — Waiting list for out-of-stock products (MR-21)

| | |
|---|---|
| **Maintenance type** | Perfective — new capability (High / P2 in the Milestone 2 log) |
| **Documented user need** | The cart answered "Out of stock" with HTTP 404 and the customer had no way to be told when stock returned. Milestone 2 section 6 defines AC-1…AC-12 for a waiting list. |
| **Change** | `WaitingListEntry` entity + repository + service + REST controller (`/api/v1/waitlist`), `WAITLIST` notification type, a `Notify me` / `On waiting list` UI on cards, list rows, the detail drawer and the product page, and Flyway V1/V2 schema support. |
| **Impact** | A customer can join once, leave, see only their own entries, and receives exactly one notification when stock returns from zero (including stock restored by a cancelled unpaid order). An admin can read a per-product count. |
| **Evidence** | `evidence/M4-perfective-waiting-list.png`, `evidence/M4-perfective-notification-toast.png`; 30/30 live API checks; 11 automated waiting-list tests. |

![Sold-out product with Notify me](evidence/M4-perfective-waiting-list.png)

![Waiting-list restock notification toast](evidence/M4-perfective-notification-toast.png)
| **Commits** | `9d4c199` (backend), `e87b562` (UI + migration). |

### P2 — Real top reviews instead of invented testimonials (MR-01 / MR-05)

| | |
|---|---|
| **Maintenance type** | Perfective — clearer, trustworthy product information |
| **Documented user need** | The homepage rendered four invented fixed quotes (`data.js` 102–128), so shoppers could not see real customer feedback. |
| **Change** | New public `GET /api/v1/reviews/top` endpoint and `home.js` rendering of real reviews as escaped plain text. |
| **Impact** | Homepage social proof is now backed by actual stored reviews and is safe against injected HTML. |
| **Evidence** | `ReviewTopReviewsTest` (2 tests) plus the live catalog/review rendering in the E2E run. |
| **Commits** | MR-05 in `043dd32`; MR-01 in `ed72ff6`, both merged into `master` and then `farouk`. |

### P3 — Cart drawer on the product page (MR-03)

| | |
|---|---|
| **Maintenance type** | Perfective — navigation / user experience |
| **Documented user need** | `product.js` added to the cart but offered no way to view it without leaving the page. |
| **Change** | Shared cart drawer reused on the product page, with guest actions redirected to login. |
| **Impact** | Fewer navigation steps between browsing and checkout. |
| **Evidence** | Frontend production build and live navigation checks in `farouk`. |
| **Commits** | `0a63525`, `c2528dd`; merged in `ab48a63` / `85b533f`. |

---

## 3. Rationale and impact summary

| ID | Type | Change | User need addressed | Measured / observed impact |
|---|---|---|---|---|
| A1 | Adaptive | Mobile navigation | Links hidden below 768 px | Menu verified open at 390×844; zero horizontal overflow |
| A2 | Adaptive | Configurable API base | Hard-coded localhost broke other environments | Dev (5173) → backend (8081) live run; production build succeeds |
| P1 | Perfective | Waiting list | No path for out-of-stock customers | 30/30 live checks; 11 automated tests; exactly one notice per waiter |
| P2 | Perfective | Real top reviews | Invented testimonials | 2 endpoint tests; real escaped text rendered |
| P3 | Perfective | Cart drawer | Extra navigation to view cart | Shared drawer verified in build and manual walkthrough |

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
| Flyway V1 + V2 on PostgreSQL 16 with baseline tables | Enum CHECK constraints widened to `CANCELLED` / `WAITLIST`; `waiting_list_entries` created; re-run idempotent |
| Waiting-list end-to-end (TC-15…TC-24) | **30/30 API checks PASS**, plus browser walkthrough: join, joined state, guest redirect, restock toast |
| Screenshots | `docs/evidence/M4-adaptive-mobile-nav.png`, `M4-perfective-waiting-list.png`, `M4-perfective-notification-toast.png` |

---

## 5. Documentation and maintenance log

- This report: `docs/Milestone_4_Adaptive_Perfective.md`
- Running log: `docs/Maintenance_Log.md`
- Screenshots: `docs/evidence/`
- README links added under "Maintenance milestones".

---

## 6. Repository evidence

- Branch: `farouk`, commit `e87b562` (`origin/farouk` in sync).
- Pull request: https://github.com/AhmedLouay-coder21/Reco-Maintenance/pull/2 (`master` ← `farouk`, mergeable, 23 commits / 81 files).
- No code changes were introduced for this report; it documents and evidences the already-merged adaptive and perfective work.
