# Hệ thống hỗ trợ thực hiện và bảo vệ ĐA/KLTN – Java Spring Boot, ReactJS, PostgreSQL

## Trạng thái chức năng (cập nhật 13/12/2026)

✅ Đã làm (có API và màn hình) · 🟡 Đang làm dở · ⬜ Chưa làm

"Đã làm" đã chạy thử qua API với dữ liệu mẫu, kèm một số trường hợp phải bị chặn. Các nút mới trên giao diện (biểu mẫu, trợ lý, gửi nhắc hạn) chỉ mới build được, chưa bấm thử.

| Phân hệ | Chức năng | Trạng thái |
|---|---|---|
| Quản trị hệ thống | Đăng nhập, chuyển vai trò, phân quyền | ✅ |
| | Tạo, nhập danh sách, sửa, khóa tài khoản; đặt lại mật khẩu | ✅ |
| | Đợt đồ án, mốc hạn, trọng số điểm, định mức hướng dẫn | ✅ |
| | Tự đổi mật khẩu | ✅ |
| | Tự gia hạn phiên đăng nhập | ✅ |
| Tiếp nhận | Giáo vụ nhập Excel từ form đăng ký, tạo và gửi tài khoản sinh viên, rà soát điều kiện, Khoa duyệt danh sách (FR-02.1) | ✅ gửi thư mới thử với máy chủ thư giả |
| | Giáo vụ lập nhóm theo mã nhóm trên form, ghép sinh viên chưa có nhóm | ✅ |
| Đăng ký đề tài | Đơn BM-01, lập nhóm, phân công GVHD, đề cương, Khoa phê duyệt đề tài, đổi tên đề tài | ✅ |
| | Kiểm tra trùng tên đề tài: so từ khóa, thêm so ngữ nghĩa bằng pgvector khi có cấu hình AI (FR-09.1) | ✅ mới thử với dịch vụ AI giả |
| Thực hiện đề tài | Nộp tiến độ (BM-04), sổ theo dõi, GVHD cho dự BC1/BC2, hội đồng chấm A13/A14 | ✅ |
| Xét bảo vệ | Đăng ký bảo vệ, hồ sơ BM-09, điều kiện sức khỏe/kỷ luật/học phí, phân phản biện, vòng góp ý sửa, BM-07, BM-08 | ✅ |
| | Trợ lý phản biện (FR-09.2): ẩn thông tin cá nhân, rà bố cục, tóm tắt và gợi ý câu hỏi | ✅ phần AI mới thử với dịch vụ giả |
| Hội đồng | Lập, duyệt, hoãn, phân bổ đề tài, phiếu chấm cá nhân, biên bản, Chủ tịch ký chốt, điều kiện họp hợp lệ | ✅ |
| Điểm | Đối chiếu biên bản, BM-11, Khoa ký bảng điểm, khóa sổ, xuất bảng điểm CSV | ✅ |
| | Xuất biểu mẫu BM-01 đến BM-11 ra Word (BM-03 là đề cương do sinh viên tự soạn) | ✅ |
| | Xuất biểu mẫu ra PDF (cần phông tiếng Việt trên máy chủ, xem `PDF_FONT`) | ✅ |
| Hỗ trợ tra cứu | Danh sách người dùng, kho đề tài đã hoàn thành, nhật ký (quản trị) | ✅ |
| | Thông báo nhắc hạn (FR-09.4): màn hình Tổng quan và email (tự gửi 7 giờ sáng khi còn 3 và 1 ngày, hoặc bấm gửi) | ✅ mới thử với máy chủ thư giả |
| Tệp | Tải tệp lên và mở tệp | ✅ |
| | Đọc nội dung báo cáo Word/PDF (cho trợ lý phản biện) | ✅ mới thử tệp Word |
| | Lưu tệp bằng MinIO | ⬜ đang lưu trên đĩa |
| Chung | Danh sách "việc cần làm" ở Tổng quan | ✅ |
| | Giao diện trên điện thoại | 🟡 mới thử bằng giả lập 375 px, chưa thử máy thật |

## Kiểm thử
Trong `backend` chạy `mvn test`. Mặc định chạy kiểm thử đơn vị. Muốn chạy thêm kiểm thử luồng qua API thì tạo một cơ sở dữ liệu **trống** riêng rồi đặt `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD`. Bộ kiểm thử còn mỏng, chưa phủ hết các phân hệ.

Bản PHP đã chạy đủ luồng nằm ở `code_du_an`, dùng làm tài liệu tham chiếu khi cần đối chiếu.

## Quy tắc nghiệp vụ đã chốt (đừng thêm bớt)
- Trưởng bộ môn phân công GVHD, GVPB và lập danh sách hội đồng; Ban Chủ nhiệm Khoa duyệt; Giáo vụ Khoa xếp phòng và công bố lịch cho mọi đợt. Không có hội đồng ở tuần 1.
- Sinh viên khai form đăng ký ngoài hệ thống. Giáo vụ Khoa nhập danh sách và lập nhóm 3–5 sinh viên; sinh viên không tự lập nhóm.
- Mỗi giảng viên hướng dẫn 2–3 nhóm trong một đợt và không quá 10 nhóm trong một năm học.
- BC1 và BC2 chỉ cho điểm A13, A14, không có đạt hay không đạt. Điểm do hội đồng chấm (trung bình các thành viên).
- GVHD hoặc GVPB không đồng ý cho bảo vệ thì sinh viên nhận điểm 0. Điểm làm tròn một chữ số thập phân.
- Bảo vệ lần 1 chưa đạt thì được bảo vệ lần 2 trong 45 ngày; không có lần 3 (Phụ lục 20.1, mục 6d, 6e).
- Không được giảng viên hướng dẫn cho dự BC1/BC2 và không được bổ sung thì điểm mốc đó bằng 0.
- Mọi bước phải có biểu mẫu tương ứng (BM-01 đến BM-11).

## Chạy
JDK 17 trở lên, Maven, Node.js 20 trở lên, Docker Desktop.
1. Chép `.env.example` thành `.env`, điền mật khẩu và `JWT_SECRET`.
2. `docker compose up -d` (PostgreSQL có pgvector). MinIO chưa dùng và không còn image chính thức, xem ghi chú trong `docker-compose.yml`.
3. Trong `backend`: `mvn spring-boot:run` (cổng 8081). Flyway tự tạo bảng và dữ liệu mẫu.
4. Trong `frontend`: `npm install`, `npm run dev` (cổng 5173).

### AI và email (tùy chọn)
Điền các biến `AI_*`, `SMTP_*` trong `.env` (xem `.env.example`). Để trống thì hệ thống vẫn chạy: không so ngữ nghĩa, trợ lý chỉ rà bố cục, không gửi thư.

### Triển khai
- HTTPS: `deploy/Caddyfile` (chưa chạy thử với tên miền thật).
- Sao lưu hằng ngày: `scripts/sao-luu.ps1`, cách đặt lịch và khôi phục ghi ở đầu tệp.
- Đo tải: `python scripts/kiem-thu-tai.py http://127.0.0.1:8081 --mat-khau <mật khẩu tài khoản thử>`.

Tài liệu API (Swagger UI): http://localhost:8081/swagger-ui.html. Gọi `/api/auth/login` lấy `data.token`, bấm Authorize rồi dán token để thử các API. Đặc tả JSON ở `/v3/api-docs`.

Tài khoản mẫu: xem `V2__du_lieu_mau.sql`, mật khẩu `123456`.
