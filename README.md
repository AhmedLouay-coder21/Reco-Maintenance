# RECO

RECO is an immersive, high-performance e-commerce platform featuring a custom-built Hybrid Recommendation Engine. Designed for modern web experiences, RECO offers a seamless, otherworldly shopping interface backed by a robust, scalable Spring Boot architecture.

## Key Features

### Core E-Commerce Experience
* **Immersive UI:** A visually stunning frontend built with Vanilla JS, Tailwind CSS v4, and Vite.
* **Dynamic Cart System:** Real-time, slide-out shopping cart with instant calculations and state management.
* **Secure Authentication:** Stateless JWT-based access with role-based authorization (Customer vs. Admin).
* **Catalog & Filtering:** Interactive product grid with categorical filtering (Ritual, Form, Signal) and dynamic sorting.
* **Integrated Checkout:** Seamless, self-contained checkout flow with simulated payment processing.

### Hybrid Recommendation Engine
RECO goes beyond standard e-commerce by dynamically predicting user preferences using a multi-layer algorithm:
* **Cold Start Strategy:** Dynamically calculates a *Popularity Score* (factoring in reviews, clicks, and cart adds) to serve trending items to new users.
* **Content-Based Filtering:** Recommends products physically or categorically similar to those the user has recently viewed or highly rated.
* **Collaborative Filtering:** Identifies behavioral clusters and recommends products based on what similar users are buying.
* **Hybrid Merge Algorithm:** Blends Content-Based (60%) and Collaborative (40%) scores into a final, highly-tuned ranking for active users.
* **Smart Caching:** Recommendations are cached via an expiration strategy to guarantee instant dashboard load times.
* **Frequently Bought Together:** Leverages historical order data to cross-sell items on product detail pages.

---

## Tech Stack

**Backend:**
* Java 17+
* Spring Boot (WebMVC, Data JPA, Security)
* PostgreSQL (Relational Database)


* JJWT (JSON Web Token Authentication)

**Frontend:**
* HTML5 & CSS3
* Vanilla JavaScript (ES6 Modules)
* Tailwind CSS v4
* Vite (Build Tool & Dev Server)

---

## Getting Started

### Prerequisites
* **Java 17+**
* **Node.js 18+**
* **PostgreSQL**

### 1. Database Setup
Create a local PostgreSQL database named `reco_db`.
```sql
CREATE DATABASE reco_db;
```
*(If your local Postgres uses a different username/password than the default `postgres`/`password`, update `backend/src/main/resources/application.properties`)*

### 2. Backend Setup
Set the required JWT signing secret (Base64-encoded 256-bit+ key) and optional initial admin password:
```bash
export JWT_SECRET=$(openssl rand -base64 32)
export ADMIN_PASSWORD="your-strong-admin-password"
```
> **Security note:** Never commit `JWT_SECRET` or `ADMIN_PASSWORD`. Rotating `JWT_SECRET` immediately invalidates all previously issued JWT access tokens, requiring users to log in again.

Navigate to the backend directory and run the Spring Boot application using the Maven wrapper:
```bash
cd backend
./mvnw spring-boot:run        # Linux/macOS
mvnw.cmd spring-boot:run      # Windows
```
The backend will start on `http://localhost:8080`.
*API Documentation (Swagger UI) is automatically generated and available at `http://localhost:8080/swagger-ui/index.html`.*

### 3. Frontend Setup
In a new terminal window, navigate to the frontend directory:
```bash
cd frontend
npm install
npm run dev
```
The frontend will start on `http://localhost:5173`. Open this URL in your browser to experience RECO.

The frontend calls `/api/v1` on its own origin; Vite proxies those requests to the backend on `localhost:8080`, or on the port set in `PORT`. If the backend is on another host, set `VITE_API_URL` before starting the dev server. Both a full base URL and a bare origin are accepted:
```bash
VITE_API_URL=http://localhost:8080/api/v1 npm run dev
```

### Alternative: Unified JAR (Production)
Instead of running two servers, you can build everything into a single JAR:
```bash
./mvnw clean package -DskipTests        # Linux/macOS
mvnw.cmd clean package -DskipTests      # Windows
java -jar backend/target/*.jar --spring.profiles.active=prod
```
When running with the `prod` profile (`application-prod.properties`), SQL logging is disabled and `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and `CORS_ALLOWED_ORIGINS` must be supplied via environment variables (no fallback credentials are used).
The application will be available at `http://localhost:8080` with both the frontend and API served from the same port. No separate frontend server needed.

## Project Structure

```text
├── backend/
│   ├── src/main/java/com/Reco/backend/
│   │   ├── config/          # Security, JWT, CORS
│   │   ├── controller/      # REST endpoints
│   │   ├── service/         # Business logic
│   │   ├── repository/      # Data access
│   │   ├── model/           # JPA entities
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── recommendation/  # Strategy pattern engine
│   │   └── exception/       # Error handling
│   ├── src/main/resources/
│   │   └── application.properties
│   └── pom.xml
└── frontend/
    ├── src/
    │   ├── pages/           # Page components
    │   ├── api/             # API client
    │   ├── components/      # Ready reuseable UI components
    │   ├── data/            # Dummy data
    │   ├── assets/          # Website assets
    │   └── utils/           # Helpers
    │ 
    ├── index.html
    └── package.json
```

---

## Architecture

RECO is designed as a decoupled full-stack system:
* **Frontend:** A lightweight, highly optimized Single Page Application (SPA) driven by Vanilla JS routing, dynamic DOM injection, and `IntersectionObserver` for scroll-reveal animations.
* **Backend:** A standard Layered Spring Boot REST API (Controller → Service → Repository).
* **Database:** PostgreSQL.

### Key Backend Modules:
1. **Security & Auth:** Custom JWT implementation with Access tokens and role-based authorization.
2. **Category & Stock:** Real-time stock control and product lifecycle management.
3. **Order Processing:** Cart lifecycle, order persistence, and mock payment gateway routing.
4. **Recommendation Engine:** Interaction tracking (clicks, adds) and multi-strategy algorithmic product suggestions.
---

## Maintenance milestones

- [Milestone 4: Adaptive and Perfective Maintenance](docs/Milestone_4_Adaptive_Perfective.md)
- [Change requests CR-01 … CR-03 (cancel order, discount, AI chat with actions)](docs/Change_Requests.md) — CR-03 implemented, CR-01/CR-02 planned
- [Maintenance log (MR-01 … MR-24, planned CR-01 … CR-03)](docs/Maintenance_Log.md)
- Screenshots and evidence: `docs/evidence/`
