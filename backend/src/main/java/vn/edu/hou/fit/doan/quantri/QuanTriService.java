package vn.edu.hou.fit.doan.quantri;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.BiConsumer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Quản trị tài khoản, vai trò, đợt đồ án và tham số. */
@Service
@Transactional
public class QuanTriService {
    private static final List<String> ROLES = List.of("ADMIN", "BCN", "GVU", "TBM", "GV", "SV");
    private static final Map<String, BiConsumer<DotDoAn, LocalDate>> MOC_HAN = new LinkedHashMap<>();

    static {
        MOC_HAN.put("han_nop_don_bm01", (d, v) -> d.hanNopDonBm01 = v);
        MOC_HAN.put("han_dang_ky_nhom", (d, v) -> d.hanDangKyNhom = v);
        MOC_HAN.put("han_nop_de_cuong", (d, v) -> d.hanNopDeCuong = v);
        MOC_HAN.put("han_doi_de_tai", (d, v) -> d.hanDoiDeTai = v);
        MOC_HAN.put("han_nop_bc1", (d, v) -> d.hanNopBc1 = v);
        MOC_HAN.put("han_nop_bc2", (d, v) -> d.hanNopBc2 = v);
        MOC_HAN.put("han_nop_ho_so_bv", (d, v) -> d.hanNopHoSoBv = v);
        MOC_HAN.put("han_bao_ve", (d, v) -> d.hanBaoVe = v);
        MOC_HAN.put("han_chinh_sua_bm11", (d, v) -> d.hanChinhSuaBm11 = v);
    }

    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final PhienDangNhapRepo sessions;
    private final BoMonRepo departments;
    private final DotDoAnRepo cohorts;
    private final DiemHocPhanRepo scores;
    private final TopicRules rules;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final Me me;

    public QuanTriService(NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, PhienDangNhapRepo sessions, BoMonRepo departments,
                          DotDoAnRepo cohorts, DiemHocPhanRepo scores, TopicRules rules, PasswordEncoder passwords,
                          AuditService audit, Me me) {
        this.users = users;
        this.userRoles = userRoles;
        this.sessions = sessions;
        this.departments = departments;
        this.cohorts = cohorts;
        this.scores = scores;
        this.rules = rules;
        this.passwords = passwords;
        this.audit = audit;
        this.me = me;
    }



    private static boolean validEmail(String s) { return s.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"); }




    private static String heDaoTao(String v) {
        return v.equalsIgnoreCase("KLTN") || v.equalsIgnoreCase("CU_NHAN_KLTN") ? "CU_NHAN_KLTN" : "KY_SU_DATN";
    }

    private static boolean flag(Object v, boolean def) {
        String s = Body.text(v).toLowerCase();
        if (s.isEmpty()) return def;
        return List.of("1", "x", "true", "có", "co", "đạt", "dat", "đủ", "du", "yes").contains(s);
    }

    private NguoiDung user(String id) {
        return users.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy tài khoản."));
    }

    private void grant(String userId, Collection<String> roles) {
        for (String r : roles) {
            NguoiDungVaiTro x = new NguoiDungVaiTro();
            x.maNd = userId;
            x.maVaiTro = r;
            x.nguoiCap = me.id();
            userRoles.save(x);
        }
    }

    private void insert(Body in, Set<String> roles, String password) {
        NguoiDung u = new NguoiDung();
        u.maNd = in.str("ma_nd");
        u.hoTen = in.str("ho_ten");
        u.email = in.str("email");
        u.matKhauHash = passwords.encode(password);
        u.phaiDoiMatKhau = true;
        u.maBoMon = in.orNull("ma_bo_mon");
        u.hocVi = in.orNull("hoc_vi");
        if (roles.contains("SV")) {
            u.heDaoTao = heDaoTao(in.str("he_dao_tao"));
            u.lopHanhChinh = in.orNull("lop_hanh_chinh");
            u.soTcTichLuy = in.str("so_tc_tich_luy").isEmpty() ? null : in.intOr("so_tc_tich_luy", 0);
        }
        u.hocPhiOk = flag(in.raw("hoc_phi_ok"), false);
        u.kyLuatOk = flag(in.raw("ky_luat_ok"), true);
        u.sucKhoeOk = flag(in.raw("suc_khoe_ok"), true);
        users.saveAndFlush(u);
        grant(u.maNd, roles);
    }

    private static Set<String> singleRole(Body in, String fallback) {
        Set<String> roles = new LinkedHashSet<>();
        if (!in.str("role").isEmpty()) roles.add(in.str("role").trim().toUpperCase());
        in.list("roles").forEach(r -> {
            String v = Body.text(r).trim().toUpperCase();
            if (!v.isEmpty()) roles.add(v);
        });
        if (roles.isEmpty() && fallback != null) roles.add(fallback);
        if (roles.size() != 1) throw ApiException.sai("Mỗi tài khoản chỉ được gán duy nhất 1 vai trò.");
        if (!ROLES.containsAll(roles)) throw ApiException.sai("Vai trò không hợp lệ.");
        return roles;
    }

    public Res createUser(Body in) {
        me.require("ADMIN");
        Set<String> roles = singleRole(in, "SV");
        String password = in.str("password");
        if (!password.isEmpty() && password.length() < 8) throw ApiException.sai("Mật khẩu phải có ít nhất 8 ký tự.");
        if (in.str("ma_nd").isEmpty() || in.str("ho_ten").isEmpty() || in.str("email").isEmpty()) {
            throw ApiException.sai("Vui lòng nhập đầy đủ mã số, họ tên và email.");
        }
        if (users.demTrung(in.str("ma_nd"), in.str("email")) > 0) throw ApiException.xungDot("Mã người dùng hoặc email đã tồn tại.");
        insert(in, roles, password.isEmpty() ? "123456" : password);
        audit.log("TAO_TAI_KHOAN", "nguoi_dung", in.str("ma_nd"), null, Map.of("roles", roles));
        return Res.ok("Đã tạo tài khoản mới.");
    }

    /** Nhập hàng loạt (giao diện đọc tệp CSV rồi gửi dạng JSON). Bỏ qua dòng lỗi, báo từng dòng. */
    public Res importUsers(Body in) {
        me.require("ADMIN");
        List<?> rows = in.list("rows");
        if (rows.isEmpty()) throw ApiException.sai("File không có dòng dữ liệu nào.");
        if (rows.size() > 2000) throw ApiException.sai("Mỗi lần chỉ nhập tối đa 2000 dòng.");
        Set<String> departmentIds = new HashSet<>();
        departments.findAll().forEach(b -> departmentIds.add(b.maBoMon));
        List<String> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int created = 0;
        for (int i = 0; i < rows.size(); i++) {
            Body r = new Body(Body.asMap(rows.get(i)));
            String line = "Dòng " + (i + 2) + ": ";
            Set<String> roles = new LinkedHashSet<>();
            for (String x : r.strOr("roles", "SV").split("[;,|]")) if (!x.isBlank()) roles.add(x.trim().toUpperCase());
            if (r.str("ma_nd").isEmpty() || r.str("ho_ten").isEmpty() || !validEmail(r.str("email"))) {
                errors.add(line + "thiếu mã, họ tên hoặc email không hợp lệ.");
            } else if (roles.size() != 1 || !ROLES.containsAll(roles)) {
                errors.add(line + "mỗi tài khoản chỉ được gán đúng 1 vai trò hợp lệ (SV, GV, TBM, BCN, GVU hoặc ADMIN).");
            } else if (!r.str("ma_bo_mon").isEmpty() && !departmentIds.contains(r.str("ma_bo_mon"))) {
                errors.add(line + "mã bộ môn không tồn tại.");
            } else if (users.demTrung(r.str("ma_nd"), r.str("email")) > 0 || !seen.add(r.str("email").toLowerCase())) {
                errors.add(line + "mã hoặc email đã tồn tại.");
            } else {
                insert(r, roles, r.strOr("password", "123456"));
                created++;
            }
        }
        audit.log("NHAP_NGUOI_DUNG", "nguoi_dung", null, null, Map.of("tao_moi", created, "loi", errors.size()));
        return Res.ok(Map.of("created", created, "errors", errors.stream().limit(50).toList(), "error_count", errors.size()),
                "Đã nhập " + created + " tài khoản" + (errors.isEmpty() ? "." : ", " + errors.size() + " dòng lỗi."));
    }

    public Res updateRoles(String id, Body in) {
        me.require("ADMIN");
        Set<String> roles = singleRole(in, null);
        user(id);
        if (!roles.contains("ADMIN") && userRoles.existsByMaNdAndMaVaiTro(id, "ADMIN")
                && (id.equals(me.id()) || userRoles.countByMaVaiTro("ADMIN") <= 1)) {
            throw ApiException.xungDot("Không thể gỡ quyền quản trị của chính mình hoặc của quản trị viên cuối cùng.");
        }
        List<NguoiDungVaiTro> old = userRoles.findByMaNd(id);
        List<String> oldRoles = old.stream().map(r -> r.maVaiTro).toList();
        userRoles.deleteAll(old);
        userRoles.flush();
        grant(id, roles);
        audit.log("CAP_VAI_TRO_RBAC", "nguoi_dung_vai_tro", id, Map.of("roles", oldRoles), Map.of("roles", roles));
        return Res.ok("Đã cập nhật quyền vai trò.");
    }

    public Res toggleLock(String id) {
        me.require("ADMIN");
        if (id.equals(me.id())) throw ApiException.sai("Không thể tự khóa tài khoản của chính mình.");
        NguoiDung u = user(id);
        u.trangThaiKhoa = !u.trangThaiKhoa;
        if (u.trangThaiKhoa) sessions.findByMaNd(id).forEach(p -> p.daThuHoi = true);
        audit.log(u.trangThaiKhoa ? "KHOA_TAI_KHOAN" : "MO_KHOA_TAI_KHOAN", "nguoi_dung", id, null, Map.of("trang_thai_khoa", u.trangThaiKhoa));
        return Res.ok(Map.of("trang_thai_khoa", u.trangThaiKhoa), u.trangThaiKhoa ? "Đã khóa tài khoản và thu hồi phiên." : "Đã mở khóa tài khoản.");
    }

    public Res updateUser(String id, Body in) {
        me.require("ADMIN");
        NguoiDung u = user(id);
        Map<String, Object> changed = new LinkedHashMap<>();
        if (in.has("ho_ten")) {
            if (in.str("ho_ten").isEmpty()) throw ApiException.sai("Họ tên không được để trống.");
            u.hoTen = in.str("ho_ten");
            changed.put("ho_ten", u.hoTen);
        }
        if (in.has("email")) {
            if (!validEmail(in.str("email"))) throw ApiException.sai("Email không hợp lệ.");
            u.email = in.str("email");
            changed.put("email", u.email);
        }
        if (in.has("ma_bo_mon")) { u.maBoMon = in.orNull("ma_bo_mon"); changed.put("ma_bo_mon", in.str("ma_bo_mon")); }
        if (in.has("lop_hanh_chinh")) { u.lopHanhChinh = in.orNull("lop_hanh_chinh"); changed.put("lop_hanh_chinh", in.str("lop_hanh_chinh")); }
        if (!in.str("he_dao_tao").isEmpty()) { u.heDaoTao = heDaoTao(in.str("he_dao_tao")); changed.put("he_dao_tao", u.heDaoTao); }
        if (in.has("so_tc_tich_luy")) {
            Integer n = in.str("so_tc_tich_luy").isEmpty() ? null : in.intOr("so_tc_tich_luy", 0);
            if (n != null && (n < 0 || n > 300)) throw ApiException.sai("Số tín chỉ không hợp lệ.");
            u.soTcTichLuy = n;
            changed.put("so_tc_tich_luy", in.str("so_tc_tich_luy"));
        }
        if (in.has("hoc_phi_ok")) { u.hocPhiOk = flag(in.raw("hoc_phi_ok"), false); changed.put("hoc_phi_ok", u.hocPhiOk); }
        if (in.has("ky_luat_ok")) { u.kyLuatOk = flag(in.raw("ky_luat_ok"), false); changed.put("ky_luat_ok", u.kyLuatOk); }
        if (in.has("suc_khoe_ok")) { u.sucKhoeOk = flag(in.raw("suc_khoe_ok"), false); changed.put("suc_khoe_ok", u.sucKhoeOk); }
        if (changed.isEmpty()) throw ApiException.sai("Không có thông tin nào để cập nhật.");
        audit.log("CAP_NHAT_NGUOI_DUNG", "nguoi_dung", id, null, changed);
        return Res.ok("Đã cập nhật hồ sơ.");
    }

    public Res resetPassword(String id, Body in) {
        me.require("ADMIN");
        NguoiDung u = user(id);
        String pw = in.str("new_password");
        if (pw.isEmpty()) {
            String chars = "abcdefghjkmnpqrstuvwxyz23456789";
            SecureRandom random = new SecureRandom();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(chars.charAt(random.nextInt(chars.length())));
            pw = b.toString();
        } else if (pw.length() < 8) {
            throw ApiException.sai("Mật khẩu phải có ít nhất 8 ký tự.");
        }
        u.matKhauHash = passwords.encode(pw);
        u.phaiDoiMatKhau = true;
        audit.log("DAT_LAI_MAT_KHAU", "nguoi_dung", id, null, null);
        return Res.ok(Map.of("password", pw), "Đã đặt lại mật khẩu.");
    }


    private static LocalDate date(String v, String message) {
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw ApiException.sai(message);
        }
    }

    /** Sửa trọng số/tham số hoặc các mốc hạn của đợt hiện tại. */
    public Res updateCohort(Body in) {
        DotDoAn dot = rules.currentCohort();
        if (in.has("cau_hinh_trong_so_json")) {
            me.require("ADMIN"); // trọng số điểm: Quản trị viên (FR-01.4)
            if (scores.findAll().stream().anyMatch(d -> d.daKhoaSoHocPhan
                    && rules.topic(d.maDeTai).nhom().maDot.equals(dot.maDot))) {
                audit.logBlocked("CHAN_SUA_TRONG_SO_SAU_KHOA_SO", "dot_do_an", dot.maDot);
                throw ApiException.xungDot("Đợt đã có sinh viên khóa sổ học phần, không được chỉnh sửa trọng số điểm.");
            }
            Map<String, Object> cfg = in.map("cau_hinh_trong_so_json");
            List<String> keys = List.of("a11", "a12", "a13", "a14", "a22");
            if (keys.stream().anyMatch(cfg::containsKey)) {
                BigDecimal sum = BigDecimal.ZERO;
                for (String k : keys) {
                    if (!Body.isNumber(cfg.get(k))) throw ApiException.sai("Trọng số các thành phần điểm phải là số từ 0 đến 1.");
                    BigDecimal v = new BigDecimal(Body.text(cfg.get(k)));
                    if (v.signum() < 0 || v.compareTo(BigDecimal.ONE) > 0) throw ApiException.sai("Trọng số các thành phần điểm phải là số từ 0 đến 1.");
                    sum = sum.add(v);
                }
                if (sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.001")) > 0) {
                    throw ApiException.sai("Tổng trọng số các thành phần điểm phải bằng 100%.");
                }
            }
            for (String k : List.of("max_pdf_mb", "max_zip_mb")) { // giới hạn dung lượng tệp (FR-01.4)
                if (cfg.containsKey(k) && (!Body.isNumber(cfg.get(k)) || new BigDecimal(Body.text(cfg.get(k))).compareTo(BigDecimal.ONE) < 0
                        || new BigDecimal(Body.text(cfg.get(k))).compareTo(BigDecimal.valueOf(200)) > 0)) {
                    throw ApiException.sai("Giới hạn dung lượng tệp phải từ 1 đến 200 MB.");
                }
            }
            if (cfg.containsKey("min_group_members")) {
                if (!Body.isNumber(cfg.get("min_group_members")) || new BigDecimal(Body.text(cfg.get("min_group_members"))).compareTo(BigDecimal.ONE) < 0
                        || new BigDecimal(Body.text(cfg.get("min_group_members"))).compareTo(BigDecimal.TEN) > 0) {
                    throw ApiException.sai("Số thành viên tối thiểu mỗi nhóm phải từ 1 đến 10.");
                }
            }
            if (cfg.containsKey("max_group_members")) {
                if (!Body.isNumber(cfg.get("max_group_members")) || new BigDecimal(Body.text(cfg.get("max_group_members"))).compareTo(BigDecimal.ONE) < 0
                        || new BigDecimal(Body.text(cfg.get("max_group_members"))).compareTo(BigDecimal.TEN) > 0) {
                    throw ApiException.sai("Số thành viên tối đa mỗi nhóm phải từ 1 đến 10.");
                }
            }
            int effMin = new BigDecimal(Body.text(cfg.getOrDefault("min_group_members", dot.cauHinhTrongSoJson.getOrDefault("min_group_members", 3)))).intValue();
            int effMax = new BigDecimal(Body.text(cfg.getOrDefault("max_group_members", dot.cauHinhTrongSoJson.getOrDefault("max_group_members", 5)))).intValue();
            if (effMin > effMax) throw ApiException.sai("Số thành viên tối thiểu không được lớn hơn số thành viên tối đa.");
            if (cfg.containsKey("pass_score")) {
                if (!Body.isNumber(cfg.get("pass_score")) || new BigDecimal(Body.text(cfg.get("pass_score"))).signum() < 0
                        || new BigDecimal(Body.text(cfg.get("pass_score"))).compareTo(BigDecimal.TEN) > 0) {
                    throw ApiException.sai("Điểm đạt tối thiểu phải từ 0 đến 10.");
                }
            }
            Map<String, Object> merged = new LinkedHashMap<>(dot.cauHinhTrongSoJson);
            merged.putAll(cfg);
            dot.cauHinhTrongSoJson = merged;
            cohorts.save(dot);
            audit.log("CAU_HINH_THAM_SO_JSON", "dot_do_an", dot.maDot, null, cfg);
            return Res.ok("Đã cập nhật cấu hình tham số đợt.");
        }
        me.require("GVU"); // mốc hạn của đợt: Giáo vụ Khoa (FR-02.3)
        Map<String, Object> changed = new LinkedHashMap<>();
        MOC_HAN.forEach((key, set) -> {
            if (in.str(key).isEmpty()) return;
            set.accept(dot, date(in.str(key), "Ngày '" + key + "' phải đúng định dạng năm-tháng-ngày hợp lệ."));
            changed.put(key, in.str(key));
        });
        if (changed.isEmpty()) throw ApiException.sai("Không có thay đổi nào để lưu.");
        validateTimeline(dot);
        cohorts.save(dot);
        audit.log("CAP_NHAT_MOC_HAN", "dot_do_an", dot.maDot, null, changed);
        return Res.ok("Đã lưu lịch hạn đợt đồ án.");
    }

    private static void validateTimeline(DotDoAn d) {
        LocalDate[][] seq = {
                { d.hanNopDonBm01, d.hanDangKyNhom },
                { d.hanDangKyNhom, d.hanNopDeCuong },
                { d.hanNopDeCuong, d.hanNopBc1 },
                { d.hanNopBc1, d.hanNopBc2 },
                { d.hanNopBc2, d.hanNopHoSoBv },
                { d.hanNopHoSoBv, d.hanBaoVe },
                { d.hanBaoVe, d.hanChinhSuaBm11 },
                { d.hanNopDeCuong, d.hanDoiDeTai },
                { d.hanDoiDeTai, d.hanNopBc2 }
        };
        String[][] names = {
                { "Nộp đơn xin điều chỉnh", "Đăng ký nhóm" },
                { "Đăng ký nhóm", "Nộp đề cương" },
                { "Nộp đề cương", "Nộp BC1" },
                { "Nộp BC1", "Nộp BC2" },
                { "Nộp BC2", "Nộp hồ sơ bảo vệ" },
                { "Nộp hồ sơ bảo vệ", "Bảo vệ" },
                { "Bảo vệ", "Chỉnh sửa sau bảo vệ" },
                { "Nộp đề cương", "Đổi đề tài" },
                { "Đổi đề tài", "Nộp BC2" }
        };
        LocalDate[] all = { d.hanNopDonBm01, d.hanDangKyNhom, d.hanNopDeCuong, d.hanDoiDeTai, d.hanNopBc1, d.hanNopBc2, d.hanNopHoSoBv, d.hanBaoVe, d.hanChinhSuaBm11 };
        for (LocalDate dt : all) {
            if (dt != null && (dt.isBefore(d.ngayBatDau) || dt.isAfter(d.ngayKetThuc))) {
                throw ApiException.sai("Các mốc hạn phải nằm trong khoảng thời gian của đợt (" + d.ngayBatDau + " đến " + d.ngayKetThuc + ").");
            }
        }
        for (int i = 0; i < seq.length; i++) {
            if (seq[i][0] != null && seq[i][1] != null && seq[i][1].isBefore(seq[i][0])) {
                throw ApiException.sai("Mốc '" + names[i][1] + "' không được sớm hơn mốc '" + names[i][0] + "'.");
            }
        }
    }

    /** Tạo đợt mới. Đợt có ngày bắt đầu muộn nhất là đợt hiện tại. */
    /** Mốc để trống được gợi ý theo lịch 15 tuần tính từ ngày bắt đầu (như đợt mẫu), không vượt quá ngày kết thúc; Giáo vụ sửa được. */
    private static void suggestDeadlines(DotDoAn d) {
        if (d.hanNopDonBm01 == null) d.hanNopDonBm01 = suggest(d, 7);
        if (d.hanDangKyNhom == null) d.hanDangKyNhom = suggest(d, 14);
        if (d.hanNopDeCuong == null) d.hanNopDeCuong = suggest(d, 28);
        if (d.hanNopBc1 == null) d.hanNopBc1 = suggest(d, 49);
        if (d.hanDoiDeTai == null) d.hanDoiDeTai = suggest(d, 56);
        if (d.hanNopBc2 == null) d.hanNopBc2 = suggest(d, 70);
        if (d.hanNopHoSoBv == null) d.hanNopHoSoBv = suggest(d, 98);
        if (d.hanBaoVe == null) d.hanBaoVe = suggest(d, 105);
        if (d.hanChinhSuaBm11 == null) d.hanChinhSuaBm11 = suggest(d, 119);
    }

    private static LocalDate suggest(DotDoAn d, int days) {
        LocalDate x = d.ngayBatDau.plusDays(days);
        return x.isAfter(d.ngayKetThuc) ? d.ngayKetThuc : x;
    }

    public Res createCohort(Body in) {
        me.require("GVU"); // mở đợt: Giáo vụ Khoa (FR-02.3)
        String year = in.str("nam_hoc");
        if (!year.matches("\\d{4}-\\d{4}") || Integer.parseInt(year.substring(5)) != Integer.parseInt(year.substring(0, 4)) + 1) {
            throw ApiException.sai("Năm học phải có dạng 2026-2027 (hai năm liên tiếp).");
        }
        String message = "Vui lòng nhập ngày bắt đầu và ngày kết thúc của đợt.";
        LocalDate from = date(in.str("ngay_bat_dau"), message), to = date(in.str("ngay_ket_thuc"), message);
        if (to.isBefore(from)) throw ApiException.sai("Ngày kết thúc phải sau ngày bắt đầu.");
        DotDoAn current = cohorts.findFirstByOrderByNgayBatDauDesc().orElse(null);
        if (current != null && !from.isAfter(current.ngayBatDau)) {
            throw ApiException.sai("Ngày bắt đầu của đợt mới phải sau ngày bắt đầu của đợt hiện tại (" + current.ngayBatDau + ").");
        }
        DotDoAn dot = new DotDoAn();
        dot.namHoc = year;
        dot.ngayBatDau = from;
        dot.ngayKetThuc = to;
        MOC_HAN.forEach((key, set) -> {
            if (!in.str(key).isEmpty()) set.accept(dot, date(in.str(key), "Mốc hạn không hợp lệ."));
        });
        suggestDeadlines(dot);
        validateTimeline(dot);
        int n = 1;
        do dot.maDot = "DOT-" + year.substring(0, 4) + "-" + n++;
        while (cohorts.existsById(dot.maDot));
        dot.cauHinhTrongSoJson = current != null ? new LinkedHashMap<>(current.cauHinhTrongSoJson)
                : Map.of("a11", 0.05, "a12", 0.10, "a13", 0.15, "a14", 0.15, "a22", 0.55);
        cohorts.save(dot);
        audit.log("TAO_DOT_MOI", "dot_do_an", dot.maDot, null, Map.of("nam_hoc", year));
        return Res.ok(Map.of("ma_dot", dot.maDot), "Đã tạo đợt mới. Đợt này là đợt hiện tại; dữ liệu đợt cũ được chuyển vào kho lưu trữ.");
    }
}
