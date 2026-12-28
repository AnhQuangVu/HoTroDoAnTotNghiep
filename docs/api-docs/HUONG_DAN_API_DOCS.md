# Hướng dẫn dùng tài liệu API (Swagger)

Dự án: Hệ thống hỗ trợ thực hiện và bảo vệ đồ án tốt nghiệp (Spring Boot, ReactJS, PostgreSQL).

> Trạng thái hiện tại: đã cài đặt đủ các API nghiệp vụ của 7 phân hệ.

## 1. Chạy hệ thống

Cần: JDK 17+, Docker Desktop (đang chạy), Git, IntelliJ IDEA hoặc Maven.

```bash
git clone https://github.com/AnhQuangVu/HoTroDoAnTotNghiep.git
cd HoTroDoAnTotNghiep
copy .env.example .env
```

Điền `.env`: `DB_PASSWORD`, `MINIO_PASSWORD` (từ 8 ký tự), `JWT_SECRET` (từ 32 ký tự). Không commit tệp này.

```bash
docker compose up -d
cd backend
mvn spring-boot:run
```

`docker compose up -d` chỉ bật PostgreSQL. MinIO chưa dùng (tệp đang lưu trên đĩa), xem ghi chú trong `docker-compose.yml`.

Dùng IntelliJ: mở thư mục `backend`, chạy `DoanApplication`, đặt Working directory là `backend` để đọc được `../.env`.

| Địa chỉ | Nội dung |
|---|---|
| http://localhost:8081/swagger-ui.html | Giao diện Swagger UI |
| http://localhost:8081/v3/api-docs | Đặc tả OpenAPI (JSON), dùng để nhập vào Postman |

## 2. Tài khoản mẫu (mật khẩu `123456`)

| Tài khoản | Vai trò |
|---|---|
| ADMIN01 | ADMIN |
| GVU01 | GVU |
| BCN01 | BCN, GV |
| GV_TBM | TBM, GV |
| GV_DUNG | GV |
| 22A1001D0101, 22A1001D0102, 22A1001D0509 | SV |

## 3. Các bước dùng Swagger UI

1. Mở nhóm `1. Quản trị hệ thống` → `POST /api/auth/login` → **Try it out**.
2. Nhập body và bấm **Execute**:

```json
{ "identity": "BCN01", "password": "123456" }
```

3. Chép `data.token` (không kèm dấu nháy).
4. Bấm **Authorize**, dán token, bấm **Authorize** → **Close**. Không gõ chữ `Bearer`.
5. Gọi `GET /api/auth/me`, mong đợi 200.

Token hết hạn sau 30 phút. Nếu đăng nhập cũng trả 401: **Authorize → Logout** rồi đăng nhập lại.

## 4. Quy ước chung

Phản hồi:

```json
{ "ok": true, "message": "Thành công", "data": { } }
```

Gửi token ở header `Authorization: Bearer <token>`. Chỉ `login` và `refresh` không cần token.

| Mã | Ý nghĩa |
|---|---|
| 200 | Thành công |
| 401 | Chưa đăng nhập, sai mật khẩu, phiên hết hạn hoặc đã đăng xuất |
| 403 | Sai vai trò, tài khoản bị khóa, hoặc phải đổi mật khẩu (`PW_CHANGE`) |
| 422 | Dữ liệu thiếu hoặc không hợp lệ |
| 429 | Sai mật khẩu quá 5 lần, chờ 15 phút |
| 501 | Chức năng chưa cài đặt |
| 500 | Lỗi máy chủ, cần báo lỗi |

Các quyết định duyệt, trả lại, yêu cầu bổ sung (`decide`, `approve-*`, `gate`, `verify`, `publish`, `sign`…) được gửi email cho người liên quan ngay sau khi lưu. Thư gửi ở luồng riêng nên API trả lời ngay; thư lỗi thì quyết định vẫn giữ và máy chủ ghi cảnh báo. Thư không kèm điểm.

## 5. API đăng nhập (đã cài đặt)

Trên Swagger UI, các API này nằm trong nhóm `1. Quản trị hệ thống`.

### POST /api/auth/login

Đăng nhập bằng mã người dùng hoặc email. `role` (tùy chọn) chọn vai trò khi có nhiều vai trò.

```json
{ "identity": "BCN01", "password": "123456", "role": "BCN" }
```

Kết quả: 200: `data.token`, `data.refreshToken` (hạn 7 ngày), `data.activeRole`, `data.roles`, `data.hoTen`. Lỗi: 401, 403, 422, 429.

### POST /api/auth/refresh

Cấp access token mới từ refresh token.

```json
{ "refreshToken": "<refreshToken>" }
```

Kết quả: 200: `data.token`, `data.activeRole`. Lỗi: 401.

### POST /api/auth/switch-role

Chuyển vai trò làm việc.

```json
{ "role": "GV" }
```

Kết quả: 200: token mới. Lỗi: 403 nếu không có vai trò đó.

### GET /api/auth/me

Thông tin người đang đăng nhập.

Kết quả: 200: `data.user`, `data.roles`, `data.activeRole`. Lỗi: 401.

### POST /api/auth/change-password

Đổi mật khẩu. Mật khẩu mới từ 8 ký tự và khác mật khẩu cũ.

```json
{ "old_password": "123456", "new_password": "matkhaumoi1" }
```

Kết quả: 200. Lỗi: 422.

### POST /api/auth/logout

Đăng xuất, thu hồi phiên.

Kết quả: 200. Token và refresh token của phiên không dùng được nữa.

## 6. API nghiệp vụ 

Vai trò và quy tắc lấy từ ghi chú trong các lớp `Service`; đây là yêu cầu cần cài đặt và cũng là gợi ý ca kiểm thử sau này. Ô "—" là chưa ghi trong mã.

Tên nhóm trùng với tên nhóm trên Swagger UI. `POST /api/admin/cohort` dùng chung cho mốc hạn (phân hệ 2) và trọng số điểm (phân hệ 1), xếp ở nhóm 2.

### 1. Quản trị hệ thống

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/admin/users` | ADMIN | Mật khẩu phải có ít nhất 8 ký tự.; Vui lòng nhập đầy đủ mã số, họ tên và email.; Mã người dùng hoặc email đã tồn tại.; Thành công: Đã tạo tài khoản mới. Bỏ trống `password` thì hệ thống sinh mật khẩu tạm, trả về một lần trong `data.accounts`. |
| POST | `/api/admin/users-import` | ADMIN | File không có dòng dữ liệu nào.; Mỗi lần chỉ nhập tối đa 2000 dòng.; Mật khẩu tạm của từng tài khoản trả về một lần trong `data.accounts`. |
| POST | `/api/admin/users/{id}/roles` | ADMIN | Người dùng phải có ít nhất 1 vai trò.; Không thể gỡ quyền quản trị của chính mình hoặc của quản trị viên cuối cùng.; Thành công: Đã cập nhật quyền vai trò. |
| POST | `/api/admin/users/{id}/toggle-lock` | ADMIN | Không thể tự khóa tài khoản của chính mình. |
| POST | `/api/admin/users/{id}/update` | ADMIN | Họ tên không được để trống.; Không có thông tin nào để cập nhật.; Thành công: Đã cập nhật hồ sơ. |
| POST | `/api/admin/users/{id}/reset-password` | ADMIN | Mật khẩu phải có ít nhất 8 ký tự. Đặt lại xong thì mọi phiên đang đăng nhập của tài khoản hết hiệu lực. |
| GET | `/api/admin/logs?truoc=` | ADMIN | 120 dòng nhật ký cũ hơn mã `truoc`. |

### 2. Quản lý đăng ký đề tài

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/admin/cohort` | Trọng số: ADMIN. Mốc hạn: GVU | **Đã cài đặt.** Tổng trọng số bằng 100%; không sửa trọng số khi đợt đã khóa sổ; ngày dạng `YYYY-MM-DD`. |
| POST | `/api/admin/cohorts` | GVU | **Đã cài đặt.** `nam_hoc`, `ngay_bat_dau`, `ngay_ket_thuc`; ngày bắt đầu phải sau ngày kết thúc của đợt trước. Đợt mới thành đợt hiện tại từ ngày bắt đầu. |
| POST | `/api/bm01` | SV | Vui lòng nhập lý do nộp đơn đặc cách.; Bạn đã nộp đơn BM-01 trong đợt này rồi. |
| POST | `/api/bm01/{id}/decide` | GV, BCN | Đơn này không chờ ý kiến của bạn. Từ chối thì bắt buộc `ly_do`, sinh viên đọc được. |
| POST | `/api/course-registration/import` | GVU | Nhập các dòng tệp Excel của form đăng ký, tạo tài khoản sinh viên; nhận cột theo tiêu đề. Trả `errors` (dòng không nhập) và `warnings` (dòng cần xem lại). |
| POST | `/api/course-registration/send-accounts` | GVU | Gửi tên đăng nhập và mật khẩu tạm qua email cho sinh viên đủ điều kiện (đã rà soát đủ, Khoa đã duyệt, hoặc đơn BM-01 được duyệt). Để trống `ma_sv` thì gửi cho mọi bạn đủ điều kiện chưa được cấp mật khẩu. Cần cấu hình SMTP. |
| POST | `/api/course-registration/remind` | GVU | Gửi email nhắc sinh viên chưa đủ điều kiện. Để trống `ma_sv` thì nhắc tất cả; `loi_nhan` không bắt buộc. Còn hạn nộp BM-01 thì email kèm tài khoản cho bạn chưa có. Cần cấu hình SMTP. |
| POST | `/api/groups/from-form` | GVU | Lập nhóm hàng loạt theo mã nhóm khai trên form, đối chiếu giảng viên, số người và chữ cái đầu tên. `xem_truoc: true` chỉ trả về nhóm dự kiến; `chon` là khóa các nhóm được lập, bỏ trống thì lập các nhóm khớp. |
| POST | `/api/groups/{id}/leader` | GVU | Nhóm trưởng phải là một thành viên của nhóm. |
| POST | `/api/groups` | GVU | Mỗi nhóm có 3–5 sinh viên (theo cấu hình đợt).; Danh sách thành viên có tài khoản không phải sinh viên.; đã thuộc một nhóm khác trong đợt này. |
| POST | `/api/quota` | TBM, BCN | TBM đề xuất: `ma_bo_mon`, `value` từ 2 đến 3, chỉ bộ môn của mình. BCN duyệt hoặc trả lại đề xuất đang chờ: `ma_bo_mon`, `approve`, trả lại thì bắt buộc `ly_do`; không có đề xuất thì báo 409. |
| POST | `/api/groups/{id}/assign-gvhd` | TBM | Vui lòng chọn giảng viên hướng dẫn.; Không tìm thấy nhóm sinh viên.; Đề tài đã vào giai đoạn phản biện/bảo vệ, không thể đổi người hướng dẫn.; Đổi người hướng dẫn khi nhóm đã có đề tài cần ghi rõ lý do.; Giảng viên này đang được chỉ định phản biện đề tài của nhóm, không thể làm người hướng dẫn.; Không tìm thấy giảng viên.; Tài khoản được chọn không phải giảng viên. |
| POST | `/api/groups/{id}/decide-gvhd` | BCN | Nhóm này không có phân công nào đang chờ duyệt.; Trả lại (`approve` = false) thì bắt buộc `ly_do`.; Thành công: Đã duyệt phân công giảng viên hướng dẫn. |
| POST | `/api/groups/{id}/remove-member` | SV, GVU, BCN | Sinh viên này không thuộc nhóm.; Không thể rút nhóm trưởng. Hãy nhờ Giáo vụ Khoa đổi nhóm trưởng trước.; Đề cương đã được duyệt, không thể thay đổi thành viên nhóm. |
| POST | `/api/topics` | SV | Vui lòng nhập tên đề tài và tải lên tệp đề cương BM-03.; Bạn chưa thuộc nhóm nào trong đợt này.; Nhóm phải được phân công GVHD trước khi đăng ký đề tài (QT-02 → QT-03).; Nhóm này đã đăng ký đề tài rồi. |
| POST | `/api/topics/{id}/approve-outline` | GV | Chỉ GVHD của đề tài mới được duyệt đề cương.; Đề cương này không ở trạng thái chờ duyệt.; Vui lòng ghi rõ nội dung cần sinh viên chỉnh sửa.; Thành công: Đã duyệt đề cương. Đề tài chờ Ban Chủ nhiệm Khoa phê duyệt.; Thành công: Đã gửi yêu cầu chỉnh sửa đề cương. |
| POST | `/api/topics/{id}/resubmit-outline` | — | Đề cương hiện không có yêu cầu chỉnh sửa.; Vui lòng tải lên bản đề cương đã chỉnh sửa.; Thành công: Đã nộp lại đề cương, chờ giảng viên hướng dẫn duyệt. Sửa được `ten_de_tai`, `muc_tieu`, `pham_vi`, `cong_nghe`; ô không gửi giữ nguyên. |

### 3. Quản lý thực hiện đề tài

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/topics/{id}/rename` | — | Vui lòng nhập tên mới và lý do.; Đã có một yêu cầu đổi tên đang chờ duyệt. |
| POST | `/api/renames/{id}/decide` | GV, BCN | Không tìm thấy yêu cầu đổi tên.; Yêu cầu này không chờ ý kiến của bạn.; Yêu cầu này chưa đến bước Khoa duyệt hoặc đã được xử lý. Từ chối thì bắt buộc `ly_do`; đề tài đã qua BC2 thì không duyệt được nữa. |
| POST | `/api/topics/{id}/progress` | — | Vui lòng tải lên tệp báo cáo.; Tuần thực hiện phải từ 1 đến 15.; Cần hoàn thành báo cáo giữa kỳ (BC1) trước khi nộp BC2. |
| POST | `/api/topics/{id}/gate` | GV | Nhóm chưa nộp bài tiến độ tuần nào nên chưa ghi nhận xét được.; Chỉ GVHD mới được ghi tiến độ và điểm của đề tài.; Mốc đánh giá không hợp lệ.; Đề cương chưa được duyệt nên chưa thể xét tiến độ.; Cần chấm báo cáo giữa kỳ (BC1) trước khi chấm BC2.; Đề tài đã qua giai đoạn báo cáo, không thể xét tiến độ nữa.; Vui lòng nhập điểm cho tất cả thành viên (thang 0–10). Đánh giá tiến độ tuần: gửi `ma_nop` để chọn bài, bỏ trống thì lấy bài mới nhất. |
| POST | `/api/topics/{id}/gvu-bc` | GVU | Chỉ ký nhận báo cáo lần 1 hoặc lần 2.; Đề tài chưa hoàn thành báo cáo này nên chưa thể ký nhận.; Thành công: Giáo vụ đã xác nhận danh sách. `bc` = 1 hoặc 2. Hồ sơ thiếu thì `approve` = false kèm `ly_do`: nhóm được nộp lại dù quá hạn. |

### 4. Quản lý xét bảo vệ

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/topics/{id}/register-defense` | — | Thành công: Đã gửi đăng ký bảo vệ, chờ giảng viên hướng dẫn cho phép. |
| POST | `/api/topics/{id}/defense-permit` | GV | Chỉ giảng viên hướng dẫn mới cho phép đăng ký bảo vệ.; Không có đăng ký bảo vệ đang chờ cho phép.; Không cho phép (`approve` = false) thì bắt buộc `ly_do`, sinh viên thấy lý do trong thông báo. |
| POST | `/api/topics/{id}/bm09` | — | Cần được giảng viên hướng dẫn cho phép đăng ký bảo vệ trước khi nộp hồ sơ.; Vui lòng nộp tối thiểu Báo cáo toàn văn và Mã nguồn.; Thành công: Đã nộp bộ hồ sơ bảo vệ BM-09 (chờ Giáo vụ kiểm tra). |
| POST | `/api/topics/{id}/bm09/verify` | GVU | Sinh viên chưa nộp hồ sơ bảo vệ.; Chỉ xác nhận hồ sơ khi đề tài đã xong báo cáo chuyên môn và chưa được xếp vào giai đoạn bảo vệ.; Thành công: Đã xác nhận hồ sơ đủ, chuyển phân công phản biện. Hồ sơ thiếu thì `approve` = false kèm `ly_do`: nhóm được nộp lại dù quá hạn. |
| POST | `/api/topics/{id}/ineligible` | GVU | Kết luận nhóm không đủ điều kiện bảo vệ, bắt buộc `ly_do`. Chỉ khi đã quá hạn nộp hồ sơ mà hồ sơ chưa đủ, hoặc không còn thành viên nào đủ điều kiện. Hệ thống không tự đặt điểm. |
| POST | `/api/topics/{id}/gvpb` | TBM, BCN | TBM đề xuất: `ma_gv`, khác giảng viên hướng dẫn, đề tài thuộc bộ môn của mình, hồ sơ bảo vệ đã đủ. BCN duyệt hoặc trả lại đúng người được đề xuất: `approve`, trả lại thì bắt buộc `ly_do`; không có đề xuất thì báo 409. Duyệt xong, giảng viên phản biện và từng sinh viên nhận email kèm thông tin liên hệ của nhau. Đã có phiếu BM-08 thì không đổi người. |
| POST | `/api/topics/{id}/reviews` | GV | Vui lòng nhập nội dung nhận xét.; Phiếu phản biện BM-08 phải có tối thiểu 02 câu hỏi phản biện.; Chỉ giảng viên hướng dẫn mới ghi được phiếu BM-07.; Chỉ giảng viên phản biện được phân công mới ghi được phiếu BM-08.; Đề tài chưa hoàn thành BC2 nên chưa thể ghi phiếu nhận xét.; Đề tài đã bảo vệ, không thể sửa phiếu nhận xét.; Hồ sơ bảo vệ chưa được Giáo vụ xác nhận nên chưa thể ghi phiếu nhận xét.; Đề tài đã được xếp vào hội đồng bảo vệ, không đổi kết luận được nữa.; Phiếu BM-07 phải có điểm A11 và A22 của tất cả sinh viên (thang 0–10).; Vui lòng nhập điểm phản biện cho tất cả sinh viên (thang 0–10). |

### 5. Quản lý hội đồng

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/councils` | TBM | Vui lòng chọn ngày giờ họp.; Danh sách đề tài không hợp lệ.; Vui lòng nhập tên hội đồng và chọn ít nhất 1 đề tài.; Hội đồng phải có số thành viên lẻ và tối thiểu 3 giảng viên.; Loại hội đồng không hợp lệ.; Một giảng viên không thể giữ hai vị trí trong cùng hội đồng.; Thành viên hội đồng phải là giảng viên.; Vị trí trong hội đồng không hợp lệ.; Hội đồng cần đúng 01 Chủ tịch và 01 Thư ký.; chưa ở giai đoạn phù hợp để xếp vào hội đồng này.; có giảng viên hướng dẫn trong hội đồng. Hãy bỏ giảng viên đó khỏi hội đồng hoặc bỏ đề tài ra.; đã thuộc một hội đồng khác. Ngày họp đã qua, vui lòng chọn lại. Hội đồng BC1, BC2 chỉ nhận đề tài đã được Giáo vụ tiếp nhận báo cáo. |
| POST | `/api/councils/{id}/decide` | BCN | Hội đồng này không ở trạng thái chờ phê duyệt.; Yêu cầu sửa (`approve` = false) thì bắt buộc `ly_do`, Trưởng bộ môn thấy lý do trong thông báo. |
| POST | `/api/councils/{id}/room` | GVU | Vui lòng nhập phòng học.; Phòng đã được sử dụng trong ca họp này.; Hội đồng đang ở trạng thái không xếp phòng được.; Thành công: Đã xếp phòng, chờ Ban Chủ nhiệm Khoa phê duyệt. |
| POST | `/api/councils/{id}/publish` | GVU | Chỉ công bố được hội đồng đã được phê duyệt và chưa công bố.; Thành công: Đã công bố lịch hội đồng. Đã gửi email báo {n} thành viên hội đồng. |
| POST | `/api/councils/{id}/topics/{topic}/postpone-request` | SV | Sinh viên xin hoãn cho riêng mình (`ly_do`), khi lịch đã công bố và chưa có biên bản.; Vui lòng ghi rõ lý do xin hoãn bảo vệ.; Bạn đã nộp đơn, đang chờ Ban Chủ nhiệm Khoa duyệt.; Mỗi sinh viên chỉ được hoãn bảo vệ một lần, bạn đã được hoãn rồi.; Bạn không phải bảo vệ ở buổi này. Hội đồng đã chấm bạn ở buổi này, không xin hoãn được nữa. |
| POST | `/api/councils/postpone-requests/{id}/decide` | BCN | `approve` = true: sinh viên không bị điểm 0, chờ xếp buổi sau; không còn ai bảo vệ thì đề tài được rút khỏi hội đồng. `approve` = false thì bắt buộc `ly_do`.; Hội đồng đã chấm sinh viên này, không thể hoãn. |
| POST | `/api/councils/{id}/topics/{topic}/postpone` | BCN | Vui lòng ghi rõ lý do hoãn bảo vệ.; Đề tài không thuộc hội đồng này.; Hội đồng đã nhập điểm/biên bản cho đề tài này, không thể hoãn.; Thành công: Đã rút đề tài khỏi hội đồng. Đề tài quay lại danh sách chờ xếp hội đồng. |

### 6. Quản lý điểm

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/councils/{id}/topics/{topic}/my-score` | GV | Chủ tịch, Ủy viên tự ghi điểm (`scores`: mã sinh viên → điểm).; Thư ký đã lập biên bản. Cần sửa điểm thì báo Thư ký sửa trước khi Chủ tịch ký chốt.; Đơn xin hoãn bảo vệ của … đang chờ Ban Chủ nhiệm Khoa duyệt. |
| POST | `/api/councils/{id}/topics/{topic}/scores` | GV | Không tìm thấy hội đồng bảo vệ.; Hội đồng chưa công bố lịch hoặc biên bản đã được đối chiếu nên không nhập/sửa điểm được.; Chỉ Thư ký hội đồng mới được nhập điểm và lập biên bản.; Đề tài này không thuộc hội đồng đang chọn.; Vui lòng nhập đủ điểm của từng thành viên hội đồng cho mọi sinh viên có mặt (thang 0–10).; Thành công: Đã lưu phiếu chấm hội đồng, biên bản và cập nhật điểm A22. Sinh viên vắng bảo vệ: A22 và tổng kết bằng 0, không đạt. Người được đồng ý hoãn không có trong danh sách chấm; còn đơn chờ duyệt thì chưa nhập điểm được. Điểm chỉ được lẻ đến một chữ số thập phân. Mỗi lần gửi thay toàn bộ biên bản (người vắng, không đạt, hai ô nội dung); chỉ điểm bỏ trống là giữ điểm đã ghi. Chưa đến ngày họp thì chưa nhập được. |
| POST | `/api/councils/{id}/topics/{topic}/verify-hardcopy` | GVU | Thư ký hội đồng chưa lập biên bản cho đề tài này.; Thành công: Đã đối chiếu biên bản bản cứng. Lệch bản giấy thì `approve` = false kèm `ly_do`: chữ ký Chủ tịch và chữ ký duyệt của Khoa bị bỏ, Thư ký sửa rồi Chủ tịch ký lại. |
| POST | `/api/topics/{id}/bm11` | — | Vui lòng nhập giải trình chỉnh sửa và tải tệp lưu chiểu.; Thành công: Đã nộp bản chỉnh sửa sau bảo vệ BM-11. Có sinh viên đạt ở buổi bảo vệ sau thì các xác nhận cũ bị xóa. Đề tài bảo vệ lần 2 hoặc được hoãn sang buổi khác không bị khóa theo hạn của đợt. |
| POST | `/api/bm11/{id}/sign` | GV, GVU | `who` là `gvhd` hoặc `tk` (Thư ký hội đồng bảo vệ): `approve` = true để ký, false kèm `ly_do` để yêu cầu sửa tiếp. `who` là `gvu`: Giáo vụ nhận lưu chiểu, chỉ khi đủ hai chữ ký. Sinh viên nộp bản mới thì mọi xác nhận cũ bị xóa. |
| POST | `/api/topics/{id}/lock-grades` | GVU | Chưa thể khóa sổ: cần đủ 3 xác nhận — giảng viên hướng dẫn, Thư ký hội đồng và Giáo vụ đã nhận 2 quyển lưu chiểu.; Đề tài chưa ở trạng thái chờ khóa sổ hoặc đã được khóa sổ.; Chưa thể khóa sổ: còn sinh viên thiếu điểm thành phần (A11, A12, A13, A14 hoặc A22).; Thành công: Đã khóa sổ học phần và lưu chiểu đề tài. Chủ tịch hội đồng phải ký chốt biên bản bảo vệ trước. |
| GET | `/api/grades?ma_dot=` | GVU | Bảng điểm đã khóa sổ của một đợt, kể cả đợt cũ. |

### 7. Hỗ trợ tra cứu

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/topics/check-similarity` | — | Vui lòng nhập tên đề tài để kiểm tra. |
| GET | `/api/state` | — | — |
| GET | `/api/archive` | Mọi vai trò đã đăng nhập | **Đã cài đặt.** Đề tài đã lưu chiểu của mọi đợt: tên, năm học, loại, GVHD. |
| GET | `/api/cohorts` | ADMIN, BCN, GVU, TBM | **Đã cài đặt.** Danh sách đợt kèm thống kê. |

### 9. Tệp và Excel (dùng chung)

| Phương thức | Đường dẫn | Vai trò | Quy tắc / thông báo |
|---|---|---|---|
| POST | `/api/upload` | — | Chỉ chấp nhận định dạng tệp .pdf, .doc, .docx, .ppt, .pptx hoặc .zip.; Kích thước tệp vượt quá giới hạn cho phép.; Nội dung tệp không khớp với định dạng; . Vui lòng kiểm tra lại tệp. |
| GET | `/api/files/{name}` | — | Bạn không có quyền tải tệp này.; Không tìm thấy tệp trên máy chủ. |

Kiểm thử bằng Postman: xem [HUONG_DAN_TEST_POSTMAN.md](../postman/HUONG_DAN_TEST_POSTMAN.md).
