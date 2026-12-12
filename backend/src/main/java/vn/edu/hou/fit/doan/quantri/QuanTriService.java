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


    /** Sửa trọng số/tham số hoặc các mốc hạn của đợt hiện tại. */
    public Res updateCohort(Body in) {
        // Vai trò được phép: ADMIN, GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Đợt đã có sinh viên khóa sổ học phần, không được chỉnh sửa trọng số điểm.
        //  - Trọng số các thành phần điểm phải là số từ 0 đến 1.
        //  - Tổng trọng số các thành phần điểm phải bằng 100%.
        //  - Không có thay đổi nào để lưu.
        //  - Thành công: Đã cập nhật cấu hình tham số đợt.
        //  - Thành công: Đã lưu lịch hạn đợt đồ án.
        throw new UnsupportedOperationException("TODO: updateCohort");
    }

    /** Tạo đợt mới. Đợt có ngày bắt đầu muộn nhất là đợt hiện tại. */
    public Res createCohort(Body in) {
        // Vai trò được phép: ADMIN, GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Năm học phải có dạng 2026-2027 (hai năm liên tiếp).
        //  - Ngày kết thúc phải sau ngày bắt đầu.
        //  - Ngày bắt đầu của đợt mới phải sau ngày bắt đầu của đợt hiện tại (
        throw new UnsupportedOperationException("TODO: createCohort");
    }
}
