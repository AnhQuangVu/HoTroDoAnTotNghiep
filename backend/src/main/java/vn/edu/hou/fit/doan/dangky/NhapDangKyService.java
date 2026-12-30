package vn.edu.hou.fit.doan.dangky;

import java.util.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.quantri.QuanTriService;
import vn.edu.hou.fit.doan.tracuu.ReminderService;

/** Phân hệ 2.0 Quản lý đăng ký đề tài: Giáo vụ Khoa nhập danh sách sinh viên từ form đăng ký (2.3), gửi email nhắc (2.17) và gửi tài khoản cho sinh viên (2.18). */
@Service
public class NhapDangKyService {
    /** Tài khoản chưa được cấp mật khẩu: không chuỗi nào khớp nên chưa đăng nhập được. */
    public static final String CHUA_CAP_MAT_KHAU = "!";
    private static final int MOI_DOT_THU = 20;

    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final DonBm01Repo petitions;
    private final TopicRules rules;
    private final vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong;
    private final PasswordEncoder passwords;
    private final ReminderService mail;
    private final AuditService audit;
    private final Me me;

    public NhapDangKyService(NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, DonBm01Repo petitions, TopicRules rules, vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong, PasswordEncoder passwords,
                             ReminderService mail, AuditService audit, Me me) {
        this.users = users;
        this.userRoles = userRoles;
        this.petitions = petitions;
        this.rules = rules;
        this.hoiDong = hoiDong;
        this.passwords = passwords;
        this.mail = mail;
        this.audit = audit;
        this.me = me;
    }

    @Transactional
    public Res importForm(Body in) {
        me.require("GVU");
        List<List<String>> rows = new ArrayList<>();
        for (Object r : in.list("rows")) {
            if (!(r instanceof List<?> cells)) throw ApiException.sai("Tệp không đúng định dạng.");
            rows.add(cells.stream().map(Body::text).toList());
        }
        if (rows.size() < 2) throw ApiException.sai("Tệp không có dòng dữ liệu nào.");
        if (rows.size() > 2000) throw ApiException.sai("Mỗi lần chỉ nhập tối đa 2000 dòng.");
        String maDot = rules.currentCohort().maDot;
        List<String> loi = new ArrayList<>(), canhBao = new ArrayList<>();

        // sinh viên nộp form nhiều lần: lấy câu trả lời sau cùng
        Map<String, FormDangKy.Dong> theoMa = new LinkedHashMap<>();
        int nopLai = 0;
        for (FormDangKy.Dong d : FormDangKy.doc(rows)) {
            if (d.loi() != null) loi.add("Dòng " + d.so() + ": " + d.loi() + ".");
            else if (theoMa.put(d.maSv(), d) != null) nopLai++;
        }
        Map<String, String> chuEmail = new HashMap<>();
        Map<String, NguoiDung> coSan = new HashMap<>();
        users.findAll().forEach(u -> {
            coSan.put(u.maNd.toUpperCase(), u);
            chuEmail.put(u.email.toLowerCase(), u.maNd.toUpperCase());
        });

        int moi = 0, capNhat = 0, giuNguyen = 0;
        for (FormDangKy.Dong d : theoMa.values()) {
            String dong = "Dòng " + d.so() + " (" + d.hoTen() + "): ";
            NguoiDung u = coSan.get(d.maSv());
            if (u != null && !rules.hasRole(u.maNd, "SV")) {
                loi.add(dong + "mã này là tài khoản không phải sinh viên.");
                continue;
            }
            String chu = chuEmail.get(d.email().toLowerCase());
            if (chu != null && !chu.equals(d.maSv())) {
                loi.add(dong + "email đã dùng cho tài khoản " + chu + ".");
                continue;
            }
            boolean trongDot = u != null && maDot.equals(u.dkMaDot) && u.dkTrangThai != null;
            if (trongDot && "DA_DUYET".equals(u.dkTrangThai)) {
                giuNguyen++; // Khoa đã duyệt thì không ghi đè, nhưng số liệu kém đi thì phải nói ra
                String khac = java.util.stream.Stream.of(thayDoi(u, d), thongTinKhac(u, d)).filter(x -> !x.isEmpty()).collect(java.util.stream.Collectors.joining("; "));
                if (!khac.isEmpty()) canhBao.add(dong + "Khoa đã duyệt nên giữ nguyên, nhưng danh sách mới khác: " + khac + ".");
                continue;
            }
            if (trongDot && DangKyService.THOI_LAM.equals(u.dkTrangThai)) {
                canhBao.add(dong + "đã được ghi nhận thôi làm đồ án nên giữ nguyên.");
                continue;
            }
            String choLan2 = u == null ? null : hoiDong.dotChoLan2(u.maNd, maDot);
            if (choLan2 != null) {
                loi.add(dong + "đang chờ bảo vệ lần 2 ở đợt " + choLan2 + " nên chưa đăng ký đợt này được.");
                continue;
            }
            // số liệu kém đi hoặc đổi khác thì kết quả "Đủ điều kiện" cũ không còn chắc đúng
            String doi = trongDot && "DU_DK".equals(u.dkTrangThai) ? thayDoi(u, d) : "";
            boolean taoMoi = u == null;
            if (taoMoi) {
                u = new NguoiDung();
                u.maNd = d.maSv();
                u.hoTen = d.hoTen();
                u.email = d.email();
                u.matKhauHash = CHUA_CAP_MAT_KHAU;
                u.phaiDoiMatKhau = true;
                chuEmail.put(d.email().toLowerCase(), d.maSv());
                moi++;
            } else {
                capNhat++;
            }
            ghi(u, d);
            u.dkMaDot = maDot;
            if (!trongDot) { // đã rà soát rồi thì giữ kết quả
                u.dkTrangThai = "CHO_RA_SOAT";
                u.dkGhiChu = null;
            } else if (!doi.isEmpty()) {
                u.dkTrangThai = "CHO_RA_SOAT";
                u.dkGhiChu = "Danh sách nhập lại có thay đổi: " + doi;
                canhBao.add(dong + doi + ", chuyển về chờ rà soát.");
            }
            users.save(u);
            if (taoMoi) {
                users.flush();
                NguoiDungVaiTro r = new NguoiDungVaiTro();
                r.maNd = u.maNd;
                r.maVaiTro = "SV";
                r.nguoiCap = me.id();
                userRoles.save(r);
            }
            String dotKhac = taoMoi ? null : hoiDong.dotKhac(u.maNd, maDot);
            if (dotKhac != null) canhBao.add(dong + "cần xem lại, " + dotKhac + ".");
            if (!d.canhBao().isEmpty()) canhBao.add(dong + String.join("; ", d.canhBao()) + ".");
        }
        audit.log("NHAP_DANH_SACH_DANG_KY", "nguoi_dung", maDot, null, Map.of("tao_moi", moi, "cap_nhat", capNhat, "loi", loi.size()));
        String message = "Đã nhập " + (moi + capNhat) + " sinh viên (" + moi + " sinh viên mới, chưa gửi tài khoản)"
                + (nopLai > 0 ? ", " + nopLai + " lần nộp lại lấy lần sau cùng" : "")
                + (giuNguyen > 0 ? ", " + giuNguyen + " sinh viên Khoa đã duyệt được giữ nguyên" : "")
                + (loi.isEmpty() ? "." : ", " + loi.size() + " dòng lỗi không nhập.");
        return Res.ok(Map.of("created", moi, "updated", capNhat, "errors", loi, "warnings", canhBao), message);
    }

    /** Thay đổi làm kết quả rà soát trước có thể sai: tín chỉ giảm, môn chưa học, lớp hoặc loại đăng ký khác đi. */
    private static String thayDoi(NguoiDung u, FormDangKy.Dong d) {
        List<String> out = new ArrayList<>();
        if (d.tinChi() != null && u.soTcTichLuy != null && d.tinChi() < u.soTcTichLuy) out.add("tín chỉ " + u.soTcTichLuy + " → " + d.tinChi());
        if (d.monChuaHoc() != null && !TopicRules.cungTen(d.monChuaHoc(), u.dkMonChuaHoc)) out.add("môn chưa học: " + d.monChuaHoc());
        if (d.lop() != null && u.lopHanhChinh != null && !d.lop().equals(u.lopHanhChinh)) out.add("lớp " + u.lopHanhChinh + " → " + d.lop());
        if (u.dkLoaiHocPhan != null && !d.loai().equals(u.dkLoaiHocPhan)) out.add("đổi loại đăng ký");
        return String.join("; ", out);
    }

    /** Thông tin khác đi nhưng không ảnh hưởng kết quả rà soát; chỉ báo khi giữ nguyên bản cũ. */
    private static String thongTinKhac(NguoiDung u, FormDangKy.Dong d) {
        List<String> out = new ArrayList<>();
        if (!d.email().equalsIgnoreCase(u.email)) out.add("email " + u.email + " → " + d.email());
        if (d.maNhom() != null && !d.maNhom().equals(u.dkMaNhom)) out.add("mã nhóm: " + d.maNhom());
        if (d.giangVien() != null && !TopicRules.cungTen(d.giangVien(), u.dkGvhdNguyenVong)) out.add("giảng viên mong muốn: " + d.giangVien());
        if (d.deTai() != null && !TopicRules.cungTen(d.deTai(), u.dkTenDeTai)) out.add("tên đề tài: " + d.deTai());
        return String.join("; ", out);
    }

    private static void ghi(NguoiDung u, FormDangKy.Dong d) {
        u.ngaySinh = d.ngaySinh();
        u.soDienThoai = d.dienThoai();
        u.chuyenNganh = d.chuyenNganh();
        if (d.lop() != null) u.lopHanhChinh = d.lop();
        if (d.tinChi() != null) u.soTcTichLuy = d.tinChi();
        String he = FormDangKy.heTheoLop(u.lopHanhChinh);
        u.heDaoTao = he != null ? he : d.loai().equals("KLTN") ? "CU_NHAN_KLTN" : "KY_SU_DATN";
        u.monBatBuocOk = d.hetMon() ? Boolean.TRUE : null; // còn môn thì Giáo vụ xem rồi mới kết luận
        u.dkMonChuaHoc = d.monChuaHoc();
        u.dkMonDangKy = d.monDangKy();
        u.dkSoTruong = d.soTruong();
        u.dkLoaiHocPhan = d.loai();
        u.dkMaNhom = d.maNhom();
        u.dkGvhdNguyenVong = d.giangVien();
        u.dkTenDeTai = d.deTai();
    }

    /**
     * Gửi tài khoản và mật khẩu tạm qua email. Chỉ gửi cho sinh viên đã được Ban Chủ nhiệm Khoa duyệt; không chọn sinh viên thì gửi cho mọi bạn đã duyệt mà chưa được cấp mật khẩu.
     * Không chạy trong một giao dịch: đợt thư nào gửi xong thì mật khẩu của các tài khoản đó phải được lưu ngay.
     */
    public Res sendAccounts(Body in) {
        me.require("GVU");
        String maDot = rules.currentCohort().maDot, ma = in.str("ma_sv");
        List<NguoiDung> list;
        if (ma.isEmpty()) {
            list = users.findByDkMaDotAndMatKhauHash(maDot, CHUA_CAP_MAT_KHAU).stream().filter(u -> daDuyet(u, maDot)).toList();
            if (list.isEmpty()) throw ApiException.xungDot("Không có sinh viên nào đã được Ban Chủ nhiệm Khoa duyệt mà đang chờ cấp tài khoản.");
        } else {
            NguoiDung u = users.findById(ma).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
            if (!maDot.equals(u.dkMaDot) || !rules.hasRole(u.maNd, "SV")) throw ApiException.xungDot("Sinh viên này không có trong danh sách đăng ký của đợt.");
            if (!daDuyet(u, maDot)) throw ApiException.xungDot("Ban Chủ nhiệm Khoa chưa duyệt sinh viên này nên chưa được gửi tài khoản.");
            if (!Boolean.TRUE.equals(u.phaiDoiMatKhau)) throw ApiException.xungDot("Sinh viên đã tự đặt mật khẩu. Nếu quên mật khẩu, hãy nhờ Quản trị viên đặt lại.");
            list = List.of(u);
        }
        if (!mail.configured()) throw ApiException.xungDot("Chưa cấu hình máy chủ thư (SMTP) nên chưa gửi được tài khoản. Có " + list.size() + " sinh viên đang chờ.");
        List<String> loi = new ArrayList<>();
        int sent = 0;
        List<NguoiDung> nhan = new ArrayList<>();
        for (NguoiDung u : list) {
            if (Boolean.TRUE.equals(u.trangThaiKhoa)) loi.add(u.hoTen + " (" + u.maNd + "): tài khoản đang bị khóa.");
            else nhan.add(u);
        }
        for (int dau = 0; dau < nhan.size(); dau += MOI_DOT_THU) {
            List<NguoiDung> dot = nhan.subList(dau, Math.min(nhan.size(), dau + MOI_DOT_THU));
            List<String> pw = dot.stream().map(u -> QuanTriService.matKhauTam()).toList();
            List<ReminderService.Thu> thu = new ArrayList<>();
            for (int i = 0; i < dot.size(); i++) {
                NguoiDung u = dot.get(i);
                thu.add(new ReminderService.Thu(u.email, "[FITHOU] Tài khoản hệ thống đồ án, khóa luận tốt nghiệp",
                        "Chào " + u.hoTen + ",\n\nTài khoản của bạn trên hệ thống đồ án, khóa luận tốt nghiệp:\n- Tên đăng nhập: " + u.maNd
                                + "\n- Mật khẩu tạm: " + pw.get(i) + "\n\nHệ thống sẽ yêu cầu đổi mật khẩu ở lần đăng nhập đầu tiên."
                                + " Không chuyển thư này cho người khác. Đây là thư tự động, không cần trả lời."));
            }
            sent += ghiKetQua(dot, pw, mail.sendMails(thu), loi);
        }
        audit.log("GUI_TAI_KHOAN_SV", "nguoi_dung", ma.isEmpty() ? maDot : ma, null, Map.of("da_gui", sent, "loi", loi.size()));
        return Res.ok(Map.of("sent", sent, "errors", loi), "Đã gửi tài khoản cho " + sent + "/" + list.size() + " sinh viên.");
    }

    /** Thư gửi được thì lưu mật khẩu tạm kèm trong thư (nếu có), không gửi được thì báo tên. Trả về số thư đã gửi. */
    private int ghiKetQua(List<NguoiDung> dot, List<String> pw, List<Boolean> ok, List<String> loi) {
        int sent = 0;
        for (int i = 0; i < dot.size(); i++) {
            NguoiDung u = dot.get(i);
            if (!ok.get(i)) {
                loi.add(u.hoTen + " (" + u.maNd + "): chưa gửi được.");
                continue;
            }
            if (pw.get(i) != null) {
                u.matKhauHash = passwords.encode(pw.get(i));
                u.phaiDoiMatKhau = true;
                users.save(u);
            }
            sent++;
        }
        return sent;
    }

    /** Được nhận tài khoản: Ban Chủ nhiệm Khoa đã duyệt danh sách có bạn đó, hoặc đã duyệt đơn xét riêng BM-01. */
    private boolean daDuyet(NguoiDung u, String maDot) {
        if (DangKyService.THOI_LAM.equals(u.dkTrangThai)) return false;
        return "DA_DUYET".equals(u.dkTrangThai)
                || petitions.existsByMaDotAndMaSvAndTrangThai(maDot, u.maNd, "DA_DUYET");
    }

    /**
     * Giáo vụ gửi email nhắc sinh viên chưa đủ điều kiện (2.17): {ma_sv, loi_nhan}; không chọn sinh viên thì nhắc tất cả.
     * Còn hạn nộp đơn xét riêng mà chưa có tài khoản thì thư kèm tài khoản, vì phải đăng nhập mới nộp được BM-01.
     */
    public Res remindStudents(Body in) {
        me.require("GVU");
        DotDoAn dot = rules.currentCohort();
        String maDot = dot.maDot, ma = in.str("ma_sv"), loiNhan = in.str("loi_nhan");
        List<NguoiDung> list = users.findByDkMaDotAndDkTrangThai(maDot, "KHONG_DU_DK").stream()
                .filter(u -> !Boolean.TRUE.equals(u.trangThaiKhoa) && !daDuyet(u, maDot) && (ma.isEmpty() || ma.equals(u.maNd))).toList();
        if (list.isEmpty()) throw ApiException.xungDot(ma.isEmpty() ? "Không có sinh viên nào chưa đủ điều kiện cần nhắc." : "Sinh viên này không thuộc danh sách chưa đủ điều kiện.");
        if (!mail.configured()) throw ApiException.xungDot("Chưa cấu hình máy chủ thư (SMTP) nên chưa gửi được email nhắc. Có " + list.size() + " sinh viên cần nhắc.");
        boolean conHan = dot.hanNopDonBm01 == null || !java.time.LocalDate.now().isAfter(dot.hanNopDonBm01);
        List<String> loi = new ArrayList<>();
        List<NguoiDung> nhan = new ArrayList<>();
        List<String> matKhau = new ArrayList<>();
        List<ReminderService.Thu> thu = new ArrayList<>();
        for (NguoiDung u : list) {
            if (u.email == null || u.email.isBlank()) {
                loi.add(u.hoTen + " (" + u.maNd + "): không có email.");
                continue;
            }
            String viec = "Bạn chưa đủ điều kiện làm đồ án, khóa luận tốt nghiệp"
                    + (u.dkGhiChu == null || u.dkGhiChu.isBlank() ? "." : ". Điều kiện còn thiếu: " + u.dkGhiChu.strip() + ".")
                    + " Vui lòng bổ sung hoặc liên hệ Giáo vụ Khoa.";
            String pw = null;
            if (conHan && !petitions.existsByMaDotAndMaSvAndTrangThaiNot(maDot, u.maNd, DangKyService.DA_KHEP)) {
                viec += "\n\nNếu muốn được xét riêng, bạn đăng nhập hệ thống, vào mục Đăng ký đề tài và nộp đơn xét riêng"
                        + (dot.hanNopDonBm01 == null ? "." : " trước hết ngày " + dot.hanNopDonBm01.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".")
                        + "\n- Tên đăng nhập: " + u.maNd;
                if (CHUA_CAP_MAT_KHAU.equals(u.matKhauHash)) {
                    pw = QuanTriService.matKhauTam();
                    viec += "\n- Mật khẩu tạm: " + pw + "\nHệ thống sẽ yêu cầu đổi mật khẩu ở lần đăng nhập đầu tiên. Không chuyển thư này cho người khác.";
                }
            }
            nhan.add(u);
            matKhau.add(pw);
            thu.add(new ReminderService.Thu(u.email, "[FITHOU] Nhắc bổ sung điều kiện làm đồ án, khóa luận tốt nghiệp", "Chào " + u.hoTen + ",\n\n" + viec
                    + (loiNhan.isEmpty() ? "" : "\n\nLời nhắn của Giáo vụ Khoa: " + loiNhan)));
        }
        int sent = 0;
        for (int dau = 0; dau < nhan.size(); dau += MOI_DOT_THU) {
            int cuoi = Math.min(nhan.size(), dau + MOI_DOT_THU);
            sent += ghiKetQua(nhan.subList(dau, cuoi), matKhau.subList(dau, cuoi), mail.sendMails(thu.subList(dau, cuoi)), loi);
        }
        audit.log("GUI_EMAIL_NHAC_SV", "nguoi_dung", ma.isEmpty() ? maDot : ma, null, Map.of("da_gui", sent, "loi", loi.size()));
        return Res.ok(Map.of("sent", sent, "errors", loi), "Đã gửi email nhắc cho " + sent + "/" + list.size() + " sinh viên.");
    }
}
