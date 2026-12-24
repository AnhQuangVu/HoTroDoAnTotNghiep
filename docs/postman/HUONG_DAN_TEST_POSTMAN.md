# Hồ sơ kiểm thử API bằng Postman

Bố cục theo các loại tài liệu kiểm thử của ISO/IEC/IEEE 29119-3 (kế hoạch, đặc tả ca, dữ liệu, nhật ký, báo cáo sự cố, báo cáo tổng kết), rút gọn cho quy mô đồ án.

| Mục | Nội dung |
|---|---|
| Dự án | Hệ thống hỗ trợ thực hiện và bảo vệ đồ án tốt nghiệp |
| Đối tượng kiểm thử | REST API backend, phiên bản 0.1.0 (khung) |
| Ngày lập | 12/12/2026 |
| Người kiểm thử | ……………… |
| Người duyệt | ……………… |

Tệp đi kèm trong thư mục này: `DATN.postman_collection.json`, `DATN_Local.postman_environment.json`, `mau.txt`.

## 1. Kế hoạch kiểm thử

### 1.1 Mục tiêu
Xác nhận đăng nhập, phiên làm việc và chuyển vai trò đúng theo NFR-02, NFR-03; xác nhận mọi API nghiệp vụ đã khai báo đều phản hồi đúng dạng.

### 1.2 Phạm vi
- **Trong phạm vi:** 6 API `/api/auth` (kiểm thử chức năng); 3 API đợt đồ án (chức năng và phân quyền); 39 API nghiệp vụ còn lại (chỉ kiểm thử khói: trả 501 đúng dạng).
- **Ngoài phạm vi:** quy tắc nghiệp vụ (chưa cài đặt), giao diện React, hiệu năng (NFR-04), AI, MinIO, HTTPS.

### 1.3 Cách tiếp cận
Kiểm thử hộp đen qua HTTP, mức hệ thống; kỹ thuật phân lớp tương đương (đúng/sai/thiếu dữ liệu), giá trị biên (5 và 6 lần sai mật khẩu) và chuyển trạng thái (đăng nhập → đăng xuất → dùng lại token). Mỗi request có script tự kiểm tra.

### 1.4 Môi trường
| Thành phần | Giá trị |
|---|---|
| Backend | http://localhost:8081, JDK 17+ |
| CSDL | PostgreSQL 16 (pgvector) qua `docker compose` |
| Công cụ | Postman (bản desktop) hoặc Newman |

### 1.5 Điều kiện bắt đầu và kết thúc
- **Bắt đầu:** backend khởi động được, có dữ liệu mẫu, đã nhập collection và environment.
- **Kết thúc:** chạy hết ca; không còn lỗi nghiêm trọng về đăng nhập, phân quyền.

### 1.6 Rủi ro
- Bộ đếm sai mật khẩu nằm trong bộ nhớ: chạy lại trong 15 phút thì TC15 trả 429 sớm. Khởi động lại backend trước khi chạy lại.
- Token hết hạn sau 30 phút: chạy collection từ đầu.

## 2. Thủ tục thực hiện
### 2.1 Chạy bằng Postman
1. Khởi động hệ thống (xem [HUONG_DAN_API_DOCS.md](../api-docs/HUONG_DAN_API_DOCS.md), mục 1).
2. **Import** hai tệp `.json` trong thư mục này.
3. Chọn environment **ĐATN - Local** ở góc trên bên phải.
4. Với request tải tệp (`/api/upload`), nếu Postman báo thiếu tệp thì chọn lại `mau.txt` ở tab Body.
5. Chuột phải collection → **Run** → giữ đúng thứ tự → **Run**.
6. Xem kết quả, bấm **Export Results** để lưu làm minh chứng.

### 2.2 Chạy bằng dòng lệnh (Newman)

```bash
npm install -g newman
cd docs/postman
newman run DATN.postman_collection.json -e DATN_Local.postman_environment.json --working-dir .
```

### 2.3 Script dùng trong collection
Tự lưu token sau đăng nhập:

```javascript
const d = pm.response.json().data;
if (d && d.token) pm.environment.set("token", d.token);
if (d && d.refreshToken) pm.environment.set("refreshToken", d.refreshToken);
```

Kiểm tra mã và dạng phản hồi:

```javascript
pm.test("Mã trạng thái 200", () => pm.response.to.have.status(200));
pm.test("Đúng dạng phản hồi {ok, message}", () => pm.expect(pm.response.json()).to.have.property("ok", true));
```

## 3. Dữ liệu kiểm thử
| Dữ liệu | Giá trị | Dùng cho |
|---|---|---|
| Tài khoản hai vai trò | BCN01 / 123456 | TC01, TC04–TC14, TC16 |
| Email sinh viên | khoi.nm@sv.edu.vn / 123456 | TC02 |
| Tài khoản thử khóa | 22A1001D0102 / saimatkhau | TC15 |
| Tệp tải lên | mau.txt | TC16 (upload) |

Đưa CSDL về ban đầu: `docker compose down -v` rồi `docker compose up -d` (xóa toàn bộ dữ liệu cục bộ).

## 4. Đặc tả ca kiểm thử
| Mã | Tên | Tiền điều kiện | Request | Dữ liệu | Mong đợi |
|---|---|---|---|---|---|
| TC01 | Đăng nhập đúng | Có dữ liệu mẫu | POST `/api/auth/login` | `{"identity": "BCN01", "password": "123456"}` (không token) | 200 |
| TC02 | Đăng nhập bằng email | Có dữ liệu mẫu | POST `/api/auth/login` | `{"identity": "khoi.nm@sv.edu.vn", "password": "123456"}` (không token) | 200 |
| TC03 | Bỏ trống tài khoản, mật khẩu | Không | POST `/api/auth/login` | `{}` (không token) | 422 |
| TC04 | Xem thông tin khi có token | TC01 đạt | GET `/api/auth/me` | — | 200 |
| TC05 | Xem thông tin không token | Không | GET `/api/auth/me` | — (không token) | 401 |
| TC06 | Chuyển sang vai trò đang có | TC01 đạt | POST `/api/auth/switch-role` | `{"role":"GV"}` | 200 |
| TC07 | Chuyển sang vai trò không có | TC01 đạt | POST `/api/auth/switch-role` | `{"role":"ADMIN"}` | 403 |
| TC08 | Làm mới access token | TC01 đạt | POST `/api/auth/refresh` | `{"refreshToken":"{{refreshToken}}"}` (không token) | 200 |
| TC09 | Refresh token sai | Không | POST `/api/auth/refresh` | `{"refreshToken":"abc"}` (không token) | 401 |
| TC10 | Mật khẩu mới dưới 8 ký tự | TC01 đạt | POST `/api/auth/change-password` | `{"old_password":"123456","new_password":"abc"}` | 422 |
| TC11 | Sai mật khẩu hiện tại | TC01 đạt | POST `/api/auth/change-password` | `{"old_password":"saisai","new_password":"matkhaumoi1"}` | 422 |
| TC12 | Đăng xuất | TC01 đạt | POST `/api/auth/logout` | — | 200 |
| TC13 | Dùng token sau khi đăng xuất | TC12 đạt | GET `/api/auth/me` | — | 401 |
| TC14 | Refresh token sau khi đăng xuất | TC12 đạt | POST `/api/auth/refresh` | `{"refreshToken":"{{refreshToken}}"}` (không token) | 401 |
| TC15 | Khóa đăng nhập khi sai nhiều lần | Chưa sai lần nào trong 15 phút | POST `/api/auth/login` ×6 | 22A1001D0102 / saimatkhau | Lần 1–5: 401; lần 6: 429 |
| TC16 | Kiểm thử khói API nghiệp vụ | Đăng nhập BCN01 | Mọi API ngoài `/api/auth` | Body `{}` | 501, `ok=false` |

### 4.1 Đợt đồ án (chạy theo thứ tự)
TC21 tạo đợt mới và đợt đó trở thành **đợt hiện tại**; chỉ chạy trên cơ sở dữ liệu thử.

| Mã | Tên | Request | Mong đợi |
|---|---|---|---|
| TC17 | Giáo vụ đăng nhập | POST `/api/auth/login` | 200 |
| TC18 | Xem danh sách đợt | GET `/api/cohorts` | 200 |
| TC19 | Năm học sai dạng | POST `/api/admin/cohorts` | 422 |
| TC20 | Ngày kết thúc trước ngày bắt đầu | POST `/api/admin/cohorts` | 422 |
| TC21 | Giáo vụ mở đợt mới | POST `/api/admin/cohorts` | 200 |
| TC22 | Ngày bắt đầu không sau đợt hiện tại | POST `/api/admin/cohorts` | 422 |
| TC23 | Giáo vụ đặt mốc hạn bảo vệ | POST `/api/admin/cohort` | 200 |
| TC24 | Gửi yêu cầu không có thay đổi | POST `/api/admin/cohort` | 422 |
| TC25 | Giáo vụ không được sửa trọng số | POST `/api/admin/cohort` | 403 |
| TC26 | Quản trị viên đăng nhập | POST `/api/auth/login` | 200 |
| TC27 | Quản trị viên không được mở đợt | POST `/api/admin/cohorts` | 403 |
| TC28 | Tổng trọng số khác 100% | POST `/api/admin/cohort` | 422 |
| TC29 | Quản trị viên lưu trọng số | POST `/api/admin/cohort` | 200 |
| TC30 | Sinh viên đăng nhập | POST `/api/auth/login` | 200 |
| TC31 | Sinh viên không được mở đợt | POST `/api/admin/cohorts` | 403 |

## 5. Ma trận truy vết
| Yêu cầu | Nội dung | Ca kiểm thử |
|---|---|---|
| NFR-02 | Mật khẩu băm, vé truy cập tối đa 30 phút, thu hồi được | TC01–TC05, TC08–TC15 |
| NFR-03 | Một người nhiều vai trò, kiểm tra quyền theo vai trò | TC01, TC06, TC07 |
| FR-02.3 | Giáo vụ Khoa mở đợt, đặt mốc hạn | TC17–TC25, TC27, TC31 |
| FR-01.4 | Quản trị viên cấu hình trọng số | TC25, TC26, TC28, TC29 |
| Khung API | Đủ địa chỉ, phản hồi thống nhất | TC16 |

Chưa truy vết được: thời hạn đúng 30 phút và quyền theo từng đề tài, hội đồng (cần ca bổ sung khi cài đặt nghiệp vụ).

## 6. Nhật ký kiểm thử
**Lần chạy 1:** 12/12/2026, Claude (trợ lý AI) chạy bằng Newman trên máy của nhóm với PostgreSQL tạm **không có pgvector**, không qua `docker compose`. Người kiểm thử cần chạy lại trên môi trường ở mục 1.4.

| Ca | Mã nhận được | Kết quả lần 1 | Kết quả lần 2 (người kiểm thử) |
|---|---|---|---|
| TC01 | 200 | Đạt | |
| TC02 | 200 | Đạt | |
| TC03 | 422 | Đạt | |
| TC04 | 200 | Đạt | |
| TC05 | 401 | Đạt | |
| TC06 | 200 | Đạt | |
| TC07 | 403 | Đạt | |
| TC08 | 200 | Đạt | |
| TC09 | 401 | Đạt | |
| TC10 | 422 | Đạt | |
| TC11 | 422 | Đạt | |
| TC12 | 200 | Đạt | |
| TC13 | 401 | Đạt | |
| TC14 | 401 | Đạt | |
| TC15 | 401, 401, 401, 401, 401, 429 | Đạt | |
| TC16 | 501 × 42/42 | Đạt | |

Lần chạy 1 thực hiện trước khi có nhóm TC17–TC31, nên TC16 ghi 42 API.

## 7. Báo cáo sự cố
Lần chạy 1 không ghi nhận sự cố. Mỗi lỗi mới ghi theo mẫu:

| Trường | Nội dung |
|---|---|
| Mã lỗi | BUG-001 |
| Ca kiểm thử | |
| Ngày, người phát hiện | |
| Môi trường | |
| Các bước tái hiện | |
| Request (đã xóa token) | |
| Kết quả mong đợi | |
| Kết quả thực tế (mã, message) | |
| Mức độ | Nghiêm trọng / Cao / Trung bình / Thấp |
| Trạng thái | Mới / Đang sửa / Chờ kiểm lại / Đóng |
| Minh chứng | |

## 8. Báo cáo tổng kết (lần chạy 1)
| Chỉ số | Giá trị |
|---|---|
| Số request | 63 (lỗi 0) |
| Số phép kiểm | 128 (lỗi 0) |

**Đánh giá:** phần đăng nhập và phiên đạt các ca đã thiết kế; API nghiệp vụ mới có địa chỉ, chưa có chức năng, nên **chưa thể kết luận gì về nghiệp vụ**.

**Việc tiếp theo:** khi một phân hệ được cài đặt, thay ca 501 bằng ca đúng quy tắc và đúng vai trò (xem mục 6 của tài liệu API).

| Người kiểm thử | Người duyệt |
|---|---|
| | |
