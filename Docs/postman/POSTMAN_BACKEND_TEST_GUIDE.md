# Hướng Dẫn Tự Kiểm Thử Toàn Bộ Backend SmartPark V4.2 Bằng Postman

Tài liệu này giúp bạn **tự tay kiểm thử 100% chức năng Backend** (`http://localhost:8080`) bằng **Postman**, kèm sẵn:
- Danh sách toàn bộ tài khoản mẫu (`dev` seed), mật khẩu, mã 2FA và UUID bãi xe/người dùng.
- Đầy đủ **72 API** (Auth, Public, SmartPark Control — 13 trung tâm, SmartPark Partner, SmartPark Go).
- JSON Request mẫu chuẩn copy-paste, Header bắt buộc (`Authorization`, `If-Match`, `Idempotency-Key`), HTTP Status và kết quả mong đợi.
- **Bộ Test Case Tiêu Cực (Negative Tests)** để tự kiểm tra bảo mật RBAC, chống thanh toán trùng, chống gửi nhắc nợ trùng, khóa phiên đăng nhập, lỗi `409 VERSION_CONFLICT` và `422 VALIDATION_ERROR`.

> **Mẹo nhanh:** Nếu muốn import sẵn các request cơ bản vào Postman, có thể import 2 file tại thư mục này:
> - `Docs/postman/SmartPark_V4.2_Full_API.postman_collection.json`
> - `Docs/postman/SmartPark_Local_Dev.postman_environment.json`
>
> Tài liệu Markdown này là **bản đầy đủ nhất** (bao gồm cả 26 API Control nâng cao vừa audit & tách theo 12 miền Package-by-Feature).

---

## 0. Chuẩn Bị Môi Trường Trong Postman

### 0.1. Kiểm tra Backend đang chạy
Đảm bảo PostgreSQL `:5432` và Spring Boot Backend `:8080` đang chạy ở profile `dev`.

### 0.2. Tạo Environment trong Postman (`SmartPark Local Dev`)
Tạo 1 Environment mới trong Postman với các biến sau:

| Biến (Variable) | Giá trị khởi tạo | Ghi chú |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Địa chỉ Backend local |
| `adminToken` | *(trống — tự lưu ở Bước 2.1)* | JWT `SYS_ADMIN` (Control) |
| `accountantToken` | *(trống — tự lưu ở Bước 2.2)* | JWT `SYS_ACCOUNTANT` (Control) |
| `supportToken` | *(trống — tự lưu ở Bước 2.3)* | JWT `SYS_SUPPORT` (Control) |
| `ownerAlphaToken` | *(trống — tự lưu ở Bước 2.4)* | JWT `OWNER` bãi Cầu Giấy |
| `managerAlphaToken` | *(trống — tự lưu ở Bước 2.5)* | JWT `MANAGER` bãi Cầu Giấy |
| `guardAlphaToken` | *(trống — tự lưu ở Bước 2.6)* | JWT `GUARD` bãi Cầu Giấy |
| `goToken` | *(trống — tự lưu ở Bước 2.7)* | JWT `DRIVER` Nguyễn Minh An |
| `lotAlphaId` | `11111111-1111-4111-8111-111111111111` | SmartPark Cầu Giấy (`COMMERCIAL`, `ACTIVE`) |
| `lotBetaId` | `22222222-2222-4222-8222-222222222222` | Chung cư Mini An Phát (`MINI_APARTMENT`) |
| `lotHorizonId` | `33333333-3333-4333-8333-333333333333` | Hầm B1 Tòa nhà Horizon (`OFFICE`) |
| `lotNgo68Id` | `66666666-6666-4666-8666-666666666666` | Nhà xe Hộ gia đình Ngõ 68 (`PENDING`) |
| `driverAnId` | `dddddddd-dddd-4ddd-8ddd-dddddddddddd` | Nguyễn Minh An (`SP-DRV-0001`) |
| `driverTuanId` | `dddddddd-dddd-4ddd-8ddd-dddddddddd01` | Phạm Minh Tuấn (`SP-DRV-0004`, đang có dư nợ trả sau) |
| `driverHoaId` | `dddddddd-dddd-4ddd-8ddd-dddddddddd02` | Lê Thanh Hoa (`SP-DRV-0005`, quá hạn trả sau) |

### 0.3. Bảng Tài Khoản Dev Seed (Mật khẩu chung: `SmartPark@2026`, mã 2FA Control: `123456`)

| Vai trò (Role) | Cổng (`portal`) | Email đăng nhập (`identifier`) | SmartID | Phạm vi bãi xe |
|---|---|---|---|---|
| `SYS_ADMIN` | `CONTROL` | `admin.dev@smartpark.local` | `SP-ADM-0001` | Toàn nền tảng |
| `SYS_ACCOUNTANT` | `CONTROL` | `accountant.dev@smartpark.local` | `SP-ACC-0001` | Toàn nền tảng (Tài chính/Đối soát) |
| `SYS_SUPPORT` | `CONTROL` | `support.dev@smartpark.local` | `SP-SUP-0001` | Toàn nền tảng (CSKH/Hỗ trợ) |
| `OWNER` | `PARTNER` | `owner.alpha@smartpark.local` | `SP-OWN-0001` | Cầu Giấy, Horizon, Nghĩa Đô |
| `MANAGER` | `PARTNER` | `manager.alpha@smartpark.local` | `SP-MGR-0001` | SmartPark Cầu Giấy |
| `GUARD` | `PARTNER` | `guard.alpha@smartpark.local` | `SP-GRD-0001` | SmartPark Cầu Giấy |
| `OWNER` (khác) | `PARTNER` | `owner.beta@smartpark.local` | `SP-OWN-0002` | An Phát, Sunrise Garden, Ngõ 68 |
| `DRIVER` | `GO` | `driver.dev@smartpark.local` | `SP-DRV-0001` | Tài xế Nguyễn Minh An |

---

## PHẦN 1 — HEALTH & PUBLIC API (Không cần Token)

### [ ] 1.1. Kiểm tra sức khỏe hệ thống
- **Method & URL:** `GET {{baseUrl}}/actuator/health`
- **Mong đợi:** `200 OK` → `{"status":"UP","groups":["liveness","readiness"]}`

### [ ] 1.2. Danh sách bãi xe công khai (cho SmartPark Go chưa đăng nhập)
- **Method & URL:** `GET {{baseUrl}}/api/v1/public/lots`
- **Mong đợi:** `200 OK` → Mảng các bãi xe đang `ACTIVE` (kèm sức chứa thực tế `available = capacity - present - held`).

---

## PHẦN 2 — XÁC THỰC & PHIÊN ĐĂNG NHẬP (`/api/v1/auth/**`)

> **Mẹo Postman:** Trong tab **Scripts → Post-response** của mỗi request đăng nhập, dán đoạn sau để tự lưu token vào Environment:
> ```js
> const data = pm.response.json();
> if (data.accessToken) pm.environment.set("adminToken", data.accessToken); // đổi tên biến tương ứng
> ```

### [ ] 2.1. Đăng nhập Control — `SYS_ADMIN` (bắt buộc có `totpCode`)
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/login`
- **Body (JSON):**
```json
{
  "identifier": "admin.dev@smartpark.local",
  "password": "SmartPark@2026",
  "portal": "CONTROL",
  "totpCode": "123456",
  "deviceLabel": "Postman Control Admin"
}
```
- **Mong đợi:** `200 OK`, trả về `accessToken`, `roles: [{"role":"SYS_ADMIN","lotId":null}]`, cookie `smartpark_refresh_token`. Lưu `accessToken` → `{{adminToken}}`.

### [ ] 2.2. Đăng nhập Control — `SYS_ACCOUNTANT`
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/login`
- **Body:** Giống 2.1 nhưng `"identifier": "accountant.dev@smartpark.local"`. Lưu → `{{accountantToken}}`.

### [ ] 2.3. Đăng nhập Control — `SYS_SUPPORT`
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/login`
- **Body:** Giống 2.1 nhưng `"identifier": "support.dev@smartpark.local"`. Lưu → `{{supportToken}}`.

### [ ] 2.4. Đăng nhập Partner — `OWNER` (Bãi Cầu Giấy)
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/login`
- **Body:**
```json
{
  "identifier": "owner.alpha@smartpark.local",
  "password": "SmartPark@2026",
  "portal": "PARTNER",
  "deviceLabel": "Postman Partner Owner"
}
```
- **Mong đợi:** `200 OK`. Lưu `accessToken` → `{{ownerAlphaToken}}`.

### [ ] 2.5. Đăng nhập Partner — `MANAGER`
- **Body:** Giống 2.4 nhưng `"identifier": "manager.alpha@smartpark.local"`. Lưu → `{{managerAlphaToken}}`.

### [ ] 2.6. Đăng nhập Partner — `GUARD`
- **Body:** Giống 2.4 nhưng `"identifier": "guard.alpha@smartpark.local"`. Lưu → `{{guardAlphaToken}}`.

### [ ] 2.7. Đăng nhập SmartPark Go — `DRIVER`
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/login`
- **Body:**
```json
{
  "identifier": "driver.dev@smartpark.local",
  "password": "SmartPark@2026",
  "portal": "GO",
  "deviceLabel": "Postman Go Mobile"
}
```
- **Mong đợi:** `200 OK`. Lưu `accessToken` → `{{goToken}}`.

### [ ] 2.8. Xem thông tin phiên hiện tại (`/auth/me`)
- **Method & URL:** `GET {{baseUrl}}/api/v1/auth/me`
- **Header:** `Authorization: Bearer {{adminToken}}`
- **Mong đợi:** `200 OK` → Trả `userId`, `smartId`, `phoneMasked` (số điện thoại đã che), `roles`, `serverTimeUtc`.

### [ ] 2.9. Làm mới Access Token (`/auth/refresh`)
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/refresh`
- **Body:** `{"deviceLabel": "Postman Refresh"}` *(Postman tự gửi cookie `smartpark_refresh_token` nhận được từ bước login)*.
- **Mong đợi:** `200 OK` → Trả `accessToken` mới (token rotation).

### [ ] 2.10. Đăng xuất 1 phiên (`/auth/logout`) & Đăng xuất tất cả thiết bị (`/auth/logout-all`)
- **Method & URL:** `POST {{baseUrl}}/api/v1/auth/logout` (hoặc `/logout-all`)
- **Header:** `Authorization: Bearer <token-cần-test>`
- **Mong đợi:** `200 OK` → Token vừa logout gọi lại `/api/v1/auth/me` phải bị trả `401 UNAUTHORIZED`.

---

## PHẦN 3 — SMARTPARK CONTROL (13 Trung Tâm Quản Trị — `/api/v1/super-admin/**`)

*Trừ khi ghi chú khác, gắn Header: `Authorization: Bearer {{adminToken}}`.*

### Trung tâm 1: Tổng quan & Điều hành
#### [ ] 3.1. Tổng quan toàn hệ thống
- `GET {{baseUrl}}/api/v1/super-admin/system-overview`
- **Mong đợi:** `200 OK` → `totalLots`, `activeLots`, `totalUsers`, `activeParkingSessions`.

#### [ ] 3.2. Danh sách toàn bộ bãi xe live
- `GET {{baseUrl}}/api/v1/super-admin/lots`
- **Mong đợi:** `200 OK` → 6 bãi xe seed + occupancy thực.

#### [ ] 3.3. Danh sách toàn bộ lượt gửi xe (hỗ trợ lọc `status`, `q`)
- `GET {{baseUrl}}/api/v1/super-admin/sessions?status=ACTIVE&q=30`
- **Mong đợi:** `200 OK` → Danh sách phiên gửi xe khớp bộ lọc.

---

### Trung tâm 2: Quản lý Đối tác & Onboarding
#### [ ] 3.4. Xem danh sách đối tác / bãi xe
- `GET {{baseUrl}}/api/v1/super-admin/partners`
- **Mong đợi:** `200 OK` → Danh sách các bãi xe kèm trạng thái (`ACTIVE`/`PENDING`/`SUSPENDED`).

#### [ ] 3.5. Duyệt / Tạm ngưng / Kích hoạt trạng thái bãi đối tác
- `PATCH {{baseUrl}}/api/v1/super-admin/partners/{{lotNgo68Id}}/status`
- **Body:**
```json
{
  "status": "ACTIVE",
  "reason": "Đã xác minh giấy phép kinh doanh bãi hộ gia đình Ngõ 68"
}
```
- **Mong đợi:** `200 OK` → `status: "ACTIVE"`, tự ghi `audit_logs`.

#### [ ] 3.6. Tạo mới đối tác + bãi xe (Onboarding an toàn — không mật khẩu hardcode)
- `POST {{baseUrl}}/api/v1/super-admin/partners`
- **Body:**
```json
{
  "lotName": "Bãi Xe Thông Minh Mỹ Đình",
  "address": "18 Lê Đức Thọ, Nam Từ Liêm, Hà Nội",
  "ownerFullName": "Nguyễn Quang Vinh",
  "ownerEmail": "vinh.mydinh@smartpark.local",
  "ownerPhone": "0912345678",
  "lotType": "COMMERCIAL",
  "operatingMode": "SEMI_AUTOMATED",
  "environment": "INDOOR",
  "motorbikeCapacity": 120,
  "carCapacity": 40
}
```
- **Mong đợi:** `200 OK` → `newOwnerAccountCreated: true`, `mustChangePassword: true` (mật khẩu tạm sinh ngẫu nhiên 16 ký tự bằng `SecureRandom`, KHÔNG lộ mật khẩu trong response).

---

### Trung tâm 3: Mạng lưới Bãi xe, Sức chứa & Quản trị Năng lực (`S49`)
#### [ ] 3.7. Xem sức chứa chi tiết theo từng loại phương tiện
- `GET {{baseUrl}}/api/v1/super-admin/lots/{{lotAlphaId}}/capacities`
- **Mong đợi:** `200 OK` → Mảng gồm `MOTORBIKE`, `CAR` với `capacity`, `reservationQuota`, `present`, `held`, `available`, `version`.

#### [ ] 3.8. Điều chỉnh sức chứa theo từng loại phương tiện
- `PATCH {{baseUrl}}/api/v1/super-admin/lots/{{lotAlphaId}}/capacity`
- **Body:**
```json
{
  "adjustments": [
    { "vehicleType": "MOTORBIKE", "newCapacity": 220, "newReservationQuota": 30 },
    { "vehicleType": "CAR", "newCapacity": 65, "newReservationQuota": 15 }
  ],
  "reason": "Mở rộng thêm làn xe máy và ô tô khu B"
}
```
- **Mong đợi:** `200 OK` → Trả `oldTotalCapacity`, `newTotalCapacity: 285`, tăng `version` và ghi `audit_logs`.

#### [ ] 3.9. Xem cấu hình mô hình & 13 năng lực bãi xe (lấy Header `ETag`)
- `GET {{baseUrl}}/api/v1/super-admin/lots/{{lotAlphaId}}/capabilities`
- **Mong đợi:** `200 OK`, Header `ETag: "3"` (ghi lại số version này để điền vào `If-Match` ở bước 3.10).

#### [ ] 3.10. Cập nhật mô hình & 13 năng lực bãi xe (Optimistic Locking `If-Match`)
- `PATCH {{baseUrl}}/api/v1/super-admin/lots/{{lotAlphaId}}/capabilities`
- **Headers:** `Authorization: Bearer {{adminToken}}`, `If-Match: 3` *(dùng đúng `configVersion` vừa lấy ở 3.9)*
- **Body:**
```json
{
  "lotType": "COMMERCIAL",
  "operatingMode": "AUTOMATED",
  "uiPreset": "STANDARD",
  "capabilities": {
    "ALPR": true,
    "RESERVATION": true
  },
  "reason": "Kích hoạt camera ALPR và đặt chỗ trước sau nghiệm thu"
}
```
- **Mong đợi:** `200 OK`, `configVersion` tăng lên `4`, Header `ETag: "4"`.

---

### Trung tâm 4: Người dùng, Phương tiện & KYC
#### [ ] 3.11. Danh sách khách hàng
- `GET {{baseUrl}}/api/v1/super-admin/customers`
- **Mong đợi:** `200 OK`.

#### [ ] 3.12. Khóa / Mở khóa tài khoản khách hàng (thu hồi ngay phiên đăng nhập đang mở)
- `PATCH {{baseUrl}}/api/v1/super-admin/customers/{{driverTuanId}}/status`
- **Body:**
```json
{
  "status": "SUSPENDED",
  "reason": "Tạm khóa xác minh tranh chấp biển số"
}
```
- **Mong đợi:** `200 OK` → `status: "SUSPENDED"` (sau khi test xong có thể gửi lại `"status": "ACTIVE"` để mở lại).

#### [ ] 3.13. Danh sách phương tiện chờ duyệt KYC
- `GET {{baseUrl}}/api/v1/super-admin/kyc-vehicles`
- **Mong đợi:** `200 OK` → Lấy 1 `vehicleId` đang `PENDING`.

#### [ ] 3.14. Duyệt / Từ chối KYC phương tiện
- `PATCH {{baseUrl}}/api/v1/super-admin/kyc-vehicles/<vehicleId>`
- **Body:**
```json
{
  "decision": "APPROVED",
  "reason": "Giấy đăng ký xe khớp biển số và chủ sở hữu"
}
```
- **Mong đợi:** `200 OK` → `verified: true`, `status: "ACTIVE"`.

---

### Trung tâm 5: Nhân sự Control & Phân quyền nội bộ (Chỉ `SYS_ADMIN`)
#### [ ] 3.15. Danh sách nhân sự Control
- `GET {{baseUrl}}/api/v1/super-admin/staff`
- **Mong đợi:** `200 OK` → Gồm `SYS_ADMIN`, `SYS_ACCOUNTANT`, `SYS_SUPPORT`.

#### [ ] 3.16. Thêm nhân sự Control mới
- `POST {{baseUrl}}/api/v1/super-admin/staff`
- **Body:**
```json
{
  "fullName": "Lê Quốc Bảo",
  "email": "bao.support@smartpark.local",
  "phone": "0988776655",
  "role": "SYS_SUPPORT"
}
```
- **Mong đợi:** `200 OK` → `mustChangePassword: true`, lưu `roleGrantId` để test 3.17.

#### [ ] 3.17. Cập nhật vai trò / tạm khóa nhân sự Control
- `PATCH {{baseUrl}}/api/v1/super-admin/staff/<roleGrantId>`
- **Body:**
```json
{
  "status": "SUSPENDED",
  "role": "SYS_SUPPORT"
}
```
- **Mong đợi:** `200 OK` → `status: "SUSPENDED"`.

---

### Trung tâm 6: Tài chính, Đối soát & Sổ cái (Ưu tiên cao)
#### [ ] 3.18. Tổng quan tài chính, doanh thu, hoa hồng & sổ cái ví
- `GET {{baseUrl}}/api/v1/super-admin/finance/overview` *(dùng `adminToken` hoặc `accountantToken`)*
- **Mong đợi:** `200 OK` → Trả `commissionRatePercent`, `totalGrossVnd`, `totalRefundVnd`, `totalCommissionVnd`, `totalNetPayoutVnd`, `totalPaidOutVnd`, `totalUnsettledNetVnd`, danh sách `settlements` theo từng bãi và `recentLedger`.

#### [ ] 3.19. Xác nhận thanh toán đối soát cho bãi xe (bắt buộc `transferRef` & `Idempotency-Key`)
- `POST {{baseUrl}}/api/v1/super-admin/finance/settlements/{{lotAlphaId}}/settle`
- **Headers:** `Authorization: Bearer {{accountantToken}}`, `Idempotency-Key: SETTLE-ALPHA-20261216-01`
- **Body:**
```json
{
  "transferRef": "VCB-FT261216000981",
  "reason": "Chi trả đối soát doanh thu kỳ hiện tại qua Vietcombank"
}
```
- **Mong đợi:** `200 OK` → `status: "PAID"`, `transferRef: "VCB-FT261216000981"`, `paidAt != null`.
- **Test Idempotency:** Gửi lại **đúng request + đúng `Idempotency-Key`** trên → Trả lại đúng kết quả cũ, **KHÔNG tạo bản ghi thanh toán thứ 2**.

---

### Trung tâm 7: Cấu hình Cổng thanh toán & Mệnh giá nạp ví
#### [ ] 3.20. Lấy cấu hình thanh toán (kèm Header `ETag`)
- `GET {{baseUrl}}/api/v1/super-admin/payments/config`
- **Mong đợi:** `200 OK`, Header `ETag: "<version>"`, gồm `gateways` và `denominations`.

#### [ ] 3.21. Cập nhật cấu hình cổng thanh toán & mệnh giá (Optimistic Locking `If-Match`)
- `PUT {{baseUrl}}/api/v1/super-admin/payments/config`
- **Headers:** `Authorization: Bearer {{adminToken}}`, `If-Match: <version từ 3.20>`
- **Body:**
```json
{
  "gateways": [
    { "code": "VIETQR", "name": "VietQR Napas 24/7", "enabled": true, "feePercent": 0.0, "note": "Miễn phí" },
    { "code": "MOMO", "name": "Ví MoMo", "enabled": true, "feePercent": 1.2, "note": "Phí đối tác" }
  ],
  "denominations": [
    { "pay": 50000, "main": 50000, "bonus": 0, "points": 50, "label": "Cơ bản", "active": true },
    { "pay": 200000, "main": 200000, "bonus": 10000, "points": 220, "label": "Phổ biến", "active": true }
  ],
  "reason": "Điều chỉnh phí cổng MoMo và gói nạp 200k"
}
```
- **Mong đợi:** `200 OK`, `version` tăng thêm `1`.

---

### Trung tâm 8: Ví Trả Sau & Quản lý Công nợ (`S15`)
#### [ ] 3.22. Danh sách tài khoản Ví trả sau
- `GET {{baseUrl}}/api/v1/super-admin/postpaid`
- **Mong đợi:** `200 OK` → Thấy danh sách 6 tài xế kèm hạn mức, dư nợ, trạng thái.

#### [ ] 3.23. Điều chỉnh hạn mức / khóa-mở Ví trả sau (không xóa dư nợ hiện tại — `BE-10`)
- `PATCH {{baseUrl}}/api/v1/super-admin/postpaid/{{driverTuanId}}`
- **Body:**
```json
{
  "creditLimit": 600000,
  "creditStatus": "ACTIVE",
  "reason": "Mở lại Ví trả sau và điều chỉnh hạn mức sau khi xác minh"
}
```
- **Mong đợi:** `200 OK` → `creditLimit: 600000`, `creditUsed` giữ nguyên không bị xóa, ghi `credit_limit_changes` + `audit_logs`.

#### [ ] 3.24. Gửi thông báo nhắc nợ (chống gửi trùng 1 lần/ngày/tài khoản)
- `POST {{baseUrl}}/api/v1/super-admin/postpaid/{{driverHoaId}}/remind`
- **Body:**
```json
{
  "message": "SmartPark nhắc bạn thanh toán dư nợ Ví trả sau quá hạn để tiếp tục sử dụng."
}
```
- **Mong đợi:** Lần 1 → `200 OK` (`sent: true`, có `dedupKey`). Gửi lại lần 2 cùng ngày → `409 VERSION_CONFLICT`.

#### [ ] 3.25. Lịch sử tổng hợp Ví trả sau (Sổ cái + Đổi hạn mức + Thông báo + Audit)
- `GET {{baseUrl}}/api/v1/super-admin/postpaid/{{driverHoaId}}/history`
- **Mong đợi:** `200 OK` → Phân tách rõ `category`: `LEDGER_TXN`, `CREDIT_LIMIT_CHANGE`, `NOTIFICATION`, `ADMIN_AUDIT`.

---

### Trung tâm 9: Chăm sóc Khách hàng & Tranh chấp
#### [ ] 3.26. Danh sách phiếu khiếu nại / tranh chấp
- `GET {{baseUrl}}/api/v1/super-admin/disputes`
- **Mong đợi:** `200 OK`.

#### [ ] 3.27. Tạo phiếu tranh chấp mới (bắt buộc đúng `smartId`, không tự mặc định)
- `POST {{baseUrl}}/api/v1/super-admin/disputes`
- **Body:**
```json
{
  "smartId": "SP-DRV-0001",
  "lotId": "{{lotAlphaId}}",
  "subject": "Kiểm tra lại phí gửi xe ca tối",
  "message": "Khách hàng phản ánh thời gian ra cổng chênh lệch 5 phút"
}
```
- **Mong đợi:** `200 OK` → `status: "OPEN"`, lưu `id` thành `<ticketId>`.

#### [ ] 3.28. Chuyển trạng thái phiếu (`OPEN → IN_PROGRESS → RESOLVED → CLOSED`)
- `PATCH {{baseUrl}}/api/v1/super-admin/disputes/<ticketId>`
- **Body (Bước 1 — tiếp nhận):** `{"status": "IN_PROGRESS", "resolutionNote": "Đang đối chiếu log camera cổng ra"}`
- **Body (Bước 2 — xử lý xong):** `{"status": "RESOLVED", "resolutionNote": "Đã hoàn 10.000đ chênh lệch vào ví khách hàng"}`
- **Body (Bước 3 — đóng phiếu):** `{"status": "CLOSED", "resolutionNote": "Khách hàng đã xác nhận đồng ý đóng phiếu"}`
- **Mong đợi:** Cả 3 bước `200 OK`; sau khi `CLOSED`, mọi nỗ lực mở lại `OPEN` phải bị chặn `422`.

---

### Trung tâm 10: Marketing & Khách hàng Thân thiết (Loyalty)
#### [ ] 3.29. Tổng quan chiến dịch & thành viên Loyalty
- `GET {{baseUrl}}/api/v1/super-admin/marketing`
- **Mong đợi:** `200 OK` → Trả KPI + `campaigns` + `loyaltyMembers`.

#### [ ] 3.30. Tạo chiến dịch khuyến mãi mới
- `POST {{baseUrl}}/api/v1/super-admin/marketing/campaigns`
- **Body:**
```json
{
  "code": "TET2027SALE",
  "title": "Ưu đãi đỗ xe dịp lễ",
  "partnerName": "SmartPark",
  "discountType": "PERCENT",
  "discountValue": 20,
  "maxDiscount": 30000,
  "usageLimit": 500,
  "validDays": 30
}
```
- **Mong đợi:** `200 OK` → Lưu `id` thành `<promoId>`.

#### [ ] 3.31. Cập nhật / Tạm dừng chiến dịch khuyến mãi
- `PATCH {{baseUrl}}/api/v1/super-admin/marketing/campaigns/<promoId>`
- **Body:**
```json
{
  "active": false,
  "discountValue": 15,
  "maxDiscount": 25000,
  "usageLimit": 300
}
```
- **Mong đợi:** `200 OK` → `active: false`.

---

### Trung tâm 11: Giám sát Kỹ thuật & Thiết bị Cổng
#### [ ] 3.32. Tổng quan thiết bị cổng & sự cố đang mở
- `GET {{baseUrl}}/api/v1/super-admin/monitoring`
- **Mong đợi:** `200 OK` → Lưu 1 `<deviceId>` trong danh sách `devices`. Chú ý: không giả lập `latencyMs` nếu chưa có heartbeat thực (`telemetryMode = NO_HARDWARE_TELEMETRY` → `latencyMs: null`).

#### [ ] 3.33. Gửi lệnh điều khiển thiết bị (`PING` / `RESTART` / `SET_DEGRADED` / `SET_MAINTENANCE` / `SET_OFFLINE`)
- `POST {{baseUrl}}/api/v1/super-admin/monitoring/devices/<deviceId>/action`
- **Body (test `PING`):**
```json
{
  "action": "PING",
  "reason": "Kiểm tra kết nối camera cổng vào"
}
```
- **Mong đợi:** `200 OK` → `pendingCommand: "PING_REQUESTED"` (**KHÔNG tự đổi thành `ACTIVE`** khi chưa có heartbeat xác nhận).
- **Body (test báo lỗi `SET_DEGRADED`):** `{"action": "SET_DEGRADED", "reason": "Ảnh ALPR bị mờ"}` → Chuyển `status: "DEGRADED"` và chỉ tạo **tối đa 1 incident `OPEN`** cho thiết bị đó.

#### [ ] 3.34. Ghi nhận Heartbeat thiết bị (xác nhận phục hồi thực tế)
- `POST {{baseUrl}}/api/v1/super-admin/monitoring/devices/<deviceId>/heartbeat`
- **Body:**
```json
{
  "latencyMs": 420,
  "healthy": true,
  "telemetryMode": "SANDBOX_SIMULATED",
  "note": "Thiết bị phản hồi ổn định dưới ngưỡng SLA 3000ms"
}
```
- **Mong đợi:** `200 OK` → `status: "ACTIVE"`, `latencyMs: 420`, `pendingCommand: null`, và tự đóng incident `OPEN` của thiết bị.

---

### Trung tâm 12: Bảo mật, Phiên Đăng Nhập & Nhật ký Kiểm toán
#### [ ] 3.35. Xem nhật ký kiểm toán (`audit_logs`)
- `GET {{baseUrl}}/api/v1/super-admin/audit-logs`
- **Mong đợi:** `200 OK` → Hiển thị đầy đủ các hành động bạn vừa thực hiện ở trên.

#### [ ] 3.36. Danh sách phiên đăng nhập toàn hệ thống (Chỉ `SYS_ADMIN`)
- `GET {{baseUrl}}/api/v1/super-admin/security/sessions`
- **Mong đợi:** `200 OK` → Không lộ token hash hay secret; chọn 1 `<sessionId>` của tài khoản khác (không phải phiên hiện tại của chính bạn).

#### [ ] 3.37. Thu hồi phiên đăng nhập từ xa (Chỉ `SYS_ADMIN`)
- `POST {{baseUrl}}/api/v1/super-admin/security/sessions/<sessionId>/revoke`
- **Body:**
```json
{
  "reason": "Thu hồi phiên đăng nhập nghi ngờ truy cập trái phép"
}
```
- **Mong đợi:** `200 OK` → `revoked: true`. Token của phiên bị thu hồi gọi lại API ngay lập tức bị trả `401`.

---

### Trung tâm 13: Cấu hình Nền tảng & Chế độ Bảo trì
#### [ ] 3.38. Xem chính sách nền tảng (lấy Header `ETag`)
- `GET {{baseUrl}}/api/v1/super-admin/settings/policies`
- **Mong đợi:** `200 OK` → Mặc định khớp `DECISIONS.md`: `commissionRatePercent: 2.0`, `defaultHoldMinutes: 30`, `defaultPostpaidLimitVnd: 500000`, `overdueLockDays: 7`.

#### [ ] 3.39. Cập nhật chính sách nền tảng (Optimistic Locking `If-Match`)
- `PUT {{baseUrl}}/api/v1/super-admin/settings/policies`
- **Headers:** `Authorization: Bearer {{adminToken}}`, `If-Match: <version từ 3.38>`
- **Body:**
```json
{
  "commissionRatePercent": 2.5,
  "defaultHoldMinutes": 30,
  "defaultPostpaidLimitVnd": 500000,
  "overdueLockDays": 7,
  "announcementActive": true,
  "systemAnnouncement": "Hệ thống bảo trì định kỳ lúc 02:00 sáng Chủ Nhật",
  "reason": "Cập nhật thông báo bảo trì cuối tuần"
}
```
- **Mong đợi:** `200 OK`, `version` tăng thêm `1`.

#### [ ] 3.40. Xem & Bật/Tắt chế độ bảo trì toàn hệ thống
- Xem: `GET {{baseUrl}}/api/v1/super-admin/settings/maintenance`
- Bật/Tắt: `POST {{baseUrl}}/api/v1/super-admin/settings/maintenance`
```json
{
  "enabled": false,
  "reason": "Kết thúc bảo trì, mở lại vận hành bình thường"
}
```
- **Mong đợi:** `200 OK`.

---

## PHẦN 4 — SMARTPARK PARTNER (Chủ Bãi / Quản Lý / Bảo Vệ — `/api/v1/partner/lots/**`)

*Gắn Header `Authorization: Bearer {{ownerAlphaToken}}` (hoặc `managerAlphaToken` / `guardAlphaToken` tùy quyền).*

### 4.1. Không gian làm việc, Sức chứa & Năng lực bãi
#### [ ] 4.1. Danh sách các bãi xe tài khoản được phân quyền
- `GET {{baseUrl}}/api/v1/partner/lots`
- **Mong đợi:** `200 OK` → Với `ownerAlphaToken`: thấy 3 bãi (Cầu Giấy, Horizon, Nghĩa Đô).

#### [ ] 4.2. Chi tiết Workspace của 1 bãi xe
- `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/workspace`
- **Mong đợi:** `200 OK` → Trả `lotType`, `operatingMode`, `uiPreset`, `actorRoles`, `enabledCapabilities`, `allowedActions`, `capacity`.

#### [ ] 4.3. Xem nhanh sức chứa live của bãi
- `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/capacity`
- **Mong đợi:** `200 OK` → `totalCapacity`, `totalPresent`, `totalHeld`, `totalAvailable`.

#### [ ] 4.4. Xem & Cập nhật cấu hình năng lực từ phía Chủ bãi (`OWNER`)
- Xem: `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/capabilities` *(lấy `ETag`)*
- Sửa: `PATCH {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/capabilities` *(Header `If-Match: <ETag>`, **lưu ý:** Chủ bãi chỉ đổi được `operatingMode`/`uiPreset`/`capabilities`, **KHÔNG được đổi `lotType`**)*
```json
{
  "operatingMode": "AUTOMATED",
  "uiPreset": "STANDARD",
  "capabilities": { "PHOTO_CAPTURE": true },
  "reason": "Bật chụp ảnh minh chứng tại cổng vào"
}
```
- **Mong đợi:** `200 OK`, `configVersion` tăng lên.

---

### 4.2. Nghiệp vụ Cổng Vào / Thanh Toán / Cổng Ra 2 Bước (`PAID !== EXITED`)
#### [ ] 4.5. Danh sách phiên gửi xe tại bãi
- `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/sessions`
- **Mong đợi:** `200 OK`.

#### [ ] 4.6. Ghi nhận xe vào bãi (Check-in)
- `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/sessions/entry` *(dùng được cả `guardAlphaToken`)*
- **Body:**
```json
{
  "plate": "30K-888.99",
  "vehicleType": "CAR",
  "parkingNote": "Khu B2 gần thang máy"
}
```
- **Mong đợi:** `200 OK` → `status: "ACTIVE"`, lưu `id` thành `<newSessionId>`, `present` tăng thêm 1. *(Gửi lại cùng biển số `30K-888.99` khi đang `ACTIVE` phải bị chặn chống trùng xe!)*

#### [ ] 4.7. Bước 1 Ra Cổng — Xác thực Biển số + QR & Thu phí (`PAID`)
- `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/sessions/<newSessionId>/pay`
- **Body (bắt buộc đối chiếu Biển số ra + mã QR SmartPass hoặc QR Vé lượt `ticketQrCode`):**
```json
{
  "exitPlate": "30K-888.99",
  "qrToken": "<mã SP-TKT-... nhận ở bước 4.6 hoặc SP-QR-... từ bước 5.7>"
}
```
- **Mong đợi:** `200 OK` → `status: "PAID"`, `exitQrVerified: true`, `paidAt != null`, **nhưng `exitAt` vẫn `null` và xe vẫn đang tính trong bãi (`PAID !== COMPLETED`)**. *(Nếu lệch biển số → `422`; thiếu/sai/hết hạn QR → `422`; dùng lại QR cũ → `409`; xe bật khóa chống trộm → `403`!)*

#### [ ] 4.8. Bước 2 Ra Cổng — Đối chiếu Biển số & Xác nhận xe đã qua barie (`COMPLETED`)
- `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/sessions/<newSessionId>/exit`
- **Body:**
```json
{
  "exitPlate": "30K-888.99"
}
```
- **Mong đợi:** `200 OK` → `status: "COMPLETED"`, `exitAt != null`, `present` giảm 1, `available` tăng 1.

---

### 4.3. Quản lý Cư dân, Gói dịch vụ & Nhân sự bãi
#### [ ] 4.9. Cư dân & Thu phí định kỳ
- Xem: `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/residents`
- Thêm mới: `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/residents`
```json
{
  "roomCode": "P1205",
  "residentName": "Ngô Thanh Tùng",
  "plate": "29D2-556.78",
  "vehicleType": "MOTORBIKE",
  "monthlyFee": 120000
}
```
- Thu phí tháng: `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/residents/billing/<billingId>/collect`
- **Mong đợi:** `200 OK` → `status: "PAID"`.

#### [ ] 4.10. Gói dịch vụ / Vé tháng
- Xem: `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/services`
- Tạo gói: `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/services`
```json
{
  "name": "Vé tháng ô tô ca hành chính",
  "vehicleType": "CAR",
  "price": 1200000,
  "validDays": 30
}
```
- Cập nhật giá / bật tắt: `PATCH {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/services/<planId>`
```json
{ "price": 1250000, "active": true }
```

#### [ ] 4.11. Nhân sự tại bãi (Quản lý / Bảo vệ)
- Xem: `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/staff`
- Thêm nhân sự: `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/staff`
```json
{
  "fullName": "Trần Văn Kiên",
  "email": "kien.guard@smartpark.local",
  "phone": "0977112233",
  "role": "GUARD"
}
```
- Đổi trạng thái: `PATCH {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/staff/<roleGrantId>`
```json
{ "status": "SUSPENDED" }
```

---

### 4.4. Tài chính Bãi xe, Đối soát & Nạp hộ Ví Khách hàng (`A20-A27`)
#### [ ] 4.12. Xem tổng quan tài chính, doanh thu & kỳ đối soát của bãi
- `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/finance`
- **Mong đợi:** `200 OK` → Trả `parkingRevenueVnd`, `residentRevenueVnd`, `assistedTopupCashVnd`, `pendingSettlementVnd`, `paidSettlementVnd`, `settlements`, `recentAssistedTopups`.

#### [ ] 4.13. Nạp hộ Ví Khách hàng bằng tiền mặt tại quầy (chống nạp trùng `Idempotency-Key`)
- `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/finance/assisted-topup`
- **Headers:** `Authorization: Bearer {{ownerAlphaToken}}`, `Idempotency-Key: TOPUP-ALPHA-001`
- **Body:**
```json
{
  "recipientSmartId": "SP-DRV-0001",
  "amount": 200000,
  "note": "Thu tiền mặt nạp hộ ca sáng tại cổng 1"
}
```
- **Mong đợi:** `200 OK` → Cộng `+200.000 ₫` vào `wallets.main_balance`, ghi sổ cái `wallet_transactions` (`idempotentReplay: false`). Gửi lại đúng `Idempotency-Key` trên → `idempotentReplay: true`, **không cộng tiền lần 2**.

---

### 4.5. Thiết bị Cổng & Hỗ trợ Đối tác (`A36-A42`)
#### [ ] 4.14. Xem danh sách thiết bị cổng của bãi (không giả lập độ trễ)
- `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/devices`
- **Mong đợi:** `200 OK` → Trả `hasLiveHardwareTelemetry`, `devices` (lấy `<deviceId>`).

#### [ ] 4.15. Gửi lệnh điều khiển thiết bị tại bãi (`PING` / `RESTART` / `SET_DEGRADED` / `SET_MAINTENANCE`)
- `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/devices/<deviceId>/action`
- **Body:**
```json
{
  "action": "PING",
  "reason": "Kiểm tra kết nối camera cổng vào"
}
```
- **Mong đợi:** `200 OK` → `pendingCommand: "PING_REQUESTED"` (không tự giả `ACTIVE`).

#### [ ] 4.16. Xem & Gửi yêu cầu hỗ trợ kỹ thuật / đối soát tới SmartPark Control
- Xem: `GET {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/support`
- Gửi mới: `POST {{baseUrl}}/api/v1/partner/lots/{{lotAlphaId}}/support`
```json
{
  "subject": "Hỗ trợ đối soát doanh thu kỳ tháng 12",
  "message": "Nhờ bộ phận kế toán kiểm tra giúp khoản đối soát tại bãi Cầu Giấy"
}
```
- **Mong đợi:** `200 OK` → Lưu vào `support_tickets`, bên Control gọi `GET /api/v1/super-admin/disputes` thấy ngay.

---

## PHẦN 5 — SMARTPARK GO (Ứng Dụng Tài Xế — `/api/v1/me/**`)

*Gắn Header: `Authorization: Bearer {{goToken}}`.*

#### [ ] 5.1. Hồ sơ cá nhân
- `GET {{baseUrl}}/api/v1/me/profile`
- **Mong đợi:** `200 OK` → Thông tin tài xế Nguyễn Minh An (`SP-DRV-0001`).

#### [ ] 5.2. Dashboard tổng hợp (Ví + Xe + Phiên gửi + Đặt chỗ + Sổ cái)
- `GET {{baseUrl}}/api/v1/me/dashboard`
- **Mong đợi:** `200 OK` → Lấy 1 `<vehicleId>` (xe của An) và `<activeSessionId>` (nếu có) để dùng cho các bước dưới.

#### [ ] 5.3. Nạp tiền vào Ví chính
- `POST {{baseUrl}}/api/v1/me/wallet/topup`
- **Body:**
```json
{
  "amount": 200000,
  "channel": "VIETQR"
}
```
- **Mong đợi:** `200 OK` → `mainBalance` tăng thêm `200000`, thêm dòng giao dịch mới trong `transactions` (sổ cái append-only).

#### [ ] 5.4. Đặt chỗ trước tại bãi xe (`HELD`)
- `POST {{baseUrl}}/api/v1/me/reservations`
- **Body:**
```json
{
  "lotId": "{{lotAlphaId}}",
  "vehicleId": "<vehicleId lấy ở 5.2>",
  "arrivalInMinutes": 25
}
```
- **Mong đợi:** `200 OK` → Thêm bản ghi đặt chỗ `CONFIRMED`, sức chứa `held` của bãi tăng 1.

#### [ ] 5.5. Thanh toán phiên gửi xe bằng Ví
- `POST {{baseUrl}}/api/v1/me/sessions/<activeSessionId>/pay`
- **Mong đợi:** `200 OK` → Phiên chuyển sang `PAID`, trừ tiền ví đúng sổ cái (xe vẫn cần xác nhận ra cổng ở Partner).

#### [ ] 5.6. Quản lý Phương tiện cá nhân (Thêm / Khóa chống trộm / Xóa)
- **Thêm xe:** `POST {{baseUrl}}/api/v1/me/vehicles`
```json
{
  "plate": "30H-774.21",
  "vehicleType": "CAR"
}
```
- **Bật khóa chống trộm:** `PATCH {{baseUrl}}/api/v1/me/vehicles/<newVehicleId>/theft-lock`
```json
{ "theftLocked": true }
```
- **Xóa xe:** `DELETE {{baseUrl}}/api/v1/me/vehicles/<newVehicleId>`
- **Mong đợi:** Cả 3 bước `200 OK`, danh sách `vehicles` cập nhật ngay trong DB.

#### [ ] 5.7. Sinh mã SmartPass QR động (hiệu lực 60 giây, dùng 1 lần chống replay)
- `POST {{baseUrl}}/api/v1/me/smartpass-qr`
- **Mong đợi:** `200 OK` → Trả `qrToken` (`SP-QR-...`), `ttlSeconds: 60`, `expiresAt`. Dùng mã này để đưa bảo vệ quét tại bước 4.7 ở cổng Partner!

#### [ ] 5.8. Bật / Tắt tự động trừ ví khi ra cổng (Auto-Pay)
- `PATCH {{baseUrl}}/api/v1/me/wallet/auto-pay`
- **Body:**
```json
{ "enabled": true }
```
- **Mong đợi:** `200 OK` → `wallet.oneTapEnabled = true` lưu trực tiếp vào PostgreSQL + ghi `audit_logs`.

#### [ ] 5.9. Lưu ghi chú vị trí đỗ xe (Find My Car)
- `PATCH {{baseUrl}}/api/v1/me/sessions/<activeSessionId>/note`
- **Body:**
```json
{ "note": "Hầm B2 • Cột C08" }
```
- **Mong đợi:** `200 OK` → Cập nhật `parking_sessions.parking_note` (user khác gọi sẽ nhận `404`).

#### [ ] 5.10. Hủy đặt chỗ & giải phóng suất giữ (`RELEASED`)
- `DELETE {{baseUrl}}/api/v1/me/reservations/<reservationId>`
- **Mong đợi:** `200 OK` → Đặt chỗ chuyển `CANCELLED` và `capacity_holds` chuyển `RELEASED` (`-1 held`).

---

## PHẦN 6 — BỘ TEST TIÊU CỰC (BẢO MẬT, PHÂN QUYỀN, CHỐNG TRÙNG & VALIDATION)

Chạy hết 12 case này để xác nhận Backend **không có lỗ hổng nghiệp vụ & bảo mật**:

| # | Kịch bản kiểm thử | Request trong Postman | Mã HTTP & Kết quả bắt buộc |
|---|---|---|---|
| [ ] N1 | Không gửi Token | `GET /api/v1/super-admin/finance/overview` (bỏ Header `Authorization`) | `401 UNAUTHORIZED` |
| [ ] N2 | Sai cổng đăng nhập (Tài xế đăng nhập vào cổng Control) | `POST /api/v1/auth/login` (`driver.dev@smartpark.local`, `portal: "CONTROL"`) | `403 FORBIDDEN` |
| [ ] N3 | Đăng nhập Control thiếu mã 2FA | `POST /api/v1/auth/login` (`admin.dev@smartpark.local`, bỏ `totpCode`) | `401` / `403` (bắt buộc 2FA) |
| [ ] N4 | `SYS_SUPPORT` vượt quyền xem phiên đăng nhập bảo mật | `GET /api/v1/super-admin/security/sessions` với `{{supportToken}}` | `403 FORBIDDEN` |
| [ ] N5 | `SYS_SUPPORT` vượt quyền thanh toán đối soát tài chính | `POST /api/v1/super-admin/finance/settlements/{{lotAlphaId}}/settle` với `{{supportToken}}` | `403 FORBIDDEN` |
| [ ] N6 | `OWNER` bãi Alpha truy cập chéo bãi Beta (`lotBetaId`) | `GET /api/v1/partner/lots/{{lotBetaId}}/workspace` với `{{ownerAlphaToken}}` | `403 FORBIDDEN` (Cách ly tenant) |
| [ ] N7 | `GUARD` cố sửa cấu hình năng lực bãi | `PATCH /api/v1/partner/lots/{{lotAlphaId}}/capabilities` với `{{guardAlphaToken}}` | `403 FORBIDDEN` |
| [ ] N8 | `OWNER` cố tự đổi `lotType` bãi xe | `PATCH /api/v1/partner/lots/{{lotAlphaId}}/capabilities` với `{{ownerAlphaToken}}`, gửi `"lotType": "PUBLIC"` | `403 FORBIDDEN` (Chỉ `SYS_ADMIN`) |
| [ ] N9 | Gửi sai `If-Match` version (Optimistic Lock) | `PUT /api/v1/super-admin/settings/policies` với Header `If-Match: 999` | `409 VERSION_CONFLICT` |
| [ ] N10 | Thanh toán đối soát thiếu mã giao dịch ngân hàng (`transferRef`) | `POST /api/v1/super-admin/finance/settlements/{{lotAlphaId}}/settle` với `{"transferRef": ""}` | `422 VALIDATION_ERROR` |
| [ ] N11 | Giảm sức chứa thấp hơn lượng xe đang gửi + giữ chỗ | `PATCH /api/v1/super-admin/lots/{{lotAlphaId}}/capacity` với `newCapacity: 0` | `422 VALIDATION_ERROR` |
| [ ] N12 | Gửi nhắc nợ cho tài xế không có dư nợ (`driverAnId`) hoặc gửi lặp lần 2 trong ngày | `POST /api/v1/super-admin/postpaid/{{driverAnId}}/remind` | `422 VALIDATION_ERROR` (dư nợ = 0) / `409 VERSION_CONFLICT` (gửi trùng ngày) |
| [ ] N13 | Tạo khuyến mãi vượt quá 100% | `POST /api/v1/super-admin/marketing/campaigns` với `discountType: "PERCENT", discountValue: 150` | `422 VALIDATION_ERROR` |
| [ ] N14 | Đóng phiếu tranh chấp (`CLOSED`) rồi cố mở lại `OPEN` | `PATCH /api/v1/super-admin/disputes/<closedTicketId>` với `{"status": "OPEN"}` | `422 VALIDATION_ERROR` |
| [ ] N15 | Gửi lệnh thiết bị không hợp lệ | `POST /api/v1/super-admin/monitoring/devices/<deviceId>/action` với `{"action": "FORCE_ACTIVE"}` | `422 VALIDATION_ERROR` |
| [ ] N16 | Phí cổng thanh toán âm | `PUT /api/v1/super-admin/payments/config` với `feePercent: -1.0` | `422 VALIDATION_ERROR` |

---

## GHI CHÚ HẠ TẦNG CHƯA CÓ KHI TEST LOCAL
- **Thiết bị cổng vật lý (ALPR / Barie):** Môi trường local chưa kết nối phần cứng thật, nên `GET /monitoring` hiển thị rõ `hasLiveHardwareTelemetry: false` và chỉ cập nhật độ trễ khi bạn tự gọi `POST .../heartbeat` (chế độ `SANDBOX_SIMULATED`).
- **Ngân hàng & SMTP/SMS thật:** Mật khẩu tạm khi tạo đối tác/nhân sự mới được sinh ngẫu nhiên an toàn (`SecureRandom`) và hash thẳng vào DB (không trả lộ trong API); đối soát cần bạn tự nhập mã bút toán chuyển khoản `transferRef` thật từ ngân hàng.
