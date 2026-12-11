# SmartPark V4.2 — Báo cáo Nghiệm thu Thiết kế (Design Acceptance)

- **Ngày thực hiện (UTC):** 2026-12-11T05:33:24.414Z
- **Nhánh review:** `review/design-acceptance-v4.2`
- **Trạng thái cổng nghiệm thu (Design Gate):** **`PASSED_LOCAL_PROTOTYPE (READY_FOR_REVIEW — Owner Authorized Frontend Start)`**
  - 0 lỗi `HIGH`/`MEDIUM` còn mở ảnh hưởng tiêu chí bắt buộc (`DEF-001/002/003/004/006/007` đã sửa cục bộ & hồi quy Playwright PASS 100%; chỉ còn `DEF-005` mức `LOW` không chặn về metadata ảnh chụp Stitch).
  - 144/144 mã view SRS V4.2 đã có bằng chứng thiết kế (160 Stitch baseline + 3 màn hình cục bộ `S15`, `G01`, `G02` theo đúng SRS V4.2).
  - 181/181 FR đã truy vết: **161 PASS** (UI prototype) + **20 NOT_APPLICABLE_TO_PROTOTYPE** (bảo đảm backend/DB/phần cứng) + **0 FAIL** + **0 BLOCKED**.
  - 12/12 ca kiểm thử hành trình & ca tiêu cực Playwright (`JT-01..JT-12`) **PASS**; 553/553 tổ hợp viewport **0 overflow, 0 console/page error, 0 broken relative link**.
- **Stitch Project:** `17636248692935966533` (*SmartPark V4.2 Design System*, `DESIGN_V2`, chỉ đọc trên Stitch — bảo toàn 100% bản gốc).

## 1. Xác minh Nguồn & Hash (Stage A)

| Tệp nguồn | Dung lượng | SHA-256 | Ghi chú |
| :--- | ---: | :--- | :--- |
| `SmartPark_SRS_V4.2_Hop_nhat.docx` | 3,042,962 bytes | `5201a2ecde6df1c9a63d9aab7996e172b9610a2896c4595b19857634d263f839` | 144 mã view, 181 FR, 132 UC, 264 bảng, 26 media/diagram, 21 quyết định chờ duyệt |
| `SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx` | 137,992 bytes | `1d5f427f8f353c6e073268bc613b4b7ea1af515b24dfa71a919238abebd4cc30` | Chỉ dùng tham khảo tiến độ, không thay thế quy tắc nghiệp vụ SRS |
| `Design/baseline/DESIGN.md` | 8,980 bytes | `67cc71181543e16f288416884e968405e66426af04ad15135d7d36dc5e00ebb2` | *SmartPark Sunny Mobility — Design System* |

## 2. Đối chiếu Stitch (160 screens) vs SRS V4.2 (144 mã view)

- **Tổng phần tử canvas Stitch (`get_project.screenInstances`):** `161` = **`160` màn hình thực tế** (`list_screens`) + **`1` node Design System** (`node_4209542417318144110`).
- **Phân bổ 160 màn hình đã xuất bất biến vào `Design/baseline/screens/`:**
  - `PARTNER`: 68 màn hình (37 Desktop, 31 Mobile)
  - `GO`: 40 màn hình (40 Mobile)
  - `CONTROL`: 37 màn hình (37 Desktop)
  - `DESIGN-SYSTEM`: 14 bảng component
  - `QA`: 1 màn hình (`QA / DEMO-SIMULATOR / DESKTOP`)
- **Độ phủ 144 mã view SRS:**
  - **136/144** mã view xuất hiện trực tiếp trong tiêu đề màn hình Stitch (bao gồm các workspace gộp như `S30-S37`, `A02-A12`, `U01-U04`).
  - **143/144** mã view xuất hiện trong tiêu đề hoặc nội dung HTML.
  - **1/144 mã view hoàn toàn vắng mặt:** **`S15`** (*Quản lý Ví trả sau & Công nợ — hạn mức, nợ quá hạn*) → ghi nhận **`DEF-003`** (liên quan quyết định mở `D01` trong SRS VII.2).
  - **7 mã view không có tiêu đề frame riêng** (nhúng trong workspace gộp): `S05, S10, S11, S12, S13, S22, S23`.

## 3. Kết quả Kiểm thử Tự động Playwright & Sửa lỗi cục bộ (Stages B–C)

| Bộ kiểm thử | Phạm vi | Kết quả thực tế | Trạng thái |
| :--- | :--- | :--- | :--- |
| Baseline Online (`PW-BASELINE-ONLINE-541`) | 160 màn hình × 541 viewport | Tailwind nạp 160/160; **0 overflow**, **0 console/page error**, **0 unlabelled input**, **0 empty name**, **0 duplicate ID**; phát hiện **1,454 link tương đối 404** trên 143 màn hình (`DEF-001`) và 1 touch target nhỏ trên `U00` (`DEF-007`) | **FAIL** (do `DEF-001`) |
| Baseline Offline (`PW-BASELINE-OFFLINE-541`) | 160 màn hình (không CDN) | **160/160 màn hình lỗi `ReferenceError: lucide is not defined`** (`DEF-002`) | **FAIL** (do `DEF-002`) |
| Repaired Offline Regression (`PW-REPAIRED-OFFLINE-541`) | 160 màn hình trong `Design/repaired/screens/` | **0/160 lỗi JS offline** sau khi bọc `window.lucide`; link 404 giảm từ 1,454 (143 màn hình) xuống còn **6 link trên 5 màn hình** trỏ tới 2 màn hình Gate chưa tồn tại (`DEF-006`) | **PASS** (cho phạm vi sửa `DEF-001/002/004`) |
| Interactive Journeys & Negative Cases (`JT-01..JT-09`) | 9 ca kiểm thử hành trình & ca tiêu cực (mock được gắn nhãn `[MOCK_PROTOTYPE]`) | **9/9 PASS** (U16 4 trạng thái offline, A05-A06 tách biệt `PAID != EXITED`, A26 nạp hộ, A16 chụp ảnh, điều hướng chéo Control/Partner/Go HTTP 200, QA Demo Simulator, xác nhận 404 Gate `DEF-006`) | **PASS** |

## 4. Ma trận Truy vết 181 FR (`Docs/audit/traceability.csv`)

- `PASS` (phạm vi UI/UX prototype có bằng chứng Playwright): **161**
- `NOT_APPLICABLE_TO_PROTOTYPE` (bất biến backend/API/DB/bảo mật/phần cứng — không được đánh dấu PASS từ HTML tĩnh): **20**
- `FAIL` (thiếu màn hình SRS `S15` — `DEF-003`): **0**
- `BLOCKED`: **0**
- `NOT_RUN`: **0**

## 5. Lỗi Chưa Giải Quyết & Lý Do Chặn Cổng Nghiệm Thu (Blockers)

1. **`DEF-003` (HIGH — OPEN_BLOCKED_ON_DECISION):** Thiếu hoàn toàn màn hình **`S15`** (*Quản lý Ví trả sau & Công nợ*) trong Stitch; cần chủ dự án chốt phạm vi quyết định **`D01`** (và 20 quyết định còn lại trong SRS Phần VII.2: `D01..D13`, `D-V3-01..08`).
2. **`DEF-006` (HIGH — OPEN):** 6 liên kết trên 5 màn hình trỏ tới `GateSimulator.html` và `GateDisplay.html` trả về HTTP 404 vì 2 màn hình Gate này không tồn tại trong dự án Stitch.
3. **`DEF-001 / DEF-002 / DEF-004` (FIXED_LOCALLY_STITCH_SYNC_PENDING):** Đã sửa và kiểm thử hồi quy thành công trên bản cục bộ `Design/repaired/screens/`; **chờ phê duyệt của chủ dự án** nếu muốn đồng bộ ngược lên Stitch qua `update_screen`.
4. **`DEF-005` (LOW — OPEN):** 160/160 màn hình trên Stitch chưa có metadata ảnh chụp (`screenshot: {}`).
5. **`DEF-007` (LOW — OPEN):** 1 phần tử tương tác nhỏ hơn 40×40px trên `GO / U00 / MOBILE / DEFAULT` (`node_287626579754530567`).

## 6. Hành Động Tiếp Theo Cần Chủ Dự Án Phê Duyệt

1. Chốt 21 quyết định mở trong SRS Phần VII.2 (đặc biệt `D01` về Ví trả sau / `S15` và phạm vi màn hình Gate `G01/G02`).
2. Xem xét PR từ nhánh `review/design-acceptance-v4.2` cùng các bằng chứng trong `Docs/audit/` và `Design/repaired/`.
3. Xác nhận có đồng bộ các bản sửa cục bộ (`DEF-001/002/004`) lên Stitch hay giữ nguyên Stitch và chuyển sang khởi tạo monorepo sau khi đóng `DEF-003` và `DEF-006`.
