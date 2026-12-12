# Hệ thống hỗ trợ thực hiện và bảo vệ ĐA/KLTN – Java Spring Boot, ReactJS, PostgreSQL

**Đây là khung dự án.** Phần nền đã chạy được; nghiệp vụ của 7 phân hệ để trống cho từng người điền, mỗi hàm đã ghi sẵn vai trò được phép và các quy tắc kiểm tra theo báo cáo.

## Đã có
| Phần | Nơi đặt |
|---|---|
| 25 bảng PostgreSQL (nguyên DDL trong báo cáo), dữ liệu mẫu, đợt mẫu | `db/migration` V1, V2, V3 |
| 25 entity JPA và repository (JSON giữ tên cột như `ma_de_tai`) | `domain` |
| Đăng nhập, access token 30 phút, refresh token lưu băm, chuyển vai trò, đổi mật khẩu, khóa phiên | `auth`, `config` |
| Kiểm tra phiên, tài khoản khóa, vai trò N:M ở mọi yêu cầu | `auth/SessionInterceptor` |
| Dạng phản hồi `{ok, message, data}`, mã lỗi, nhật ký kiểm toán, thứ hạng giai đoạn đề tài, khóa sổ điểm | `common` |
| Toàn bộ địa chỉ API của 16 quy trình (controller) | từng phân hệ |

## Việc còn lại (mỗi `throw new UnsupportedOperationException` là một việc)
| Phân hệ | Quy trình | Tệp cần điền |
|---|---|---|
| `quantri` | tài khoản, vai trò, đợt, tham số | `QuanTriService` |
| `dangky` | QT-01 đến QT-05 | `DangKyService`, `SimilarityService` |
| `thuchien` | QT-06, QT-08, QT-09 | `ThucHienService` |
| `xetbaove` | QT-10 đến QT-13 | `XetBaoVeService` |
| `hoidong` | QT-07, QT-14 | `HoiDongService` |
| `diem` | QT-15, QT-16 | `DiemService` |
| `tracuu` | dữ liệu theo vai trò, đợt cũ, tệp | `StateService`, `FileService` |
| `frontend/src/pages` | màn hình từng phân hệ | chưa có |
| AI (Spring AI, pgvector), MinIO, Apache POI/PDFBox | theo báo cáo | chưa có; `SimilarityService` và `FileService` đang là bản tạm |

Bản PHP đã chạy đủ luồng nằm ở `code_du_an`, dùng làm tài liệu tham chiếu khi viết từng hàm.

## Quy tắc nghiệp vụ đã chốt (đừng thêm bớt)
- Giáo vụ Khoa lập danh sách hội đồng, Ban Chủ nhiệm Khoa duyệt; không có hội đồng ở tuần 1.
- BC1 và BC2 chỉ cho điểm A13, A14, không có đạt hay không đạt.
- Không có lần bảo vệ thứ hai.
- Mọi bước phải có biểu mẫu tương ứng (BM-01 đến BM-11).

## Chạy
JDK 17 trở lên, Maven, Node.js 20 trở lên, Docker Desktop.
1. Chép `.env.example` thành `.env`, điền mật khẩu và `JWT_SECRET`.
2. `docker compose up -d` (PostgreSQL có pgvector). MinIO chưa dùng và không còn image chính thức, xem ghi chú trong `docker-compose.yml`.
3. Trong `backend`: `mvn spring-boot:run` (cổng 8081). Flyway tự tạo bảng và dữ liệu mẫu.
4. Trong `frontend`: `npm install`, `npm run dev` (cổng 5173).

Tài liệu API (Swagger UI): http://localhost:8081/swagger-ui.html. Gọi `/api/auth/login` lấy `data.token`, bấm Authorize rồi dán token để thử các API. Đặc tả JSON ở `/v3/api-docs`.

Tài khoản mẫu: xem `V2__du_lieu_mau.sql`, mật khẩu `123456`.
