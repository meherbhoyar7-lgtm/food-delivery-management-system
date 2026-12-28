# Food Delivery Order Management System

An object-oriented, layered Spring Boot + MongoDB Atlas backend paired with from-scratch Java Data Structures & Algorithms (DSA), stateless JWT security, and OpenAPI documentation.

## Technology Stack

- **Backend**: Java 21 target, Spring Boot 3.5.7, Maven Wrapper (`./mvnw`)
- **Database**: MongoDB Atlas (`food_delivery_db`, Spring Data MongoDB)
- **Security**: Spring Security 6, Stateless JWT (`jjwt` 0.12.6), BCrypt
- **API Docs**: SpringDoc OpenAPI / Swagger UI (`/swagger-ui.html`, `/v3/api-docs`)
- **Testing**: JUnit 5, Mockito, `MockMvc`, Spring Security Test

---

## Implemented Phases

### Phase 1 — Backend Foundation & MongoDB Atlas Health
- Layered package architecture (`controller`, `service`, `repository`, `domain`, `dsa`, `dto`, `exception`, `security`, `config`, `util`).
- `GET /api/health`: Executes a live `{ ping: 1 }` database command against MongoDB Atlas and reports database status and ping latency (`200 OK` / `503 Service Unavailable`).
- Swagger UI & OpenAPI specification configured with no hardcoded credentials.

### Phase 2 — Authentication & User Management
- `User` MongoDB document (`users` collection) with unique lowercase email index, BCrypt-hashed passwords, `Role` enum (`CUSTOMER`, `RESTAURANT`, `DELIVERY_PARTNER`, `ADMIN`), and audit timestamps.
- `POST /api/auth/register`: Validates input, rejects duplicate emails (`409`), hashes password with BCrypt, forces `CUSTOMER` role, and issues a signed JWT.
- `POST /api/auth/login`: Authenticates via Spring Security `AuthenticationManager`, rejects inactive accounts (`403`) and invalid credentials (`401`).
- `GET /api/users/me`: Returns authenticated user profile without exposing password hashes.
- Stateless JWT filter + role-based route boundaries (`/api/customer/**`, `/api/restaurant/**`, `/api/delivery/**`, `/api/admin/**`).

### Phase 3 — Restaurant, Menu, Food Item Management, Search & Custom DSA
- **Domain Models**: `Restaurant` (`restaurants`), `Menu` (`menus`), and `FoodItem` (`food_items` with `Decimal128` prices and indexed query fields).
- **Ownership & Validation**: Restaurant owners (`ROLE_RESTAURANT`) can only manage resources they own (`ownerId` always derived from the authenticated JWT principal). Invalid MongoDB `ObjectId` formats return clean `400 Bad Request` responses.
- **Custom DSA Foundation (`com.fooddelivery.dsa`)**:
  - `CustomHashMap<K, V>`: Array of linked collision buckets, bit-spread hashing, load-factor resizing.
  - `Trie<T>`: Prefix tree built on `CustomHashMap` supporting case-insensitive exact search, tokenized multi-word prefix search, deduplication, and branch pruning on removal.

---

## Phase 3 API Endpoints

### Health & Authentication
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Live MongoDB Atlas `{ ping: 1 }` health check |
| `POST` | `/api/auth/register` | Public | Register a new `CUSTOMER` account |
| `POST` | `/api/auth/login` | Public | Authenticate credentials and issue JWT |
| `GET` | `/api/users/me` | Authenticated | Fetch current authenticated user profile |

### Restaurants
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/restaurant/restaurants` | `RESTAURANT` | Create restaurant (owner derived from JWT) |
| `GET` | `/api/restaurant/restaurants/my` | `RESTAURANT` | List paginated restaurants owned by caller |
| `PUT` | `/api/restaurant/restaurants/{id}` | `RESTAURANT` (owner) | Update owned restaurant profile |
| `PATCH` | `/api/restaurant/restaurants/{id}/status` | `RESTAURANT` (owner) | Toggle `acceptingOrders` flag |
| `DELETE` | `/api/restaurant/restaurants/{id}` | `RESTAURANT` (owner) | Soft-deactivate restaurant, menus, and item availability |
| `GET` | `/api/restaurants/{id}` | Public | View active restaurant details |
| `GET` | `/api/restaurants/search?keyword=` | Public | Paginated search across name, description, cuisines |

### Menus
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/restaurant/restaurants/{restaurantId}/menus` | `RESTAURANT` (owner) | Create menu for an owned restaurant |
| `GET` | `/api/restaurants/{restaurantId}/menus` | Public | List active menus for an active restaurant |
| `PUT` | `/api/restaurant/menus/{menuId}` | `RESTAURANT` (owner) | Update an owned menu |
| `DELETE` | `/api/restaurant/menus/{menuId}` | `RESTAURANT` (owner) | Deactivate an owned menu and disable its items |

### Food Items, Search & Filtering
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/restaurant/menus/{menuId}/items` | `RESTAURANT` (owner) | Add food item to an owned menu |
| `GET` | `/api/restaurants/{restaurantId}/items` | Public | Paginated list of items in active menus |
| `GET` | `/api/food-items/{id}` | Public | View food item details |
| `PUT` | `/api/restaurant/food-items/{id}` | `RESTAURANT` (owner) | Update an owned food item |
| `PATCH` | `/api/restaurant/food-items/{id}/availability` | `RESTAURANT` (owner) | Toggle food item availability |
| `DELETE` | `/api/restaurant/food-items/{id}` | `RESTAURANT` (owner) | Delete an owned food item |
| `GET` | `/api/food-items/search?keyword=` | Public | Paginated search across name, description, category |
| `GET` | `/api/food-items/filter?category=&vegetarian=&minPrice=&maxPrice=` | Public | Paginated multi-criteria food filtering |

---

## Configuration & Running Locally

Spring Boot does **not** automatically load `.env` files. Export the required environment variables in your terminal before starting the backend (see [`backend/.env.example`](backend/.env.example) and [`docs/MONGODB_ATLAS_SETUP.md`](docs/MONGODB_ATLAS_SETUP.md)):

```bash
export MONGODB_URI='mongodb+srv://food_app_user:<YOUR_URL_ENCODED_PASSWORD>@<YOUR_CLUSTER_HOST>.mongodb.net/food_delivery_db?retryWrites=true&w=majority'
export MONGODB_DATABASE=food_delivery_db
export JWT_SECRET="$(openssl rand -base64 32)"
export JWT_EXPIRATION=86400000

cd backend
./mvnw clean test
./mvnw spring-boot:run
```

Swagger UI is available at `http://localhost:8080/swagger-ui.html` (use the **Authorize** button with your Bearer JWT token for protected endpoints).
