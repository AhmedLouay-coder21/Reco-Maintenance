# RECO Maintenance Log

This log records corrective, adaptive, perfective and preventive changes carried through Milestones 2–4. Statuses reflect the merged code on `farouk` / PR #2, not the older "Open/Planned" column in the Milestone 2 assessment document.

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
| MR-26 (CR-02) | 5 | Perfective | Discount/coupon codes with order price breakdown, atomic redemption, Flyway V3 | Bahaa El Deen Mohammed | Done | `DiscountServiceTest`, `DiscountOrderIntegrationTest`, `DiscountConcurrencyIntegrationTest`, `CR-02-*` evidence |

## Milestone 4 summary

- **Adaptive (4):** MR-02 (mobile navigation), MR-08 (production profile), MR-20 (configurable API base URL), MR-24 (Flyway enum migration).
- **Perfective (4):** MR-01 (real top reviews on homepage), MR-03 (cart drawer), MR-05 (top reviews endpoint), MR-21 (waiting list).
- **Regression:** registration 201, login 200, withdrawal 204, login-after-withdrawal 401, catalog 200 — all PASS in the live run on 30 Nov 2026.
- **Full report:** `docs/Milestone_4_Adaptive_Perfective.md`
