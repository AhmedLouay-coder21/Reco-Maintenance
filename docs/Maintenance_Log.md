# RECO Maintenance Log

This log records corrective, adaptive, perfective and preventive changes carried through Milestones 2–4, plus the change requests for the next cycle. Statuses reflect the merged code on `farouk` / PR #2, not the older "Open/Planned" column in the Milestone 2 assessment document; CR-03 is marked Done because its implementation is on `farouk`, while CR-01 and CR-02 remain Planned.

## Log

| ID | Milestone | Type | Change | Owner (Milestone 2 plan) | Status | Evidence |
|---|---|---|---|---|---|---|
| MR-01 | 2 / 4 | Perfective | Replace invented homepage testimonials with real, escaped top reviews | Ahmad Louay | Done | `/api/v1/reviews/top`, `home.js`, `ReviewTopReviewsTest` |
| MR-02 | 2 / 4 | Adaptive | Responsive mobile navigation and narrow-screen layout | Yussuf Hassan | Done | `M4-adaptive-mobile-nav.png`, `components.js` |
| MR-03 | 2 / 4 | Perfective | Cart drawer on the product page | Yussuf Hassan | Done | `product.js`, `products.js`, build + walkthrough |
| MR-05 | 2 / 4 | Perfective | Top reviews endpoint | Abdelrahman Hany Farouk | Done | `ReviewController`, `ReviewTopReviewsTest` |
| MR-06 | 2 | Corrective (security) | Restrict CORS to a configured origin | Abdelrahman Hany Farouk | Done | `CorsConfigTest`, `MR-06-before/after.png` |
| MR-08 | 2 / 4 | Adaptive | Production profile with env-only DB/JWT/CORS settings | Ahmed Nasser | Done | `ProductionProfileTest`, `M4-MR-08-production-profile.txt` |
| MR-09 | 2 | Corrective (security) | Escape API data in frontend templates | Yussuf Hassan / Ahmad Louay | Done | `utils/html.js`, `utils/escape.js`, build |
| MR-11 | 2 | Preventive | Swagger tags and operation summaries | Abdelrahman Hany Farouk | Done | All 11 controllers annotated |
| MR-12 | 2 | Corrective | Complete order only after payment; cancel unpaid after 30 minutes | Bahaa El Deen Mohammed | Done | `OrderLifecycleTest` |
| MR-13 | 2 | Corrective | Allow payment retry, keep cart until success | Bahaa / Yussuf | Done | `PaymentRetryTest` |
| MR-14 | 2 | Corrective | Restore stock atomically on cancel/delete/expiry | Ahmed Nasser | Done | `OrderServiceConcurrencyIntegrationTest` |
| MR-15 | 2 | Corrective (security) | Profile/recommendation ownership checks | Abdelrahman Hany Farouk | Done | `ProfileAccessTest`, `MR-15-before/after.png` |
| MR-17 | 2 | Corrective | Count each cart add once | Ahmed Nasser | Done | `RecommendationServiceTest` |
| MR-18 | 2 | Corrective | 400 for cart stock errors | Bahaa El Deen Mohammed | Done | `CartStockTest` |
| MR-19 | 2 | Corrective (security) | JWT secret from `JWT_SECRET`, rotate exposed key | Ahmed Nasser | Done | `JwtServiceTest`, `application.properties` |
| MR-20 | 2 / 4 | Adaptive | Configurable API base URL (`VITE_API_URL`, relative `/api/v1`) | Ahmad Louay | Done | `auth.js`, `vite.config.js`, live 5173→8081 run |
| MR-21 | 2 / 4 | Perfective | Waiting list: API, notifications, UI, Flyway V1/V2 | Abdelrahman / Yussuf | Done | `WaitingListTest` (11), 30/30 live E2E checks, `M4-perfective-*.png` |
| MR-22 | 2 | Preventive | Automated H2 tests for order/payment/cart/access control | Bahaa El Deen Mohammed | Done | 83/83 backend tests pass |
| MR-24 | 2 / 4 | Adaptive | Flyway migration widening enum CHECK constraints | Ahmad Louay | Done | `M4-MR-24-postgres.txt`, PostgreSQL 16 verification |
| CR-01 (→ MR-25) | 5 (planned) | Perfective | Customer self-service order cancellation | To be assigned | Planned | [Change request CR-01](Change_Requests.md#1-cr-01--customer-self-service-order-cancellation) |
| CR-02 (→ MR-26) | 5 (planned) | Perfective | Discount / coupon codes | To be assigned | Planned | [Change request CR-02](Change_Requests.md#2-cr-02--discount--coupon-codes) |
| CR-03 (→ MR-27) | 5 | Perfective / Adaptive | AI shopping assistant chat with confirmed actions | — | Done (06 Dec 2026) | `ChatAssistantTest` (6 tests), Flyway V3, `/api/v1/chat/*`, `components/chat.js` |

## Change requests (next cycle)

Three new change requests were formalized on 06 Dec 2026. **CR-03 is implemented on `farouk`**; CR-01 and CR-02 remain planned and will receive their MR numbers when merged.

### CR-03 implementation summary

- Backend: `com.Reco.backend.chat` — provider strategy (deterministic mock by default, optional OpenAI-compatible HTTP provider), a fixed tool allow-list delegating to `CartService`, `OrderService`, `WaitingListService` and the catalogue, and a pending-action service with single-use confirmation keys and an audit table.
- API: `POST /api/v1/chat/messages`, `GET/DELETE /api/v1/chat/sessions/{id}`, `POST /api/v1/chat/actions/{id}/confirm`, `DELETE /api/v1/chat/actions/{id}`. All customer-only.
- Frontend: floating "Ask RECO" widget with escaped replies, grounded source links, and Confirm/Cancel action cards.
- Database: Flyway `V3__create_chat_tables.sql` (guarded, idempotent).
- Config: `app.chat.*` properties; the provider key stays server-side; `RECO_CHAT_ACTIONS_ENABLED=false` disables every write tool. Default real provider is **Google Gemini** via its OpenAI-compatible endpoint (`gemini-3.5-flash-lite`, free tier) — chosen over Groq (free cap reportedly dropping to 100 requests/day from 14 Dec 2026) and OpenRouter (50 requests/day on `:free`, or 1,000/day only after a one-time $10 purchase). The mock provider stays the default for tests.
- Verification: `./mvnw test` — **89 tests, 0 failures, 0 errors** (83 baseline + 6 chat tests); `npm run build` succeeds.
- Live verification with Gemini (`gemini-3.5-flash-lite`): grounded reply, injection ignored, `get_my_orders` tool, graceful `FAILED` on empty-cart confirm, and a complete add-to-cart → confirm → order flow (cart 2 items / 50.00, order #1 `PENDING`). Key supplied via env var only; nothing committed.

| ID | Change | Type | Priority | Depends on | AC / TC range |
|---|---|---|---|---|---|
| CR-01 | Customer cancellation of a `PENDING` order with stock release and correct notification | Perfective | P1 | MR-12/13/14/21; coordinates with CR-02 for coupon release | AC-CR01-1…11 / TC-CR01-1…10 |
| CR-02 | Admin-managed percentage and fixed discount codes with order price breakdown | Perfective | P1 | MR-13/14/24; couples to CR-01 | AC-CR02-1…14 / TC-CR02-1…14 |
| CR-03 | Authenticated AI shopping assistant grounded in catalogue data, with confirmed cart/order/cancel/waitlist actions | Perfective + Adaptive | P2 | MR-06/08/09/15/21; CR-01 and CR-02 for order/coupon actions | AC-CR03-1…30 / TC-CR03-1…30 |

Recommended sequence: **CR-02 → CR-01 → CR-03**, followed by a full regression pass. Full design, acceptance criteria, risk analysis, test plan and open decisions: [docs/Change_Requests.md](Change_Requests.md).

## Milestone 4 summary

- **Adaptive (4):** MR-02 (mobile navigation), MR-08 (production profile), MR-20 (configurable API base URL), MR-24 (Flyway enum migration).
- **Perfective (4):** MR-01 (real top reviews on homepage), MR-03 (cart drawer), MR-05 (top reviews endpoint), MR-21 (waiting list).
- **Regression:** registration 201, login 200, withdrawal 204, login-after-withdrawal 401, catalog 200 — all PASS in the live run on 30 Nov 2026.
- **Full report:** `docs/Milestone_4_Adaptive_Perfective.md`
