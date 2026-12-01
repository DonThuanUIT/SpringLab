# 02 — Software Architecture & Data Design

## 1. Stack và quyết định
Java 21, Spring Boot 3.5.x (release ổn định resolve được, pin chính xác), Maven Wrapper, Spring MVC, Validation, Data JPA/Hibernate, H2, Actuator, spring-boot-starter-test; thêm Security ở P1, Spring AI ở P2 nếu BOM tương thích. React + Vite + TypeScript + Tailwind, npm lockfile, native fetch, React Router nếu cần. Dùng CSS/SVG cho chart đơn giản; tránh dependency chart lớn nếu không cần. Chọn Node LTS tương thích engine của Vite thực tế (kiểm tra node -v). Không dùng Lombok để code seminar dễ đọc.

## 2. Topology
```mermaid
flowchart TD
 UI[React UI localhost:5173] --> VP[Vite proxy /api and /actuator/health]
 VP --> MVC[Spring MVC localhost:8080]
 MVC --> REST[Request Lab]
 MVC --> TX[Transaction Lab]
 MVC --> JPA[JPA Lab]
 MVC --> IOC[Bean Lab P1]
 MVC --> AI[AI Lab P2]
 TX --> DB[(H2 in-memory)]
 JPA --> DB
 AI --> PROVIDER[Optional AI provider]
```
Vite proxy forward `/api` và `/actuator/health` sang http://127.0.0.1:8080. Frontend dùng relative URL, không hardcode base URL, không wildcard CORS. Nếu port bận, báo rõ và chỉnh cả proxy/backend. Không bind 0.0.0.0. Security P1 chèn filter trước MVC. Không cần production hosting.

## 3. Cấu trúc thư mục
```
backend/
  pom.xml, mvnw, mvnw.cmd, .mvn/
  src/main/java/com/springlab/
    SpringLabApplication.java
    common/       # ProblemDetail, request-id filter, trace helper
    config/       # demo profile, SQL inspector
    labs/
      rest/       # controller, request/response DTO, service
      transaction/# Account, repository, AtomicTransferService, IndependentWriteService, orchestration
      jpa/        # Department, Employee, repository, QueryExperimentService
      ioc/        # P1 allowlisted bean graph
      security/   # P1 filter chains and demo endpoints
      ai/         # P2 optional
  src/main/resources/application.yml, application-demo.yml
  src/test/java/com/springlab/...
frontend/
  package.json, package-lock.json, vite.config.ts
  src/{components,layouts,pages,labs,services,types}/
AGENTS.md
README.md
docs/
```
Controller gọi service; service gọi repository. DTO không serialize entity/proxy. Constructor injection, class main ở root package. Không tạo interface/service impl nếu không có lý do; interface dùng khi demo DI.

## 4. Database logical schema
| Table | Column | Type / constraint |
|---|---|---|
| lab_account | id | BIGINT PK, fixed seed IDs 1,2 |
| | label | VARCHAR(32) NOT NULL |
| | balance | BIGINT NOT NULL CHECK(balance >= 0), đơn vị VND |
| lab_department | id | BIGINT PK |
| | name | VARCHAR(80) NOT NULL |
| lab_employee | id | BIGINT PK |
| | name | VARCHAR(80) NOT NULL |
| | department_id | BIGINT FK NOT NULL, index |

Seed account A/B = 1.000.000 VND mỗi account. 100 departments, 10 employees/department (1.000 employees), IDs/order xác định; seed tại startup qua service transaction hoặc SQL migration nhất quán. JPA lab chọn 10/50/100 bằng điều kiện department ID <= n, không fetch-join pagination. Không seed user/role database; Security dùng in-memory demo identities. REST lab không cần persist để giảm scope; dữ liệu là validation exercise, không gọi là đơn hàng đã lưu.

## 5. Config
- `server.address=127.0.0.1`, `server.port=8080`; Vite host 127.0.0.1, strictPort true.
- `spring.datasource.url=jdbc:h2:mem:springlab;DB_CLOSE_DELAY=-1` (lifetime JVM); không chứa dữ liệu thật.
- `spring.jpa.open-in-view=false`, demo `ddl-auto=create-drop`, H2 console disabled.
- `hibernate.cache.use_second_level_cache=false`, `hibernate.cache.use_query_cache=false`, `hibernate.default_batch_fetch_size=0`, không @BatchSize/SUBSELECT cho bài N+1; `hibernate.use_sql_comments=false` để phân loại SQL đơn giản.
- `management.endpoints.web.exposure.include=health`, health details never; không expose env/beans/configprops.
- Lab controllers, seed và cấu hình experimental phải thuộc `demo` profile, default không bật demo. README yêu cầu `SPRING_PROFILES_ACTIVE=demo` hoặc Maven `-Dspring-boot.run.profiles=demo`.
- `server.error.include-stacktrace=never`, `server.error.include-message=never`; controlled ProblemDetail không leak internal exception.

## 6. Cross-cutting concerns
Request ID sinh backend UUID mỗi request, header `X-Request-Id`, MDC nếu dùng, clear ThreadLocal/MDC trong finally. Synchronous execution; không async executor cho SQL capture. Logs ghi requestId, lab, outcome, duration, không password/Authorization/API key. Error format RFC 9457 (ProblemDetail) với `requestId` và optional `errors`, `trace`; 500 generic. Security failures xử lý trong filter entry point/access denied handler, không giả định MVC advice bắt được.

## 7. Startup contract (agent phải xác nhận thực tế)
Terminal backend: `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo` (Windows: `mvnw.cmd`). Terminal frontend: `cd frontend && npm ci && npm run dev`. Mở URL do Vite in (mặc định http://127.0.0.1:5173). Kiểm thử `./mvnw test` và `npm run build`; test profile demo và H2 isolated. Nếu wrapper chưa có, tạo wrapper hợp lệ; không giả vờ tồn tại. Sau khi cài dependency, core demo không cần Internet.
