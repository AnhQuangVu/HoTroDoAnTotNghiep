# Hệ thống hỗ trợ thực hiện và bảo vệ ĐA/KLTN – Java Spring Boot, ReactJS, PostgreSQL

## Trạng thái chức năng (cập nhật 13/12/2026)

✅ Đã làm (có API và màn hình) · 🟡 Đang làm dở · ⬜ Chưa làm

"Đã làm" đã chạy thử qua API với dữ liệu mẫu, kèm một số trường hợp phải bị chặn. Các nút mới trên giao diện (biểu mẫu, trợ lý, gửi nhắc hạn) chỉ mới build được, chưa bấm thử.

| Phân hệ | Chức năng | Trạng thái |
|---|---|---|
| 1. Quản trị hệ thống | Đăng nhập, chuyển vai trò, phân quyền | ✅ |
| | Tạo, nhập danh sách, sửa, khóa tài khoản; đặt lại mật khẩu | ✅ |
| | Trọng số điểm | ✅ |
| | Tự đổi mật khẩu | ✅ |
| | Tự gia hạn phiên đăng nhập | ✅ |
| 2. Quản lý đăng ký đề tài | Đợt đồ án, mốc hạn, định mức hướng dẫn (Trưởng bộ môn đề xuất, Khoa duyệt) | ✅ |
| | Giáo vụ nhập Excel từ form đăng ký, tạo và gửi tài khoản sinh viên, gửi email nhắc sinh viên chưa nộp form hoặc chưa đủ điều kiện, rà soát điều kiện, Khoa duyệt danh sách (FR-02.1) | ✅ gửi thư mới thử với máy chủ thư giả |
| | Giáo vụ lập nhóm theo mã nhóm trên form, ghép sinh viên chưa có nhóm | ✅ |
| | Đơn BM-01, lập nhóm, phân công GVHD, đề cương, Khoa phê duyệt đề tài | ✅ |
| 3. Quản lý thực hiện đề tài | Đổi tên đề tài | ✅ |
| | Nộp nhật ký tiến độ (BM-04), sổ theo dõi, GVHD xét điều kiện dự BC1/BC2, hội đồng chấm A13/A14 | ✅ |
| 4. Quản lý xét bảo vệ | Đăng ký bảo vệ, hồ sơ BM-09, điều kiện sức khỏe/kỷ luật/học phí, phân phản biện, vòng góp ý sửa, BM-07, BM-08 | ✅ |
| 5. Quản lý hội đồng | Lập, duyệt, hoãn, phân bổ đề tài | ✅ |
| 6. Quản lý điểm | Phiếu chấm cá nhân, biên bản, Chủ tịch ký chốt, điều kiện họp hợp lệ | ✅ |
| | Đối chiếu biên bản, BM-11 (ký hoặc yêu cầu sửa tiếp), Khoa ký bảng điểm, khóa sổ, xuất bảng điểm Excel | ✅ |
| 7. Hỗ trợ tra cứu | Kiểm tra trùng tên đề tài: so từ khóa, thêm so ngữ nghĩa bằng pgvector khi có cấu hình AI (FR-09.1) | ✅ đã chạy với Ollama trên máy (bge-m3); chưa thử dịch vụ trả phí |
| | Trợ lý phản biện (FR-09.2): ẩn thông tin cá nhân, rà bố cục, tóm tắt và gợi ý câu hỏi | ✅ đã chạy với Ollama trên máy (gemma3:4b); chưa thử dịch vụ trả phí |
| | Danh sách người dùng, kho đề tài đã hoàn thành, nhật ký (quản trị) | ✅ |
| | Thông báo nhắc hạn (FR-09.4): màn hình Tổng quan và email (tự gửi 7 giờ sáng khi còn 3 và 1 ngày, hoặc bấm gửi) | ✅ mới thử với máy chủ thư giả |
| Dùng chung | Xuất biểu mẫu BM-01 đến BM-11 ra Word (BM-03 là đề cương do sinh viên tự soạn) | ✅ |
| | Xuất biểu mẫu ra PDF (cần phông tiếng Việt trên máy chủ, xem `PDF_FONT`) | ✅ |
| | Tải tệp lên và mở tệp | ✅ |
| | Đọc nội dung báo cáo Word/PDF (cho trợ lý phản biện) | ✅ mới thử tệp Word |
| | Lưu tệp trong thư mục riêng trên máy chủ | ✅ |
| | Danh sách "việc cần làm" ở Tổng quan | ✅ |
| | Giao diện trên điện thoại | 🟡 mới thử bằng giả lập 375 px, chưa thử máy thật |

## Cấu trúc mã nguồn theo 7 phân hệ

Gói Java nằm trong `backend/src/main/java/vn/edu/hou/fit/doan/`, tệp giao diện nằm trong `frontend/src/modules/`.

| Phân hệ | Gói Java | Tệp giao diện | Chức năng |
|---|---|---|---|
| 1. Quản trị hệ thống | `quantri` | `quanTri.js` | Đăng nhập, tài khoản, vai trò, trọng số điểm |
| 2. Quản lý đăng ký đề tài | `dangky` | `dangKy.js` | Đợt đồ án và mốc hạn, nhập danh sách đăng ký, BM-01, nhóm, phân công GVHD, đề cương, phê duyệt đề tài |
| 3. Quản lý thực hiện đề tài | `thuchien` | `thucHien.js` | Tiến độ, BC1, BC2, yêu cầu theo mốc, trao đổi, đổi tên đề tài |
| 4. Quản lý xét bảo vệ | `xetbaove` | `xetBaoVe.js` | Đăng ký bảo vệ, hồ sơ BM-09, điều kiện sức khỏe/kỷ luật/học phí, phản biện, BM-07, BM-08 |
| 5. Quản lý hội đồng | `hoidong` | `hoiDong.js` | Lập, duyệt, xếp phòng, công bố lịch, đổi thành viên, hoãn bảo vệ, đơn xin hoãn của từng sinh viên |
| 6. Quản lý điểm | `diem` | `diem.js` | Phiếu chấm, biên bản, ký chốt, đối chiếu, BM-11, ký bảng điểm, khóa sổ |
| 7. Hỗ trợ tra cứu | `tracuu` | `traCuu.js` | Tra cứu, kho đề tài, kiểm tra trùng tên, trợ lý AI, nhắc hạn |

Gói dùng chung: `common` (lớp tiện ích), `common.tep` (tải tệp, đọc và xuất Excel), `common.bieumau` (xuất biểu mẫu Word, PDF), `config` (cấu hình), `domain` (thực thể và kho dữ liệu).

## Kiểm thử
Trong `backend` chạy `mvn test`. Mặc định chạy kiểm thử đơn vị. Muốn chạy thêm kiểm thử luồng qua API thì tạo một cơ sở dữ liệu **trống** riêng rồi đặt `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD`. Bộ kiểm thử còn mỏng, chưa phủ hết các phân hệ.

Bản PHP đã chạy đủ luồng nằm ở `code_du_an`, dùng làm tài liệu tham chiếu khi cần đối chiếu.

## Quy tắc nghiệp vụ đã chốt (đừng thêm bớt)
- Trưởng bộ môn phân công GVHD, GVPB và lập danh sách hội đồng; Ban Chủ nhiệm Khoa duyệt; Giáo vụ Khoa xếp phòng và công bố lịch cho mọi đợt. Không có hội đồng ở tuần 1.
- Sinh viên khai form đăng ký ngoài hệ thống. Giáo vụ Khoa nhập danh sách và lập nhóm 3–5 sinh viên; sinh viên không tự lập nhóm.
- Mỗi giảng viên hướng dẫn 2–3 nhóm trong một đợt và không quá 10 nhóm trong một năm học.
- BC1 và BC2 chỉ cho điểm A13, A14, không có đạt hay không đạt. Điểm do hội đồng chấm (trung bình các thành viên).
- GVHD hoặc GVPB không đồng ý cho bảo vệ thì sinh viên nhận điểm 0. Sinh viên vắng bảo vệ cũng nhận tổng kết 0 điểm, không đạt, trừ khi đã nộp đơn xin hoãn và được Ban Chủ nhiệm Khoa đồng ý: khi đó chưa có điểm và bảo vệ vào buổi sau, các bạn cùng nhóm không phải chờ; mỗi sinh viên chỉ được hoãn một lần (Phụ lục 20.1, mục 6c). Điểm nhập lẻ tối đa một chữ số thập phân, điểm tổng hợp làm tròn một chữ số (mục 6a, 6b).
- Bảo vệ lần 1 chưa đạt thì được bảo vệ lần 2 trong 45 ngày; không có lần 3 (Phụ lục 20.1, mục 6d, 6e).
- Kết quả từng buổi bảo vệ được lưu riêng, nên biên bản buổi trước không đổi khi có buổi sau. Có sinh viên đạt ở buổi sau thì BM-11 phải được xác nhận lại.
- Không được giảng viên hướng dẫn cho dự BC1/BC2 và không được bổ sung thì điểm mốc đó bằng 0.
- Mọi bước phải có biểu mẫu tương ứng (BM-01 đến BM-11).

## Chạy
JDK 17 trở lên, Maven, Node.js 20 trở lên, Docker Desktop.
1. Chép `.env.example` thành `.env`, điền mật khẩu và `JWT_SECRET`.
2. `docker compose up -d` (PostgreSQL có pgvector).
3. Trong `backend`: `mvn spring-boot:run` (cổng 8081). Flyway tự tạo bảng và dữ liệu mẫu.
4. Trong `frontend`: `npm install`, `npm run dev` (cổng 5173).

### AI và email (tùy chọn)
Điền các biến `AI_*`, `SMTP_*` trong `.env` (xem `.env.example`). Để trống thì hệ thống vẫn chạy: không so ngữ nghĩa, trợ lý chỉ rà bố cục, không gửi thư.

Chạy AI ngay trên máy bằng [Ollama](https://ollama.com), không cần mua API (cần khoảng 5 GB đĩa):

```bash
ollama pull gemma3:4b
ollama pull bge-m3
ollama create tro-ly-phan-bien -f deploy/ollama/Modelfile
```

Rồi đặt `AI_BASE_URL=http://127.0.0.1:11434/v1`, `AI_API_KEY=ollama`, `AI_MODEL=tro-ly-phan-bien`, `AI_EMBED_MODEL=bge-m3`, `AI_TIMEOUT_SECONDS=180`. Bản `tro-ly-phan-bien` đọc được báo cáo dài hơn cấu hình mặc định của Ollama.

### Triển khai
- Tự chạy lại: `scripts/chay-may-chu.ps1` giữ máy chủ (và Caddy nếu đã cài) luôn chạy, dừng vì lỗi thì chạy lại sau khoảng 10 giây; thêm `-CaiDat` để tự chạy khi đăng nhập Windows. PostgreSQL do Docker tự chạy lại.
- HTTPS: `deploy/Caddyfile` (chưa chạy thử với tên miền thật).
- Sao lưu hằng ngày: `scripts/sao-luu.ps1`, cách đặt lịch và khôi phục ghi ở đầu tệp. Kết quả từng lần ghi ở `nhat-ky-sao-luu.txt`; thiếu tệp đã nộp thì báo rõ, không coi là đủ.
- Đo tải: `python scripts/kiem-thu-tai.py http://127.0.0.1:8081 --mat-khau <mật khẩu tài khoản thử>`.

Tài liệu API (Swagger UI): http://localhost:8081/swagger-ui.html. Gọi `/api/auth/login` lấy `data.token`, bấm Authorize rồi dán token để thử các API. Đặc tả JSON ở `/v3/api-docs`.

Tài khoản mẫu: xem `V2__du_lieu_mau.sql`, mật khẩu `123456`. Sinh viên mẫu dùng mã dạng `22A1001D0101` (đổi ở `V20`).
