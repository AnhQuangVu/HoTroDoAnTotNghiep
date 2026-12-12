# Hệ thống hỗ trợ thực hiện và bảo vệ ĐA/KLTN – Java Spring Boot, ReactJS, PostgreSQL

## Trạng thái chức năng (cập nhật 12/12/2026)

✅ Đã làm (có API và màn hình) · 🟡 Đang làm dở · ⬜ Chưa làm

"Đã làm" mới được chạy thử theo luồng đúng với dữ liệu mẫu, **chưa kiểm thử đầy đủ** các trường hợp sai và trái quy trình.

| Phân hệ | Chức năng | Trạng thái |
|---|---|---|
| Quản trị hệ thống | Đăng nhập, chuyển vai trò, phân quyền | ✅ |
| | Tạo, nhập danh sách, sửa, khóa tài khoản; đặt lại mật khẩu | ✅ |
| | Đợt đồ án, mốc hạn, trọng số điểm, định mức hướng dẫn | ✅ |
| | Tự đổi mật khẩu | ✅ |
| | Tự gia hạn phiên đăng nhập | ✅ |
| Đăng ký đề tài | Đơn BM-01, lập nhóm, phân công GVHD, đề cương, đổi tên đề tài | ✅ |
| | Kiểm tra trùng tên đề tài | 🟡 mới so từ khóa, chưa dùng AI |
| Thực hiện đề tài | Nộp tiến độ (BM-04), BC1, BC2, nhận xét | ✅ |
| Xét bảo vệ | Đăng ký bảo vệ, hồ sơ BM-09, phân phản biện, BM-07, BM-08 | ✅ |
| | Trợ lý phản biện (FR-09.2) | 🟡 mới có giao diện, máy chủ chưa làm |
| Hội đồng | Lập, duyệt, hoãn, phân bổ đề tài, chấm điểm, biên bản | ✅ |
| Điểm | Đối chiếu biên bản, BM-11, khóa sổ điểm | ✅ |
| Hỗ trợ tra cứu | Danh sách người dùng, kho đề tài đã hoàn thành, nhật ký (quản trị) | ✅ |
| | Thông báo nhắc hạn (FR-09.4) | 🟡 nhắc hạn trên màn hình Tổng quan, chưa gửi email |
| Tệp | Tải tệp lên và mở tệp | ✅ |
| | Lưu tệp bằng MinIO, đọc và xuất Word/PDF | ⬜ |
| Chung | Danh sách "việc cần làm" ở Tổng quan | ✅ |
| | Giao diện trên điện thoại | 🟡 mới thử bằng giả lập 375 px, chưa thử máy thật |

Kiểm thử có hệ thống: ⬜.

Bản PHP đã chạy đủ luồng nằm ở `code_du_an`, dùng làm tài liệu tham chiếu khi cần đối chiếu.

## Quy tắc nghiệp vụ đã chốt (đừng thêm bớt)
- Trưởng bộ môn phân công GVHD, GVPB và lập danh sách hội đồng; Ban Chủ nhiệm Khoa duyệt; Giáo vụ Khoa xếp phòng và công bố lịch cho mọi đợt. Không có hội đồng ở tuần 1.
- Mỗi giảng viên hướng dẫn 2–3 nhóm trong một đợt và không quá 10 nhóm trong một năm học.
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
