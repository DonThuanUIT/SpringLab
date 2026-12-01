# 04 — UI/UX Specification

## 1. Visual design
Dark developer dashboard. Background #0D1117, surface #161B22, border #30363D, primary #4ADE80, info #60A5FA, danger #F87171, warning #FBBF24, text #E6EDF3, muted #94A3B8. Inter/system font; JetBrains Mono/system monospace. Không tải font/CDN bắt buộc để demo offline. Radius 8–12px; spacing 8/16/24; heading 24–30px, body 15–16px, code 13–14px. Màu không là tín hiệu duy nhất: icon/text outcome.

## 2. Navigation
`/` Overview; `/labs/rest`, `/labs/transaction`, `/labs/jpa`, `/labs/ioc`, `/labs/security`, `/labs/ai`. Sidebar width ~240px desktop, collapsible mobile; topbar health, version label from build config hoặc omit. P1/P2 chưa có implementation hiển thị disabled/Coming soon, không link màn hình giả. Dashboard card giới thiệu learning objective và nút Open Lab.

## 3. Shared lab layout
```
+ Sidebar +------------------------------------------------+
|         | Title / learning objective / Reset if needed   |
|         |------------------------------------------------|
|         | Understand: vấn đề, giả thuyết                  |
|         |------------------------------------------------|
|         | Controls             | Results / status         |
|         | [mode] [inputs]      | Before / after           |
|         | [Run] [Reset]        | Query chart or timeline   |
|         |------------------------------------------------|
|         | Evidence: raw response / SQL / actual events    |
|         | Source code excerpt | Explanation / limitations|
+---------+------------------------------------------------+
```
Desktop: two columns controls/results, evidence full-width. Mobile stack. 1280x720 ưu tiên primary controls/result visible, chi tiết scroll/collapse. Không auto scroll gây mất focus. Code snippets có copy, ghi tên file/method implementation. Không nhúng toàn bộ source hoặc secret.

## 4. Lab screens
### Transaction
Baseline hai account, balance/total; selector Independent commits vs Shared transaction; checkbox lỗi sau debit; Run/Reset. After response show before/after, signed delta, outcome, timeline events. Warning đỏ PARTIAL_COMMIT; rollback xanh kèm text 'Dữ liệu giữ nguyên'; success COMMITTED. Disable controls pending, errors show reset guidance. Không hiển thị mất tiền thật; label 'Dữ liệu mô phỏng, DB thật'.
### JPA
Select 10/50/100; Compare. KPI count N+1 vs JOIN FETCH, duration measured (ms) secondary, same-result indicator. Chart axis count/labels; list statements collapse, count/truncation label. Disclaimer time varies, count measured at ORM boundary. Source tabs Naive/Optimized.
### REST
Preset valid/invalid, editable fields or JSON textarea, method/path label, Send. Render actual status and JSON (including problem details), timeline of recorded stages; unobserved stage 'Không có event' thay vì fabricate. Explain validation occurs before controller body. No database badge.
### Bean (P1)
Search/filter nodes by name; inspect real scope/class, directed edges dependent -> dependency; unknown metadata marked unknown. Table fallback if graph costly.
### Security (P1)
Account picker anonymous/student/admin/wrong password, endpoint selector; Send; actual status, response, explain 401 vs 403. No token persistence. Không lưu thông tin đăng nhập thật.
### AI (P2)
Select recent sanitized event; analyze button; show source AI or Static explanation rõ ràng; loading, unavailable/timeout state. Plain text rendering.

## 5. State machine
Idle -> Pending -> Success/Expected experiment failure/Request error. Reset -> Pending -> Idle with refreshed DB snapshot. Abort or discard stale fetch when leaving page, do not cancel backend semantics by assumption. Network error: explicit disconnected, retry action; no mock fallback for core. Health fetch on dashboard entry and retry, optional interval with cleanup. Keep state local to page; no Redux needed. UI may animate after data arrives, not compute fake results.

## 6. Accessibility & language
Vietnamese explanatory text; English technical terms. Label inputs, semantic buttons, keyboard focus ring, aria-live for result summary, readable contrast, no blinking. Currency `Intl.NumberFormat('vi-VN')` VND, durations 1–2 decimal places without hiding raw evidence; dates/time if displayed local. No real user data.
