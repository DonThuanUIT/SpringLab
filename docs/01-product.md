# 01 — Product Requirements Document

## 1. Mục tiêu
Biến IoC, REST, transaction, JPA và security thành thí nghiệm có thể kiểm chứng. Người xem chọn điều kiện, chạy backend, xem bằng chứng và giải thích nguyên nhân. Đối tượng: sinh viên/giảng viên; presenter vận hành laptop; audience quan sát máy chiếu.

## 2. Scope
| ID | Lab | Priority | Definition |
|---|---|---|---|
| M00 | Dashboard | P0 | Điều hướng, trạng thái kết nối backend thực, trạng thái module |
| M02 | Request Journey | P0 | HTTP request thật, DTO validation, error handling, trace sự kiện thật |
| M03 | Transaction Disaster | P0 | So sánh hai commit độc lập với một transaction chung, lỗi có chủ đích, reset |
| M04 | JPA Performance Race | P0 | N+1 vs JOIN FETCH, cùng dữ liệu, SQL quan sát thật |
| M01 | Bean Explorer | P1 | Danh sách bean được phép, scope, dependency metadata thực |
| M05 | Security Arena | P1 | HTTP Basic demo, GET routes, 200/401/403 thật |
| M00+ | System Health | P1 | Actuator health và metric có nguồn thật nếu thêm |
| M06 | AI Backend Doctor | P2 | Phân tích lỗi đã sanitize, tùy chọn key/provider |

Không làm: CRUD quản trị chung, đăng ký người dùng, JWT issuer, OAuth server, microservices, Redis, Kubernetes, WebSocket, cloud deployment, multi-tenant, arbitrary SQL/code execution, upload file. Không thực hiện chức năng chuyển tiền thật.

## 3. User stories và yêu cầu
- US01 (P0): Presenter thấy kết nối backend UP/DOWN dựa trên fetch thật; module chưa làm ghi Coming soon. Không hiển thị số liệu mẫu dưới nhãn live.
- US02 (P0): Người học gửi payload hợp lệ/không hợp lệ, thấy status thật, validation errors và các stage thực sự chạy.
- US03 (P0): Người học bật lỗi, chọn chế độ độc lập/chung, xem số dư trước/sau đọc từ DB, biết commit/rollback/partial commit.
- US04 (P0): Người học reset dữ liệu giao dịch để chạy lại có cùng baseline; không cần khởi động lại.
- US05 (P0): Người học chọn 10/50/100 phòng ban, so sánh query count, SQL và thời gian đo trên hai fetch strategy trả cùng dữ liệu.
- US06 (P1): Người học xem dependency graph từ container thật, phân biệt scope và proxy.
- US07 (P1): Người học thử anonymous/USER/ADMIN trên endpoint public/protected/admin, thấy status thật.
- US08 (P2): Người học phân tích một lỗi demo đã sanitize qua AI; có disclaimer và fallback khi thiếu key.

## 4. Functional requirements chung
- FR01: Các lab truy cập bằng URL riêng; browser refresh không làm hỏng route (Vite dev; nếu bundle production thì cần fallback SPA).
- FR02: Input có giới hạn và validate lại tại backend; nút Run/Reset bị disable khi pending; hiển thị loading, error, empty, success.
- FR03: Kết quả thí nghiệm gắn request ID; thời gian nếu có phải có đơn vị và định nghĩa phép đo.
- FR04: Reset chỉ thay đổi dữ liệu demo của lab; không xóa schema/bảng khác.
- FR05: Kết quả lỗi có chủ đích được phân biệt với lỗi ứng dụng bất ngờ; người dùng không bị mất màn hình khi fetch lỗi.
- FR06: Code snippets chỉ trích đoạn tương ứng implementation hiện hành, không hiển thị code tùy ý do user nhập.
- FR07: Không dùng setTimeout/random/fixture để tạo kết quả giả. Animation chỉ minh họa kết quả thật đã nhận.
- FR08: Có kịch bản demo chạy offline sau khi dependencies đã cài; AI optional cần Internet/API key.

## 5. Non-functional requirements
- NFR01: Chạy local trên laptop với Java 21, Node tương thích Vite đã chọn, Maven Wrapper; không yêu cầu Docker/DB ngoài.
- NFR02: Một người vận hành, request thí nghiệm đồng bộ; khóa reset/run giao dịch trên backend trong một JVM. Không hứa đảm bảo concurrent distributed workloads.
- NFR03: Backend/frontend bind loopback; không mở cổng ra LAN/Internet. Không lộ secret, stack trace, env hay toàn bộ bean metadata.
- NFR04: UI desktop 1280×720 và 1440×900, text đọc được khi chiếu, focus keyboard và label rõ; có responsive cơ bản.
- NFR05: Không đặt SLA latency tùy tiện; đo và hiển thị số thật, count SQL là tiêu chí chính, không cam kết JOIN FETCH luôn nhanh hơn.
- NFR06: Pin dependency versions và lockfile; README có startup/reset, test và giới hạn.

## 6. Definition of Done
P0 chỉ hoàn thành khi backend test pass, frontend build pass, ba lab thao tác được qua UI với HTTP/database thật, test lỗi/khởi động lại/reset chạy được, README tái hiện được. P1/P2 chỉ được đánh dấu hoàn thành khi qua acceptance riêng. Xem docs/05.
