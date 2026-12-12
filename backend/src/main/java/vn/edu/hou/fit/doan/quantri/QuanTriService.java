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




    public Res createUser(Body in) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Mật khẩu phải có ít nhất 8 ký tự.
        //  - Vui lòng nhập đầy đủ mã số, họ tên và email.
        //  - Mã người dùng hoặc email đã tồn tại.
        //  - Thành công: Đã tạo tài khoản mới.
        throw new UnsupportedOperationException("TODO: createUser");
    }

    /** Nhập hàng loạt (giao diện đọc tệp CSV rồi gửi dạng JSON). Bỏ qua dòng lỗi, báo từng dòng. */
    public Res importUsers(Body in) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - File không có dòng dữ liệu nào.
        //  - Mỗi lần chỉ nhập tối đa 2000 dòng.
        throw new UnsupportedOperationException("TODO: importUsers");
    }

    public Res updateRoles(String id, Body in) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Người dùng phải có ít nhất 1 vai trò.
        //  - Không thể gỡ quyền quản trị của chính mình hoặc của quản trị viên cuối cùng.
        //  - Thành công: Đã cập nhật quyền vai trò.
        throw new UnsupportedOperationException("TODO: updateRoles");
    }

    public Res toggleLock(String id) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Không thể tự khóa tài khoản của chính mình.
        throw new UnsupportedOperationException("TODO: toggleLock");
    }

    public Res updateUser(String id, Body in) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Họ tên không được để trống.
        //  - Không có thông tin nào để cập nhật.
        //  - Thành công: Đã cập nhật hồ sơ.
        throw new UnsupportedOperationException("TODO: updateUser");
    }

    public Res resetPassword(String id, Body in) {
        // Vai trò được phép: ADMIN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Mật khẩu phải có ít nhất 8 ký tự.
        throw new UnsupportedOperationException("TODO: resetPassword");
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
        cohorts.save(dot);
        audit.log("CAP_NHAT_MOC_HAN", "dot_do_an", dot.maDot, null, changed);
        return Res.ok("Đã lưu lịch hạn đợt đồ án.");
    }

    /** Tạo đợt mới. Đợt có ngày bắt đầu muộn nhất là đợt hiện tại. */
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
