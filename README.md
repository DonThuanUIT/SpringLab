# SpringLab

SpringLab là phòng thí nghiệm Spring Boot cho sinh viên, giảng viên và lập trình viên. Mỗi bài chạy với backend thật và hiển thị bằng chứng từ lần chạy đó. Người xem có thể thử input khác nhau, quan sát kết quả và giải thích cơ chế phía sau. Dữ liệu demo là dữ liệu giả. SpringLab không yêu cầu tài khoản hay đăng nhập.

- **Request Journey** gửi JSON thô và hiển thị HTTP status, validation errors, request ID và trace thực tế.
- **Transaction Disaster** dùng H2 để so sánh hai commit độc lập với một transaction chung có rollback.
- **JPA Performance Race** so sánh lazy loading và LEFT JOIN FETCH trên cùng dữ liệu, kèm số SELECT, SQL và thời gian đo được.

## Kiến trúc

Trình duyệt chạy React 19, TypeScript và Tailwind CSS qua Vite 8 tại [127.0.0.1:5173](http://127.0.0.1:5173/). Vite forward các đường dẫn tương đối `/api` và `/actuator/health` đến Spring Boot 4.1.3 tại [127.0.0.1:8080](http://127.0.0.1:8080/). Backend dùng Spring MVC, Bean Validation, Spring Data JPA, Hibernate, Actuator và H2 in-memory. Maven Wrapper dùng Maven 3.9.16.

## Chuẩn bị trên Windows

Cần JDK 21, Node.js 24 LTS, npm và trình duyệt hiện đại. Ứng viên Phase 7.3 đã được kiểm thử với Temurin 21.0.13.1+2, Node 24.23.0 và npm 11.21.3. Dùng hai PowerShell terminal bắt đầu ở thư mục repository. Điều chỉnh đường dẫn JDK bên dưới theo máy của bạn. Lần đầu cần kết nối mạng để nạp Maven Wrapper và dependencies.

Terminal backend, build và kiểm thử từ đầu:

```powershell
Set-Location backend
$env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.13.1+2'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
& "$env:JAVA_HOME/bin/java.exe" -version
.\mvnw.cmd -B -ntp clean verify
```

Terminal frontend, cài từ lockfile và kiểm tra bundle:

```powershell
Set-Location frontend
npm.cmd ci --strict-peer-deps
npm.cmd run typecheck
npm.cmd run build
```

Kết quả build là `backend/target/springlab-0.1.0.jar` và `frontend/dist/`. JAR khởi chạy backend. Bundle frontend là tệp tĩnh. Khi phục vụ bundle ngoài Vite dev server, cần thiết lập riêng production routing cho SPA, API và health.

## Chạy và dừng demo local

Sau bước chuẩn bị, khởi động backend trong terminal đang ở `backend/`:

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar target/springlab-0.1.0.jar --spring.profiles.active=demo
```

Khởi động frontend trong terminal đang ở `frontend/`:

```powershell
npm.cmd run dev
```

Mở [SpringLab](http://127.0.0.1:5173/) và chờ **Backend UP**. Có thể kiểm tra [health trực tiếp](http://127.0.0.1:8080/actuator/health) hoặc [health qua Vite](http://127.0.0.1:5173/actuator/health). Nếu một cổng đang bận, dừng dịch vụ bạn đang chạy trên cổng đó trước khi khởi động lại. Để dừng SpringLab, nhấn `Ctrl+C` trong từng terminal và xác nhận `Y` nếu PowerShell hỏi về batch job.

Để kiểm thử riêng backend sau khi cài dependencies, chạy `.\mvnw.cmd -B -ntp test` trong `backend/`. Để xây dựng lại frontend, chạy `npm.cmd run build` trong `frontend/`.

## Diễn tập seminar nhiều phiên trên loopback

Sau khi build, dừng backend demo rồi chạy lệnh sau trong `backend/`:

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar target/springlab-0.1.0.jar --spring.profiles.active=seminar --springlab.seminar.local-http=true --springlab.seminar.origin=http://127.0.0.1:5173
```

Trong `frontend/`, dùng `npm.cmd run dev` hoặc `.\node_modules\.bin\vite.cmd preview --host 127.0.0.1 --port 5173 --strictPort`. Mở trang với đúng địa chỉ 127.0.0.1, chọn một lab rồi bấm **Bắt đầu phiên ẩn danh**. Dùng hai hồ sơ trình duyệt độc lập để kiểm tra số dư riêng. Phiên hết hạn hoặc backend khởi động lại sẽ yêu cầu kết nối lại. [Cấu hình, giới hạn và kết quả kiểm thử](docs/09-anonymous-sandbox.md).

## Diễn tập với JAR chứa giao diện đã build

Build frontend theo lệnh ở trên. Từ thư mục `backend/` trong PowerShell, đóng phiên demo trước rồi chạy:

```powershell
.\mvnw.cmd -B -ntp -Pbundle-ui clean verify
& "$env:JAVA_HOME/bin/java.exe" -Xms128m -Xmx384m -jar target/springlab-0.1.0.jar --spring.profiles.active=seminar,bundled --server.address=127.0.0.1 --server.port=8183 --springlab.seminar.local-http=true --springlab.seminar.origin=http://127.0.0.1:8183
```

Mở [SpringLab trên loopback](http://127.0.0.1:8183/). JAR phục vụ cả giao diện, API và health qua một cổng. Dùng profile `seminar,bundled` với origin HTTPS thật khi triển khai; cấu hình Vibe Host vẫn cần xác minh. [Hướng dẫn triển khai và danh sách cần xác nhận](docs/10-vibe-host-deployment.md)

## Seminar tự host qua Cloudflare Tunnel

Vibe Host đang tạm dừng do trình build chọn riêng thư mục backend. Phương án seminar dùng JAR gộp trên máy trình bày và Cloudflare Tunnel sau khi chủ dự án xác nhận quyền truy cập. Dùng PowerShell 7.4+, cấu hình `JAVA_HOME`, build JAR ở trên rồi chạy:

```powershell
pwsh -NoProfile -File .\scripts\start-seminar.ps1 -Mode Local
pwsh -NoProfile -File .\scripts\stop-seminar.ps1
```

`Local` chạy trên loopback và hỏi mã tham gia qua lời nhắc ẩn. Dùng Named Tunnel có Cloudflare Access cho buổi diễn tập riêng. [Hướng dẫn cài đặt, chạy tunnel và kiểm tra truy cập](docs/11-cloudflare-tunnel-deployment.md)

## Chạy bằng dependencies đã cài

Giữ JAR đã build và `frontend/node_modules` trên laptop. Chạy JAR như trên để khởi động backend mà không gọi Maven. Nếu muốn khởi động từ mã nguồn đã có cache, dùng terminal backend với JDK 21 đã thiết lập:

```powershell
.\mvnw.cmd -o -B -ntp spring-boot:run '-Dspring-boot.run.profiles=demo'
```

Trong terminal frontend dùng các gói đã cài:

```powershell
$env:npm_config_offline = 'true'
npm.cmd run dev
```

Quy trình dùng cache đã được kiểm tra trên bản dự phòng Spring Boot 3. Lượt diễn tập khi máy thực sự ngắt kết nối mạng còn mở. Hãy giữ nguyên các gói đã cài trước buổi seminar. UI dùng font hệ thống và tài nguyên local.

## Kịch bản seminar trong năm phút

1. **0:00–0:30 · Tổng quan.** Chỉ vào trạng thái **Backend UP** và giải thích đây là dữ liệu thật từ backend local.
2. **0:30–1:15 · Request Journey.** Gửi mẫu hợp lệ, sau đó gửi số lượng âm. Chỉ ra HTTP 400 và trace kết thúc ở `VALIDATION_REJECTED` trước khi controller chạy.
3. **1:15–2:45 · Transaction Disaster.** Đặt lại số dư, chọn commit độc lập và gây lỗi sau debit. Quan sát `PARTIAL_COMMIT` và tổng 1.500.000 VND. Đặt lại số dư, chọn transaction chung và gây cùng lỗi. Quan sát `ROLLED_BACK` và tổng 2.000.000 VND.
4. **2:45–4:15 · JPA Performance Race.** So sánh 10 rồi 100 phòng ban, mở SQL thu được và chỉ vào số SELECT và DTO equality. Các phép đo SELECT được ghi nhận tại ORM boundary. Thời gian thay đổi theo lần chạy.
5. **4:15–5:00 · Kết luận.** Tóm tắt vai trò của validation, transaction boundary và fetch strategy. Giữ terminal mở để có thể đối chiếu request ID khi cần.

## Giới hạn và trạng thái

`LOCAL_DEMO` là sandbox giao dịch chia sẻ trong một JVM trên laptop. Nhấn **Đặt lại số dư** để khôi phục tài khoản trước một lần demo. Khởi động lại backend tạo mới H2 và khôi phục toàn bộ dữ liệu seed. Bean Explorer, Security Arena và AI Backend Doctor vẫn ở trạng thái **Coming soon**.

Bản hiện tại phục vụ trên loopback. Khi khởi động profile demo, health có thể trả 503 cho đến khi seed hoàn tất rồi trả 200. Bản dự phòng Spring Boot 3 vẫn ở main (0863f2f) và nhánh audit (c6c9c63). Public hosting cần xác minh bản vá Java và Node, production routing, giới hạn tài nguyên và kiểm thử lại các phiên ẩn danh qua ingress thật. [Báo cáo migration](docs/08-spring-boot-migration.md) · [Đề xuất triển khai seminar](docs/06-seminar-deployment.md)

Xem [bằng chứng triển khai](IMPLEMENTATION_STATUS.md) và [tiêu chí nghiệm thu](docs/05-acceptance-and-delivery.md).
