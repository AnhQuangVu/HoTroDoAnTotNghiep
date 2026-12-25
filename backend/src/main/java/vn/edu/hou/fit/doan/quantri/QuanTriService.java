package vn.edu.hou.fit.doan.quantri;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Phân hệ 1.0 Quản trị hệ thống: tài khoản, phân quyền, trọng số (1.3–1.8), đặt lại mật khẩu (1.10), nhập danh sách tài khoản (1.11). */
@Service
@Transactional
public class QuanTriService {
    private static final List<String> ROLES = List.of("ADMIN", "BCN", "GVU", "TBM", "GV", "SV");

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
        u.hocPhiOk = flag(in.raw("hoc_phi_ok"), true); // như sinh viên nhập từ form: chỉ ghi nợ khi Giáo vụ ghi nhận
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
        if (!validEmail(in.str("email"))) throw ApiException.sai("Email không hợp lệ.");
        if (users.demTrung(in.str("ma_nd"), in.str("email")) > 0) throw ApiException.xungDot("Mã người dùng hoặc email đã tồn tại.");
        boolean tuSinh = password.isEmpty();
        if (tuSinh) password = matKhauTam();
        insert(in, roles, password);
        audit.log("TAO_TAI_KHOAN", "nguoi_dung", in.str("ma_nd"), null, Map.of("roles", roles));
        return tuSinh ? Res.ok(Map.of("accounts", List.of(capMoi(in, password))), "Đã tạo tài khoản mới.") : Res.ok("Đã tạo tài khoản mới.");
    }

    /** Mật khẩu tự sinh chỉ trả về một lần cho Quản trị viên, không lưu và không ghi nhật ký. */
    private static Map<String, Object> capMoi(Body in, String password) {
        return Map.of("ma_nd", in.str("ma_nd"), "ho_ten", in.str("ho_ten"), "email", in.str("email"), "password", password);
    }

    /** Mật khẩu tạm; người dùng phải đổi ở lần đăng nhập đầu. */
    public static String matKhauTam() {
        String chars = "abcdefghjkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10; i++) b.append(chars.charAt(random.nextInt(chars.length())));
        return b.toString();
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
        List<Map<String, Object>> accounts = new ArrayList<>();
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
            } else if (!r.str("password").isEmpty() && r.str("password").length() < 8) {
                errors.add(line + "mật khẩu phải có ít nhất 8 ký tự.");
            } else {
                String password = r.strOr("password", matKhauTam());
                insert(r, roles, password);
                if (r.str("password").isEmpty()) accounts.add(capMoi(r, password));
                created++;
            }
        }
        audit.log("NHAP_NGUOI_DUNG", "nguoi_dung", null, null, Map.of("tao_moi", created, "loi", errors.size()));
        return Res.ok(Map.of("created", created, "accounts", accounts, "errors", errors.stream().limit(50).toList(), "error_count", errors.size()),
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
            if (users.demEmailNguoiKhac(id, in.str("email")) > 0) throw ApiException.xungDot("Email này đã thuộc tài khoản khác.");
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
            pw = matKhauTam();
        } else if (pw.length() < 8) {
            throw ApiException.sai("Mật khẩu phải có ít nhất 8 ký tự.");
        }
        u.matKhauHash = passwords.encode(pw);
        u.phaiDoiMatKhau = true;
        sessions.findByMaNd(id).forEach(p -> p.daThuHoi = true);
        audit.log("DAT_LAI_MAT_KHAU", "nguoi_dung", id, null, null);
        return Res.ok(Map.of("password", pw), "Đã đặt lại mật khẩu.");
    }

    /** Sửa trọng số và tham số của đợt hiện tại. */
    public Res updateWeights(Body in) {
        DotDoAn dot = rules.currentCohort();
        me.require("ADMIN"); // trọng số điểm: Quản trị viên (FR-01.4)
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
        // Mức cảnh báo trùng đề tài: chỉ để cảnh báo, không chặn đăng ký.
        for (String k : List.of("trung_can_xem", "trung_cao")) {
            if (cfg.containsKey(k) && (!Body.isNumber(cfg.get(k)) || new BigDecimal(Body.text(cfg.get(k))).compareTo(BigDecimal.ONE) < 0
                    || new BigDecimal(Body.text(cfg.get(k))).compareTo(BigDecimal.valueOf(100)) > 0)) {
                throw ApiException.sai("Mức cảnh báo trùng đề tài phải từ 1 đến 100%.");
            }
        }
        BigDecimal canXem = new BigDecimal(Body.text(cfg.getOrDefault("trung_can_xem", dot.cauHinhTrongSoJson.getOrDefault("trung_can_xem", 15))));
        BigDecimal cao = new BigDecimal(Body.text(cfg.getOrDefault("trung_cao", dot.cauHinhTrongSoJson.getOrDefault("trung_cao", 50))));
        if (canXem.compareTo(cao) >= 0) throw ApiException.sai("Mức “Cần xem lại” phải nhỏ hơn mức “Trùng cao”.");
        // Đổi công thức khi đã có điểm tổng kết thì một đợt có hai cách tính.
        Map<String, String> macDinh = Map.of("a11", "0.05", "a12", "0.10", "a13", "0.15", "a14", "0.15", "a22", "0.55", "pass_score", "4.0");
        boolean doiCongThuc = macDinh.keySet().stream().anyMatch(k -> cfg.containsKey(k) && new BigDecimal(Body.text(cfg.get(k)))
                .compareTo(new BigDecimal(Body.text(dot.cauHinhTrongSoJson.getOrDefault(k, macDinh.get(k))))) != 0);
        if (doiCongThuc && scores.findAll().stream().anyMatch(d -> d.daKhoaSoHocPhan && rules.topic(d.maDeTai).nhom().maDot.equals(dot.maDot))) {
            audit.logBlocked("CHAN_SUA_TRONG_SO_SAU_KHOA_SO", "dot_do_an", dot.maDot);
            throw ApiException.xungDot("Đợt đã có sinh viên khóa sổ học phần, không đổi trọng số hoặc điểm đạt được nữa.");
        }
        if (doiCongThuc && scores.findAll().stream().anyMatch(d -> d.diemTongKet != null && rules.topic(d.maDeTai).nhom().maDot.equals(dot.maDot))) {
            throw ApiException.xungDot("Đợt đã có sinh viên được tính điểm tổng kết, không đổi trọng số hoặc điểm đạt được nữa.");
        }
        Map<String, Object> merged = new LinkedHashMap<>(dot.cauHinhTrongSoJson);
        merged.putAll(cfg);
        dot.cauHinhTrongSoJson = merged;
        cohorts.save(dot);
        audit.log("CAU_HINH_THAM_SO_JSON", "dot_do_an", dot.maDot, null, cfg);
        return Res.ok("Đã cập nhật cấu hình tham số đợt.");
    }
}
