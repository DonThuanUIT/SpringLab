# SpringLab — Specification Pack v1.0

Ngày chốt: 2026-12-01. Trạng thái: đặc tả đề xuất, chưa có implementation hay kết quả test.

SpringLab là playground giáo dục dùng chính Spring Boot để minh họa cơ chế backend bằng thí nghiệm thực. Mục tiêu: demo local trong một đêm, không phải ứng dụng production.

## Đọc theo thứ tự
1. `AGENTS.md` — quy tắc bắt buộc cho AI coding agent.
2. `docs/01-product.md` — PRD, scope và user stories.
3. `docs/02-architecture.md` — kiến trúc, database và môi trường.
4. `docs/03-labs-and-api.md` — hành vi, API contract, thuật toán thí nghiệm.
5. `docs/04-ui-ux.md` — wireframe và trạng thái giao diện.
6. `docs/05-acceptance-and-delivery.md` — nghiệm thu, kiểm thử, kế hoạch và demo script.

## Sử dụng
Giải nén toàn bộ vào root repository trống. Mở repository bằng coding agent có terminal, gửi prompt trong `AGENTS.md` (mục Kickoff). Không yêu cầu agent thực hiện P1/P2 trước khi P0 qua test. Giữ các file đặc tả trong repository; thay đổi scope phải được ghi lại.

## Quyết định đã chốt để giảm rủi ro
- P0: Dashboard, REST/Validation, Transaction, N+1. P1: Bean Explorer, Security, health nâng cao. P2: Spring AI.
- Java 21, Spring Boot 3.5.x (chọn bản vá ổn định có thể resolve, pin chính xác trong pom), React/Vite/TypeScript/Tailwind, H2 in-memory. Chọn Boot 3.5 để khớp seminar 3.x, không phải vì mới nhất.
- Localhost, một người vận hành, dữ liệu giả, không deploy public. Không có AI key vẫn chạy đầy đủ P0/P1.
- Giao diện tiếng Việt giữ thuật ngữ tiếng Anh. Các ví dụ JSON và wireframe là contract/expected result, không phải dữ liệu đo được.

## Tài liệu kỹ thuật tham khảo
- Spring Boot 3.5 system requirements: https://docs.spring.io/spring-boot/3.5/system-requirements.html
- Spring Framework 6.2 transaction: https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/annotations.html
- Spring Boot 3.5 Actuator: https://docs.spring.io/spring-boot/3.5/reference/actuator/endpoints.html
- Hibernate StatementInspector: https://docs.hibernate.org/orm/6.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html

Các nguồn trên dùng để kiểm tra quyết định kỹ thuật; agent phải xác minh phiên bản dependency thực tế trước khi build. Nội dung nghiệp vụ là thiết kế mới dựa trên chủ đề seminar và trao đổi, không phải yêu cầu nguyên văn từ tài liệu seminar.
