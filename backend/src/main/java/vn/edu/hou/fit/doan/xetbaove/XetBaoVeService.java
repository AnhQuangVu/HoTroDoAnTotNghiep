package vn.edu.hou.fit.doan.xetbaove;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.tracuu.ReminderService;

/**
 * Phân hệ 4 Quản lý xét bảo vệ, chức năng 4.1–4.10.
 * QT-10 đến QT-13: đăng ký bảo vệ, hồ sơ BM-09, phản biện, phiếu BM-07 và BM-08.
 */
@Service
@Transactional
public class XetBaoVeService {
    private final HoSoBaoVeRepo dossiers;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final NguoiDungRepo users;
    private final PhanBoDeTaiRepo slots;
    private final HoiDongRepo councils;
    private final TopicRules rules;
    private final LichSuTaiLieuRepo history;
    private final AuditService audit;
    private final Me me;
    private final ThanhVienNhomRepo members;
    private final DeTaiRepo topics;
    private final ReminderService mail;

    public XetBaoVeService(HoSoBaoVeRepo dossiers, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users,
                           PhanBoDeTaiRepo slots, HoiDongRepo councils, LichSuTaiLieuRepo history, TopicRules rules, AuditService audit, Me me,
                           ThanhVienNhomRepo members, DeTaiRepo topics, ReminderService mail) {
        this.dossiers = dossiers;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.users = users;
        this.slots = slots;
        this.councils = councils;
        this.history = history;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
        this.members = members;
        this.topics = topics;
        this.mail = mail;
    }

    private boolean verified(long topic) { return dossiers.findByMaDeTai(topic).map(h -> h.duDieuKienHoSo).orElse(false); }

    private boolean inDefenseCouncil(long topic) {
        return slots.findByMaDeTai(topic).stream()
                .anyMatch(p -> councils.findById(p.maHd).map(h -> h.loaiHd.equals("BAO_VE")).orElse(false));
    }

    /**
     * Đủ hồ sơ, GVHD đồng ý (BM-07) và GVPB đề nghị được bảo vệ (BM-08) thì vào danh sách lập hội đồng.
     * Một trong hai người không đồng ý thì không được bảo vệ và nhận điểm 0 (Phụ lục 20.1, mục 6d).
     */
    private void promote(long topic) {
        DeTai dt = rules.topic(topic).dt();
        int rank = TopicRules.rank(dt);
        if (rank < 4 || rank > 5) return;
        var all = reviews.findByMaDeTai(topic);
        boolean refused = all.stream().anyMatch(n -> !n.ketLuanChoBaoVe);
        boolean wasRefused = dt.trangThaiDeTai.equals("KHONG_DU_DK");
        if (refused || wasRefused) {
            for (String sv : rules.memberIds(dt.maNhom)) {
                DiemHocPhan d = rules.editableScore(topic, sv);
                d.a22_55 = refused ? BigDecimal.ZERO : null;
                d.diemTongKet = refused ? BigDecimal.ZERO : null;
            }
        }
        long agreed = all.stream().filter(n -> n.ketLuanChoBaoVe).count();
        dt.trangThaiDeTai = refused ? "KHONG_DU_DK" : agreed == 2 && verified(topic) ? "DU_DK_BAO_VE" : "DA_CHAM_BC2";
    }

    /** QT-12: giảng viên phản biện góp ý cần sửa trước khi ghi đề nghị. */
    public Res reviewerFeedback(long id, Body in) {
        me.require("GV");
        String content = in.str("noi_dung");
        if (content.isEmpty()) throw ApiException.sai("Vui lòng ghi nội dung cần sửa.");
        var t = rules.topic(id);
        if (!me.id().equals(t.dt().maGvpb)) throw ApiException.cam("Chỉ giảng viên phản biện được phân công mới góp ý được.");
        if (reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB").isPresent()) throw ApiException.xungDot("Đã ghi phiếu nhận xét phản biện, không mở lại vòng góp ý.");
        // Sinh viên chưa trả lời góp ý trước thì nối thêm, không làm mất góp ý đó.
        boolean chuaTraLoi = t.dt().pbYeuCauSua != null && t.dt().pbPhanHoi == null;
        t.dt().pbYeuCauSua = chuaTraLoi ? t.dt().pbYeuCauSua + "\n" + content : content;
        t.dt().pbPhanHoi = null;
        t.dt().pbTepSuaUrl = null;
        audit.log("GVPB_YEU_CAU_SUA", "de_tai", id, null, Map.of("noi_dung", content));
        return Res.ok("Đã gửi góp ý cho sinh viên.");
    }

    public Res reviewerResponse(long id, Body in) {
        var t = rules.memberTopic(id, 4, 5, "Không ở giai đoạn phản biện.");
        String content = in.str("noi_dung"), url = in.tep("tep_url", Body.TAI_LIEU);
        if (t.dt().pbYeuCauSua == null) throw ApiException.xungDot("Giảng viên phản biện chưa yêu cầu chỉnh sửa.");
        if (reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB").isPresent()) throw ApiException.xungDot("Giảng viên phản biện đã chốt phiếu nhận xét nên không thay bản sửa được nữa.");
        if (content.isEmpty() || url.isEmpty()) throw ApiException.sai("Vui lòng trả lời góp ý và tải lên bản đã sửa.");
        t.dt().pbPhanHoi = content;
        t.dt().pbTepSuaUrl = url;
        LichSuTaiLieu h = new LichSuTaiLieu(); // giữ lại từng lần để so bản sau với bản trước
        h.maDeTai = id;
        h.loaiTaiLieu = "SUA_PHAN_BIEN";
        h.phienBan = history.findByMaDeTaiAndLoaiTaiLieu(id, h.loaiTaiLieu).stream().mapToInt(x -> x.phienBan).max().orElse(0) + 1;
        h.tepUrl = url;
        h.gopY = t.dt().pbYeuCauSua;
        h.traLoi = content;
        history.save(h);
        audit.log("SV_NOP_BAN_SUA_PHAN_BIEN", "de_tai", id, null, Map.of("url", url));
        return Res.ok("Đã gửi bản sửa cho giảng viên phản biện.");
    }

    /** Giáo vụ ghi nhận sức khỏe, kỷ luật, học phí trước khi xét bảo vệ (FR-05.3). */
    public Res updateConditions(String sv, Body in) {
        me.require("GVU");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        if (!rules.hasRole(sv, "SV")) throw ApiException.sai("Tài khoản được chọn không phải sinh viên.");
        u.hocPhiOk = in.requireBool("hoc_phi_ok", "Vui lòng chọn tình trạng học phí.");
        u.kyLuatOk = in.requireBool("ky_luat_ok", "Vui lòng chọn tình trạng kỷ luật.");
        u.sucKhoeOk = in.requireBool("suc_khoe_ok", "Vui lòng chọn tình trạng sức khỏe.");
        if (in.bool("mon_bat_buoc_ok") != null) u.monBatBuocOk = in.bool("mon_bat_buoc_ok");
        if (!in.str("so_tc_tich_luy").isEmpty()) u.soTcTichLuy = in.intOr("so_tc_tich_luy", 0);
        audit.log("GHI_NHAN_DIEU_KIEN_BAO_VE", "nguoi_dung", sv, null,
                Map.of("hoc_phi_ok", u.hocPhiOk, "ky_luat_ok", u.kyLuatOk, "suc_khoe_ok", u.sucKhoeOk));
        return Res.ok("Đã ghi nhận điều kiện bảo vệ của sinh viên.");
    }

    public Res register(long id) {
        var t = rules.memberTopic(id, 4, 4, "Chỉ đăng ký bảo vệ sau khi đã hoàn thành báo cáo chuyên môn (BC2).");
        // Bị từ chối (0) thì được xin lại; đang chờ hoặc đã được phép thì không gửi đè.
        if (t.dt().dkBaoVeQt10 != 0) throw ApiException.xungDot("Đăng ký bảo vệ đang chờ cho phép hoặc đã được cho phép.");
        t.dt().dkBaoVeQt10 = 1;
        audit.log("NOP_PHIEU_TT_DK_BV_QT10", "de_tai", id, null, Map.of("dk_bao_ve_qt10", 1));
        return Res.ok("Đã gửi đăng ký bảo vệ, chờ giảng viên hướng dẫn cho phép.");
    }

    public Res permit(long id, Body in) {
        me.require("GV");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc không đồng ý.");
        var t = rules.topic(id);
        if (!me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ giảng viên hướng dẫn mới cho phép đăng ký bảo vệ.");
        if (t.dt().dkBaoVeQt10 != 1 || !t.dt().trangThaiDeTai.equals("DA_CHAM_BC2")) throw ApiException.xungDot("Không có đăng ký bảo vệ đang chờ cho phép.");
        String lyDo = ok ? "" : in.lyDoTraLai("sinh viên hoàn thiện rồi xin lại");
        t.dt().dkBaoVeQt10 = ok ? 2 : 0;
        audit.log(ok ? "GVHD_CHO_DANG_KY_BV" : "GVHD_KHONG_CHO_DANG_KY_BV", "de_tai", id, null, Map.of("dk_bao_ve_qt10", t.dt().dkBaoVeQt10, "ly_do", lyDo));
        return Res.ok(ok ? "Đã cho phép đăng ký bảo vệ." : "Đã từ chối đăng ký bảo vệ.");
    }

    public Res submitBm09(long id, Body in) {
        var t = rules.memberTopic(id, 4, 4, "Chưa thể nộp hồ sơ bảo vệ ở giai đoạn hiện tại.");
        if (t.dt().dkBaoVeQt10 != 2) throw ApiException.xungDot("Cần được giảng viên hướng dẫn cho phép đăng ký bảo vệ trước khi nộp hồ sơ.");
        if (verified(id)) throw ApiException.xungDot("Giáo vụ đã xác nhận hồ sơ bảo vệ của nhóm nên không nộp lại được.");
        LocalDate han = rules.cohortOf(t.nhom()).hanNopHoSoBv;
        if (han != null && LocalDate.now().isAfter(han) && yeuCauBoSung(id) == null) throw ApiException.xungDot("Đã quá hạn nộp hồ sơ bảo vệ.");
        // Đủ các bản mềm trong checklist BM-09 (FR-05.3).
        List<String> missing = new java.util.ArrayList<>();
        String[][] required = {{"bm02_url", "Phiếu thông tin đề tài"}, {"bao_cao_url", "Báo cáo toàn văn"}, {"tom_tat_url", "Bản tóm tắt"},
                {"slide_url", "Slide"}, {"source_code_url", "Mã nguồn"}};
        for (String[] x : required) {
            if (in.str(x[0]).isEmpty()) missing.add(x[1]);
        }
        if (!missing.isEmpty()) throw ApiException.sai("Hồ sơ còn thiếu: " + String.join(", ", missing) + ".");
        HoSoBaoVe h = dossiers.findByMaDeTai(id).orElseGet(HoSoBaoVe::new);
        Map<String, String> cu = new java.util.LinkedHashMap<>(); // bản của lần nộp trước
        if (h.maDeTai != null) {
            cu.put("HSBV_PHIEU_TT", h.bm02Url);
            cu.put("HSBV_BAO_CAO", h.baoCaoUrl);
            cu.put("HSBV_TOM_TAT", h.tomTatUrl);
            cu.put("HSBV_SLIDE", h.slideUrl);
            cu.put("HSBV_MA_NGUON", h.sourceCodeUrl);
        }
        h.maDeTai = id;
        h.bm02Url = in.tep("bm02_url", Body.TAI_LIEU);
        h.baoCaoUrl = in.tep("bao_cao_url", Body.TAI_LIEU);
        h.tomTatUrl = in.tep("tom_tat_url", Body.TAI_LIEU);
        h.slideUrl = in.tep("slide_url", Body.SLIDE);
        h.sourceCodeUrl = in.tep("source_code_url", "zip");
        h.duDieuKienHoSo = false;
        List<String> moi = List.of(h.bm02Url, h.baoCaoUrl, h.tomTatUrl, h.slideUrl, h.sourceCodeUrl);
        cu.forEach((loai, tep) -> {
            if (tep == null || moi.contains(tep)) return; // giữ nguyên tệp cũ thì không phải bản mới
            LichSuTaiLieu x = new LichSuTaiLieu();
            x.maDeTai = id;
            x.loaiTaiLieu = loai;
            x.phienBan = history.findByMaDeTaiAndLoaiTaiLieu(id, loai).stream().mapToInt(y -> y.phienBan).max().orElse(0) + 1;
            x.tepUrl = tep;
            history.save(x);
        });
        dossiers.save(h);
        audit.log("NOP_BM09_QT13", "ho_so_bao_ve_bm09", id, null, Map.of("bao_cao", h.baoCaoUrl));
        return Res.ok("Đã nộp bộ hồ sơ bảo vệ (chờ Giáo vụ kiểm tra).");
    }

    /** Nội dung Giáo vụ yêu cầu bổ sung hồ sơ bảo vệ; null khi không có hoặc nhóm đã nộp lại. */
    public String yeuCauBoSung(long id) {
        return audit.lyDoDangCho("YEU_CAU_BO_SUNG_HO_SO", String.valueOf(id), "NOP_BM09_QT13", String.valueOf(id));
    }

    private boolean khongAiDuDieuKien(DeTai dt) {
        return rules.memberIds(dt.maNhom).stream().noneMatch(sv -> TopicRules.eligible(users.findById(sv).orElseThrow()));
    }

    /**
     * Giáo vụ kết luận nhóm không đủ điều kiện bảo vệ: hết hạn mà chưa có hồ sơ, hoặc không sinh viên nào đủ điều kiện.
     * Không tự đặt điểm: báo cáo chưa có quy định điểm cho trường hợp này.
     */
    public Res concludeIneligible(long id, Body in) {
        me.require("GVU");
        var t = rules.topic(id);
        if (!t.dt().trangThaiDeTai.equals("DA_CHAM_BC2") || verified(id)) {
            throw ApiException.xungDot("Chỉ kết luận khi đề tài đã xong BC2 và chưa có hồ sơ bảo vệ được xác nhận.");
        }
        if (!khongAiDuDieuKien(t.dt())) {
            LocalDate han = rules.cohortOf(t.nhom()).hanNopHoSoBv;
            if (han == null || !LocalDate.now().isAfter(han)) throw ApiException.xungDot("Chưa hết hạn nộp hồ sơ bảo vệ nên chưa kết luận được.");
            if (dossiers.findByMaDeTai(id).isPresent() && yeuCauBoSung(id) == null) {
                throw ApiException.xungDot("Nhóm đã nộp hồ sơ. Hãy kiểm tra hồ sơ trước.");
            }
        }
        String lyDo = in.str("ly_do");
        if (lyDo.isEmpty()) throw ApiException.sai("Vui lòng ghi lý do không đủ điều kiện bảo vệ.");
        t.dt().trangThaiDeTai = "KHONG_DU_DK";
        audit.log("KET_LUAN_KHONG_DU_DK", "de_tai", id, Map.of("trang_thai", "DA_CHAM_BC2"), Map.of("trang_thai", "KHONG_DU_DK", "ly_do", lyDo));
        return Res.ok("Đã kết luận nhóm không đủ điều kiện bảo vệ.");
    }

    /** Xác nhận đủ hồ sơ, hoặc {approve: false, ly_do} để nhóm bổ sung (4.4). */
    public Res verifyBm09(long id, Body in) {
        me.require("GVU");
        var t = rules.topic(id);
        HoSoBaoVe h = dossiers.findByMaDeTai(id).orElseThrow(() -> ApiException.xungDot("Sinh viên chưa nộp hồ sơ bảo vệ."));
        if (TopicRules.rank(t.dt()) != 4) {
            throw ApiException.xungDot("Chỉ xác nhận hồ sơ khi đề tài đã xong báo cáo chuyên môn và chưa được xếp vào giai đoạn bảo vệ.");
        }
        if (yeuCauBoSung(id) != null) throw ApiException.xungDot("Đang chờ nhóm nộp lại hồ sơ đã bổ sung.");
        if (Boolean.FALSE.equals(in.bool("approve"))) {
            if (h.duDieuKienHoSo) throw ApiException.xungDot("Hồ sơ đã được xác nhận đủ, không yêu cầu bổ sung được nữa.");
            String lyDo = in.lyDoTraLai("nhóm biết cần bổ sung gì");
            audit.log("YEU_CAU_BO_SUNG_HO_SO", "de_tai", id, null, Map.of("ly_do", lyDo));
            return Res.ok("Đã yêu cầu nhóm bổ sung hồ sơ.");
        }
        if (khongAiDuDieuKien(t.dt())) {
            throw ApiException.xungDot("Không sinh viên nào trong nhóm đủ điều kiện bảo vệ (sức khỏe, kỷ luật, học phí).");
        }
        h.duDieuKienHoSo = true;
        promote(id);
        audit.log("XAC_NHAN_BM09_CHUYEN_QT07", "ho_so_bao_ve_bm09", id, null, Map.of("du_dieu_kien_ho_so", true));
        return Res.ok("Đã xác nhận hồ sơ đủ, chuyển phân công phản biện.");
    }

    public Res assignGvpb(long id, Body in) {
        me.require("TBM", "BCN");
        if (Boolean.FALSE.equals(in.bool("approve"))) return returnGvpb(id, in);
        var t = rules.topic(id);
        String gv = in.str("ma_gv");
        if (me.is("BCN")) { // Khoa chỉ duyệt người Trưởng bộ môn đã đề xuất (4.6)
            String proposed = t.dt().maGvpbDeXuat;
            if (proposed == null || proposed.equals(t.dt().maGvpb)) throw ApiException.xungDot("Đề tài không có đề xuất phản biện đang chờ duyệt.");
            if (!gv.isEmpty() && !gv.equals(proposed)) {
                throw ApiException.xungDot("Khoa chỉ duyệt giảng viên bộ môn đã đề xuất. Muốn đổi người thì trả lại để Trưởng bộ môn đề xuất lại.");
            }
            gv = proposed;
        }
        if (gv.isEmpty()) throw ApiException.sai("Vui lòng chọn giảng viên phản biện.");
        if (gv.equals(t.nhom().maGvhd)) {
            throw ApiException.xungDot("Giảng viên hướng dẫn không được làm phản biện cho chính đề tài của nhóm mình. Hãy chọn giảng viên khác.");
        }
        if (!rules.hasRole(gv, "GV")) throw ApiException.sai("Tài khoản được chọn không phải giảng viên.");
        if (!verified(id) || TopicRules.rank(t.dt()) < 4) {
            throw ApiException.xungDot("Chỉ phân công phản biện sau khi Giáo vụ xác nhận hồ sơ bảo vệ đã đủ.");
        }
        if (TopicRules.rank(t.dt()) >= 6) throw ApiException.xungDot("Đề tài đã bảo vệ, không đổi giảng viên phản biện được nữa.");
        if (t.dt().maGvpb != null && !gv.equals(t.dt().maGvpb) && reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB").isPresent()) {
            throw ApiException.xungDot("Giảng viên phản biện hiện tại đã lập phiếu nhận xét nên không đổi người được nữa.");
        }
        if (me.is("TBM")) {
            String dept = users.findById(me.id()).orElseThrow().maBoMon;
            if (dept != null && !dept.equals(t.nhom().maBoMon)) throw ApiException.cam("Bạn chỉ đề xuất phản biện cho đề tài thuộc bộ môn của mình.");
            t.dt().maGvpbDeXuat = gv;
            audit.log("TBM_DE_XUAT_GVPB", "de_tai", id, null, Map.of("ma_gvpb_de_xuat", gv));
            return Res.ok("Đã đề xuất giảng viên phản biện.");
        }
        audit.log("BCN_PHE_DUYET_GVPB_UC09B", "de_tai", id, Collections.singletonMap("ma_gvpb", t.dt().maGvpb), Map.of("ma_gvpb", gv));
        t.dt().maGvpb = gv;
        topics.flush(); // dữ liệu ghi được rồi mới gửi thư
        return Res.ok("Đã phê duyệt giảng viên phản biện." + baoPhanBien(t, gv));
    }

    /** Báo giảng viên phản biện và từng sinh viên, kèm cách liên hệ để hẹn gặp xem sản phẩm. Thư không gửi được thì quyết định duyệt vẫn giữ. */
    private String baoPhanBien(TopicRules.Topic t, String gv) {
        if (!mail.configured()) return " Chưa cấu hình máy chủ thư nên chưa gửi được email báo phản biện và sinh viên.";
        NguoiDung pb = users.findById(gv).orElseThrow();
        List<ThanhVienNhom> nhom = members.findByMaNhom(t.nhom().maNhom);
        StringBuilder ds = new StringBuilder();
        for (ThanhVienNhom m : nhom) {
            NguoiDung sv = users.findById(m.maSv).orElseThrow();
            ds.append("\n- ").append(sv.hoTen).append(" (").append(sv.maNd).append(")");
            if (sv.lopHanhChinh != null) ds.append(", lớp ").append(sv.lopHanhChinh);
            if (Boolean.TRUE.equals(m.laTruongNhom)) ds.append(", nhóm trưởng");
            if (coGiaTri(sv.email)) ds.append(", email ").append(sv.email);
            if (coGiaTri(sv.soDienThoai)) ds.append(", điện thoại ").append(sv.soDienThoai);
        }
        String hd = t.nhom().maGvhd == null ? "" : users.findById(t.nhom().maGvhd).map(u -> "\nGiảng viên hướng dẫn: " + u.hoTen + (coGiaTri(u.email) ? ", email " + u.email : "")).orElse("");
        String deTai = "\n\nĐề tài: " + t.dt().tenDeTai + "\nNhóm: " + t.nhom().tenNhom + hd, cuoi = " Đây là thư tự động, vui lòng không trả lời thư này.";
        List<NguoiDung> nhan = new ArrayList<>(List.of(pb));
        nhom.forEach(m -> nhan.add(users.findById(m.maSv).orElseThrow()));
        List<String> chuaGui = new ArrayList<>();
        nhan.removeIf(u -> !coGiaTri(u.email) && chuaGui.add(u.hoTen));
        List<Boolean> ok = mail.sendMails(nhan.stream().map(u -> u == pb
                ? new ReminderService.Thu(u.email, "[FITHOU] Phân công phản biện: " + t.dt().tenDeTai, "Kính gửi thầy/cô " + pb.hoTen
                        + ",\n\nBan Chủ nhiệm Khoa đã duyệt phân công thầy/cô phản biện đề tài sau." + deTai + "\nThành viên:" + ds
                        + "\n\nNếu cần gặp nhóm để xem sản phẩm, thầy/cô liên hệ theo thông tin trên. Hồ sơ và phiếu nhận xét có trên hệ thống, trang Xét bảo vệ." + cuoi)
                : new ReminderService.Thu(u.email, "[FITHOU] Giảng viên phản biện: " + t.dt().tenDeTai, "Chào " + u.hoTen
                        + ",\n\nBan Chủ nhiệm Khoa đã phân công giảng viên phản biện cho đề tài của nhóm bạn." + deTai
                        + "\nGiảng viên phản biện: " + pb.hoTen + (coGiaTri(pb.email) ? ", email " + pb.email : "") + (coGiaTri(pb.soDienThoai) ? ", điện thoại " + pb.soDienThoai : "")
                        + "\n\nNhóm chủ động liên hệ thầy/cô phản biện nếu cần hẹn gặp để trình bày sản phẩm." + cuoi)).toList());
        for (int i = 0; i < nhan.size(); i++) if (!ok.get(i)) chuaGui.add(nhan.get(i).hoTen);
        if (chuaGui.isEmpty()) return " Đã gửi email báo " + pb.hoTen + " và " + nhom.size() + " sinh viên.";
        return " Chưa gửi được email báo " + String.join(", ", chuaGui) + "." + (chuaGui.size() <= nhom.size() ? " Những người còn lại đã nhận email." : "");
    }

    private static boolean coGiaTri(String s) { return s != null && !s.isBlank(); }

    /** QT-11: Ban Chủ nhiệm Khoa không đồng ý thì trả lại để Trưởng bộ môn đề xuất người khác. */
    private Res returnGvpb(long id, Body in) {
        me.require("BCN");
        var t = rules.topic(id);
        String gv = t.dt().maGvpbDeXuat;
        if (gv == null || gv.equals(t.dt().maGvpb)) throw ApiException.xungDot("Đề tài không có đề xuất phản biện đang chờ duyệt.");
        String lyDo = in.lyDoTraLai("Trưởng bộ môn đề xuất lại");
        t.dt().maGvpbDeXuat = null;
        audit.log("BCN_KHONG_DUYET_GVPB", "de_tai", id, Map.of("ma_gvpb_de_xuat", gv), Map.of("ly_do", lyDo));
        return Res.ok("Đã trả lại để Trưởng bộ môn phân công lại.");
    }

    public Res saveReview(long id, Body in) {
        me.require("GV");
        String kind = in.strOr("loai_phieu", "BM07_GVHD");
        String content = in.str("noi_dung_nhan_xet");
        boolean agree = in.requireBool("ket_luan_cho_bao_ve", "Vui lòng chọn kết luận cho bảo vệ hay không.");
        List<String> questions = in.list("cau_hoi_phan_bien").stream().map(Body::text).filter(s -> !s.isEmpty()).toList();
        if (content.isEmpty()) throw ApiException.sai("Vui lòng nhập nội dung nhận xét.");
        if (!kind.equals("BM07_GVHD") && !kind.equals("BM08_GVPB")) throw ApiException.sai("Loại phiếu không hợp lệ.");
        boolean bm07 = kind.equals("BM07_GVHD");
        if (!bm07 && agree && questions.size() < 2) throw ApiException.sai("Phiếu nhận xét phản biện phải có tối thiểu 02 câu hỏi phản biện.");

        var t = rules.topic(id);
        if (bm07 && !me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ giảng viên hướng dẫn mới ghi được phiếu nhận xét hướng dẫn.");
        if (!bm07 && !me.id().equals(t.dt().maGvpb)) throw ApiException.cam("Chỉ giảng viên phản biện được phân công mới ghi được phiếu nhận xét phản biện.");
        if (TopicRules.rank(t.dt()) < 4) throw ApiException.xungDot("Đề tài chưa hoàn thành BC2 nên chưa thể ghi phiếu nhận xét.");
        if (TopicRules.rank(t.dt()) >= 6) throw ApiException.xungDot("Đề tài đã bảo vệ, không thể sửa phiếu nhận xét.");
        // KHONG_DU_DK mà không phiếu nào kết luận "không cho" thì đó là kết luận của Giáo vụ, lưu phiếu không được làm mất
        if (t.dt().trangThaiDeTai.equals("KHONG_DU_DK") && reviews.findByMaDeTai(id).stream().allMatch(x -> x.ketLuanChoBaoVe)) {
            throw ApiException.xungDot("Giáo vụ Khoa đã kết luận đề tài không đủ điều kiện bảo vệ nên không ghi phiếu nhận xét nữa.");
        }
        // GVHD đã cho đăng ký bảo vệ thì ghi phiếu được luôn, để hồ sơ lấy phiếu này từ hệ thống
        if (!verified(id) && !(bm07 && agree && t.dt().dkBaoVeQt10 == 2)) throw ApiException.xungDot("Hồ sơ bảo vệ chưa được Giáo vụ xác nhận nên chưa thể ghi phiếu nhận xét.");
        if (!agree && inDefenseCouncil(id)) throw ApiException.xungDot("Đề tài đã được xếp vào hội đồng bảo vệ, không đổi kết luận được nữa.");

        List<String> team = rules.memberIds(t.dt().maNhom);
        Map<String, Object> hd = in.map("diem_hd");   // BM-07: {ma_sv: {a11, a12}}
        Map<String, Object> pb = in.map("diem_pb");   // BM-08: {ma_sv: điểm}
        if (agree) {
            for (String sv : team) {
                if (bm07 && (!Body.isNumber(Body.asMap(hd.get(sv)).get("a11")) || !Body.isNumber(Body.asMap(hd.get(sv)).get("a12")))) {
                    throw ApiException.sai("Phiếu nhận xét hướng dẫn phải có điểm A11 và A12 của tất cả sinh viên (thang 0–10).");
                }
                if (!bm07 && !Body.isNumber(pb.get(sv))) throw ApiException.sai("Vui lòng nhập điểm phản biện cho tất cả sinh viên (thang 0–10).");
            }
        }
        NhanXet n = reviews.findByMaDeTaiAndLoaiPhieu(id, kind).orElseGet(NhanXet::new);
        n.maDeTai = id;
        n.maGv = me.id();
        n.loaiPhieu = kind;
        n.noiDungNhanXet = content;
        n.cauHoiPhanBien = questions;
        n.ketLuanChoBaoVe = agree;
        reviews.saveAndFlush(n);

        for (String sv : team) {
            if (bm07) {
                Map<String, Object> s = Body.asMap(hd.get(sv));
                if (!Body.isNumber(s.get("a11")) && !Body.isNumber(s.get("a12"))) continue;
                DiemHocPhan d = rules.editableScore(id, sv);
                if (Body.isNumber(s.get("a11"))) d.a11_5 = Body.score(s.get("a11"));
                if (Body.isNumber(s.get("a12"))) d.a12_10 = Body.score(s.get("a12"));
            } else if (Body.isNumber(pb.get(sv))) {
                DiemPhanBien d = reviewScores.findByMaNxAndMaSv(n.maNx, sv).orElseGet(DiemPhanBien::new);
                d.maNx = n.maNx;
                d.maSv = sv;
                d.diemPhanBien = Body.score(pb.get(sv));
                reviewScores.save(d);
            }
        }
        promote(id);
        audit.log(bm07 ? "NOP_BM07_UC14A" : "NOP_BM08_UC14B", "nhan_xet_bm07_bm08", n.maNx, null, Map.of("ket_luan", agree));
        if (!agree) audit.log("KET_LUAN_KHONG_CHO_BAO_VE", "de_tai", id, null, Map.of("ly_do", content));
        return Res.ok(Map.of("ma_nx", n.maNx), "Đã lưu phiếu nhận xét.");
    }
}
