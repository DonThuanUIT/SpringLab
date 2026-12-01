# 03 — Lab specification & API contract

Base `/api/v1`. JSON request/response; UTF-8. Các JSON là ví dụ contract, không phải log hay benchmark đã chạy. IDs và money là integer; tiền VND; durationMs là number. `X-Request-Id` mọi response do app xử lý. Lỗi 400/409/500 dùng `application/problem+json` (P1 security errors cũng cùng shape nếu có thể); frontend phải chịu được response không JSON do network/proxy.

```json
{"type":"about:blank","title":"Validation failed","status":400,"detail":"Dữ liệu không hợp lệ","instance":"/api/v1/labs/rest/orders","requestId":"uuid","errors":{"quantity":["Phải từ 1 đến 100"]},"trace":[]}
```
Không lộ stack trace. Unknown path 404; method sai 405; media type sai 415. Expected injected failure của transaction lab là experiment outcome, HTTP 200; lỗi ngoài dự kiến 500.

## M00 — Dashboard (P0)
`GET /actuator/health` => 200 `{"status":"UP"}` khi backend healthy; UI hiển thị actual response hoặc unavailable; không hardcode live counters. `GET /api/v1/labs` => danh sách {id, title, priority, available, path}; chỉ available khi route đã triển khai. Có thể frontend dùng manifest tĩnh cho navigation nhưng trạng thái backend phải lấy health thật.

## M02 — Request Journey (P0)
Mục tiêu: chứng minh deserialization, Bean Validation, controller/service và exception handler.

`POST /api/v1/labs/rest/orders` body:
```json
{"productId":1,"quantity":2,"customerName":"Demo"}
```
DTO: productId Long @NotNull @Positive; quantity Integer @NotNull @Min(1) @Max(100); customerName @NotBlank @Size(max=80). Dùng `@Valid @RequestBody`. Service giả định xử lý nghiệp vụ kiểm tra request, không persist, không nói đã lưu DB. Success 200:
```json
{"requestId":"uuid","accepted":true,"productId":1,"quantity":2,"customerName":"Demo","trace":[{"stage":"FILTER_ENTER","elapsedMs":0},{"stage":"HANDLER_SELECTED","elapsedMs":1},{"stage":"CONTROLLER_ENTER","elapsedMs":2},{"stage":"SERVICE_ENTER","elapsedMs":3}]}
```
Trace thực: OncePerRequestFilter khởi tạo request-scoped trace; HandlerInterceptor.preHandle thêm HANDLER_SELECTED; controller ghi CONTROLLER_ENTER sau khi argument binding/validation thành công; service ghi SERVICE_ENTER; Advice ghi VALIDATION_REJECTED khi MethodArgumentNotValidException, hoặc BODY_PARSE_REJECTED khi HttpMessageNotReadableException. Snapshot trước serialize, không tự thêm RESPONSE_WRITTEN vào JSON trước khi viết response. UI có thể trình bày Tomcat/DispatcherServlet như sơ đồ kiến trúc minh họa, không gắn thời gian hay Passed giả. Không thêm Repository/DB stage cho lab này. Invalid quantity=-5 => HTTP 400, không có controller/service event. JSON malformed => 400, parse rejected. UI có preset hợp lệ, quantity âm, thiếu name, JSON lỗi (optional); hiển thị raw request/response, HTTP status thực, elapsed event từ backend; có thể dùng client wall time riêng và ghi nhãn.

## M03 — Transaction Disaster (P0)
Mục tiêu: chứng minh atomicity và rollback thực, không phải tắt annotation lúc runtime. Account A/B ban đầu 1.000.000 mỗi bên. Số tiền cố định 500.000 VND để tránh phạm vi không cần thiết.

| Method | Route | Result |
|---|---|---|
| GET | `/labs/transaction/accounts` | `{accounts:[{id,label,balance}],total}` |
| POST | `/labs/transaction/reset` | 200 snapshot sau reset |
| POST | `/labs/transaction/run` | 200 result experiment; 400 invalid input; 409 insufficient funds/busy |

Run body `{ "mode":"ATOMIC", "failAfterDebit":true }`; enum `INDEPENDENT` or `ATOMIC`; failAfterDebit Boolean required (không default nếu thiếu). Amount fixed server-side. Result:
```json
{"requestId":"uuid","mode":"ATOMIC","failAfterDebit":true,"amount":500000,"outcome":"ROLLED_BACK","before":{"accounts":[{"id":1,"label":"A","balance":1000000},{"id":2,"label":"B","balance":1000000}],"total":2000000},"after":{"accounts":[{"id":1,"label":"A","balance":1000000},{"id":2,"label":"B","balance":1000000}],"total":2000000},"events":[{"stage":"DEBIT_FLUSHED","description":"Thao tác trừ tiền đã flush trong transaction"},{"stage":"INJECTED_FAILURE","description":"Lỗi giả lập trước credit"},{"stage":"ROLLBACK_COMPLETED","description":"Transaction đã rollback"}]}
```
Event names cho run: DEBIT_FLUSHED, DEBIT_COMMITTED (independent), CREDIT_FLUSHED, CREDIT_COMMITTED (independent), INJECTED_FAILURE, COMMIT_COMPLETED, ROLLBACK_COMPLETED. Chỉ ghi stage phù hợp sau khi việc tương ứng thực sự xảy ra. Có thể dùng transaction synchronization afterCompletion hoặc ghi sau proxy return/catch đúng loại exception. Không gọi flush là commit. Nếu outcome không phù hợp dữ liệu thì test fail.

Implementation bắt buộc:
- Orchestrator là bean non-transactional, serialize run/reset bằng ReentrantLock tryLock; release finally; GET snapshot cũng dùng lock hoặc ghi rõ snapshot đang run (ưu tiên khóa). 409 nếu busy. Không dùng lock này làm ví dụ distributed locking.
- `IndependentWriteService.debit()` và `.credit()` là public proxied methods với `@Transactional(propagation=REQUIRES_NEW)`; debit gọi flush rồi method return => commit. Orchestrator ném/catch `InjectedLabFailure extends RuntimeException` sau debit return và trước credit. Trường hợp này là hai transaction riêng, KHÔNG tuyên bố không có transaction nào.
- `AtomicTransferService.transfer()` public `@Transactional`, gọi qua bean khác; mutate debit, flush, nếu fail ném InjectedLabFailure ra ngoài proxy, nếu không mutate credit và flush. Catch injected failure tại orchestrator ngoài proxy. Không self-invocation, không catch mọi exception để coi thành rollback đúng.
- Reset service transaction riêng; read snapshot fresh qua bean `@Transactional(readOnly=true)`, không dùng object cache cũ. Before và after đọc DB; outcome tính từ đường thực thi và xác minh snapshot.
- Insufficient funds kiểm tra trước khi chạy, không mutate; trả 409. Unexpected exception propagate 500, UI yêu cầu refresh/reset; không giả định DB đã rollback tất cả.

Acceptance matrix sau reset mỗi case:
| mode | fail | A | B | total | outcome |
|---|---|---:|---:|---:|---:|---|
| INDEPENDENT | true | 500000 | 1000000 | 1500000 | PARTIAL_COMMIT |
| ATOMIC | true | 1000000 | 1000000 | 2000000 | ROLLED_BACK |
| INDEPENDENT | false | 500000 | 1500000 | 2000000 | COMMITTED |
| ATOMIC | false | 500000 | 1500000 | 2000000 | COMMITTED |

UI chọn mode bằng segmented control, checkbox inject fault, Run, Reset. Show before/after accounts, total, outcome, timeline, code tương ứng. Reset trước mỗi vòng demo hoặc explicit Compare action gọi reset theo thứ tự (không chạy song song). Không chỉnh balance phía client.

## M04 — JPA Performance Race (P0)
Mục tiêu: tái hiện N+1 thực và fix bằng JOIN FETCH. 100 departments × 10 employees. `Department.employees @OneToMany(mappedBy="department", fetch=LAZY)`; `Employee.department @ManyToOne(fetch=LAZY)`. Không @BatchSize, cache, eager khác. `GET /api/v1/labs/jpa/dataset` => `{departmentCount:100,employeesPerDepartment:10,employeeCount:1000}` lấy DB hoặc metadata seed đã kiểm chứng.

`POST /api/v1/labs/jpa/compare` body `{ "departmentCount":50 }`; chỉ 10/50/100. So sánh cả hai trong cùng HTTP request nhưng hai fresh persistence contexts/transaction riêng. Response:
```json
{"requestId":"uuid","departmentCount":50,"employeeCount":500,"sameResult":true,"naive":{"strategy":"NAIVE","selectCount":51,"durationMs":12.3,"sqlStatements":["select ..."],"sqlTruncated":false},"optimized":{"strategy":"JOIN_FETCH","selectCount":1,"durationMs":5.2,"sqlStatements":["select ... join ..."],"sqlTruncated":false}}
```
Số duration minh họa duy nhất trong contract, không dùng làm fixture UI. Count là số SELECT Hibernate đưa tới StatementInspector trong phạm vi chạy đồng bộ; đây là quan sát SQL phía ORM, không phải DB server round-trip counter, không đo query plan/cache hit.

Implementation:
- Naive: JPQL `select d from Department d where d.id <= :n order by d.id`; trong transaction map từng department và toàn bộ employee (id/name, sorted by id) sang DTO, buộc lazy collection load.
- Optimized: `select distinct d from Department d left join fetch d.employees where d.id <= :n order by d.id`; map đúng cùng DTO/order. Không Pageable cho collection fetch join.
- Hai public service methods qua proxy với `@Transactional(readOnly=true, propagation=REQUIRES_NEW)`; orchestrator không có transaction chung; OSIV off; DTO mapping trong transaction. Verify equality của canonical DTO list, không chỉ count; không trả toàn bộ dataset ra UI nếu không cần.
- StatementInspector đăng ký qua HibernatePropertiesCustomizer; ThreadLocal capture context bật riêng trước mỗi service call và clear finally. Inspector trả nguyên SQL hoặc null để không thay đổi. Count mọi SELECT observed (normalize leading whitespace/case, comments off); lưu tối đa 120 statements mỗi strategy, cap mỗi statement length 2000; count không bị cap. Không dùng global Hibernate statistics delta khi có concurrent traffic. Không log bind values/credentials. Nếu dùng alternative JDBC instrumentation, document rõ và giữ test count.
- `System.nanoTime()` đo elapsed của mỗi service invocation gồm transaction và mapping; không gồm seed, HTTP và rendering. Warm-up có thể chạy trước ngoài capture, không ghi kết quả cũ. Không cam kết optimized nhanh hơn mỗi lần vì JIT/cache/query cost.
- Test kỳ vọng naive=N+1, optimized=1 trên fixture/cấu hình đã khóa. Nếu khác, điều tra thật, không sửa số trả về. UI bar chart count chính, duration phụ, collapsible SQL list, warning nếu sameResult=false (test fail). Reset không cần vì lab read-only; chạy lại tạo capture mới.

## M01 — Bean Explorer (P1)
`GET /api/v1/labs/ioc/beans` => `{nodes:[{name,className,scope,proxy}],edges:[{from,to,kind}],truncated:false}`. Allowlist SpringLab service/controller/repository bean names đã xác định; lấy BeanFactory metadata, `getDependenciesForBean` cho edge đã đăng ký; scope rỗng normalize singleton; proxy kiểm tra instance đã tạo (không eager-init lazy bean chỉ để xem). ClassName là target class nếu xác định được, proxy boolean chỉ khi kiểm tra được (null nếu unknown). Edge `from=dependent`, `to=dependency`, kind=CONTAINER_DEPENDENCY. Không tự suy ra edge từ tên class; nếu không có metadata, giải thích giới hạn. Không expose toàn bộ context/env. UI chọn node xem detail, graph hoặc table. Optional DI example có hai implementation NotificationSender, @Qualifier rõ ràng, chỉ thêm nếu có test.

## M05 — Security Arena (P1)
Demo GET-only, HTTP Basic in-memory accounts `student` ROLE_USER và `admin` ROLE_ADMIN, mật khẩu demo cố định ghi README, dùng BCrypt encoder (không dùng mật khẩu thật). Loopback-only, không lưu session; browser gửi header chỉ trong request, không localStorage, không log; có thể server dùng demo password env default rõ là demo. `GET /api/v1/labs/security/public`, `/user`, `/admin` success `{message,principal,roles}`. Public không gửi credentials; invalid credentials trên public có thể bị 401, không khẳng định luôn 200.
- SecurityFilterChain priority cao match `/api/v1/labs/security/**`, stateless, HTTP Basic, authorize public permitAll, user hasAnyRole USER/ADMIN, admin hasRole ADMIN, còn lại denyAll. Không cần disable CSRF cho GET-only.
- Khi thêm starter-security, chain thứ hai match còn lại: permit only exact lab APIs đã triển khai và health, deny all other. Chỉ ignore CSRF cho danh sách POST endpoints local demo (REST/transaction reset/run/JPA compare; AI nếu có), không tắt toàn cục, kiểm tra P0 regression. No form login, no session required. Với dev server proxy cùng origin; không expose ngoài loopback. Không mô tả HTTP Basic là giải pháp production.
- Status matrix: anonymous public 200 / user 401 / admin 401; USER public 200 / user 200 / admin 403; ADMIN 200 cả ba; sai password protected 401. UI status lấy response thực; route/credentials picker và Explain. Test bằng actual Basic header qua Spring Security.

## M06 — AI Backend Doctor (P2)
Chỉ làm nếu P0/P1 ổn định. `POST /api/v1/labs/ai/analyze` body `{scenarioId:"TX_INJECTED_FAILURE"}`; allowlisted scenario IDs, lấy sanitized error event thật từ in-memory ring buffer có cap (ví dụ 20), không nhận arbitrary URL/log/file. AI provider optional, compatible Spring AI BOM; key env, không frontend. Timeout 10–15s, max response size, không tool execution, không tự sửa code; output `{source:"AI"|"STATIC_EXPLANATION",analysis,limitations}`. Không có key/provider lỗi => explicit static explanation đã soạn, không giả là AI. Nếu chưa có error event => 409 chạy lab trước. Model output plain text, treat untrusted, không render HTML. Không gửi secret/PII. P0 không phụ thuộc module này.
