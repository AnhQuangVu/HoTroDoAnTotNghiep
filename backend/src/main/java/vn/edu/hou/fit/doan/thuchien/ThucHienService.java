package vn.edu.hou.fit.doan.thuchien;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Phân hệ 3 Quản lý thực hiện đề tài, chức năng 3.1–3.9 (3.3–3.5 đổi tên đề tài ở DoiTenDeTaiService).
 * QT-06, QT-08, QT-09: sổ tiến độ BM-04, xét điều kiện và nộp hồ sơ dự BC1, BC2. Điểm BC do hội đồng chấm.
 */
@Service
@Transactional
public class ThucHienService {
    private final NopSanPhamDotRepo submissions;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;
    private final NhatKyRepo logs;

    public ThucHienService(NopSanPhamDotRepo submissions, TopicRules rules, AuditService audit, Me me, NhatKyRepo logs) {
        this.submissions = submissions;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
        this.logs = logs;
    }

    public Res submitProgress(long id, Body in) {
        var t = rules.memberTopic(id, 2, 5, "Chỉ nộp tiến độ khi đề tài đã được phê duyệt và chưa bảo vệ.");
        if (t.dt().trangThaiDeTai.equals("KHONG_DU_DK")) throw ApiException.xungDot("Đề tài không đủ điều kiện bảo vệ nên không nộp tiến độ nữa.");
        String moc = in.strOr("moc_tien_do", "TUAN_BM04");
        int week = in.intOr("tuan_thu", 1);
        String report = in.tep("tep_bao_cao_url", Body.TAI_LIEU);
        String source = in.tep("tep_source_url", "zip");
        if (!List.of("TUAN_BM04", "BC1", "BC2").contains(moc)) throw ApiException.sai("Mốc nộp không hợp lệ.");
        if (report.isEmpty()) throw ApiException.sai("Vui lòng tải lên tệp báo cáo.");
        if (week < 1 || week > 15) throw ApiException.sai("Tuần thực hiện phải từ 1 đến 15.");
        if (!moc.equals("TUAN_BM04")) {
            if (!t.dt().trangThaiDeTai.equals("DU_DK_" + moc)) {
                throw ApiException.xungDot("Cần được giảng viên hướng dẫn đồng ý cho tham gia " + moc + " trước khi đăng ký và nộp hồ sơ.");
            }
            // Hội đồng chấm đúng bản Giáo vụ đã nhận, nên nhận rồi thì không thay tệp nữa.
            if (Boolean.TRUE.equals(moc.equals("BC2") ? t.dt().kyNhanBc2 : t.dt().kyNhanBc1)) throw ApiException.xungDot("Giáo vụ đã tiếp nhận " + moc + " của nhóm nên không nộp lại được.");
            DotDoAn dot = rules.cohortOf(t.nhom());
            LocalDate han = moc.equals("BC1") ? dot.hanNopBc1 : dot.hanNopBc2;
            // Giáo vụ đã yêu cầu bổ sung thì vẫn nộp lại được sau hạn, nếu không nhóm bị kẹt.
            if (han != null && LocalDate.now().isAfter(han) && yeuCauBoSung(t.dt()) == null) throw ApiException.xungDot("Đã quá hạn nộp " + moc + ".");
        }
        NopSanPhamDot n = new NopSanPhamDot();
        n.maDeTai = id;
        n.mocTienDo = moc;
        n.tuanThu = week;
        n.tepBaoCaoUrl = report;
        n.tepSourceUrl = source.isEmpty() ? null : source;
        submissions.save(n);
        audit.log("NOP_SAN_PHAM_DOT", "nop_san_pham_dot", n.maNop, null, Map.of("ma_de_tai", id, "moc", n.mocTienDo));
        return Res.ok(Map.of("ma_nop", n.maNop), "Đã nộp sản phẩm tiến độ.");
    }

    /**
     * Giảng viên hướng dẫn xác nhận tiến độ hằng tuần, và đồng ý hay không cho nhóm tham gia BC1, BC2.
     * Điểm A11 ghi trên BM-07; điểm A13, A14 do hội đồng chấm.
     */
    public Res review(long id, Body in) {
        me.require("GV");
        String moc = in.strOr("moc", "TUAN_BM04");
        var t = rules.topic(id);
        if (!me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ GVHD mới được xác nhận tiến độ của đề tài.");
        if (!List.of("TUAN_BM04", "BC1", "BC2").contains(moc)) throw ApiException.sai("Mốc đánh giá không hợp lệ.");
        // Đánh giá bài nộp theo ba mức; "Đạt" được tính là đúng tiến độ.
        String grade = moc.equals("TUAN_BM04") ? in.str("danh_gia") : "";
        if (!grade.isEmpty() && !List.of("DAT", "SUA_LAI", "KHONG_DAT").contains(grade)) throw ApiException.sai("Mức đánh giá không hợp lệ.");
        boolean ok = grade.isEmpty() ? in.requireBool("approve", "Vui lòng chọn đồng ý hoặc không đồng ý.") : grade.equals("DAT");
        if (!grade.isEmpty() && !ok && in.str("nhan_xet").isEmpty()) throw ApiException.sai("Vui lòng ghi nhận xét để nhóm biết cần sửa gì.");
        int rank = TopicRules.rank(t.dt());
        if (rank < 2 || rank > (moc.equals("TUAN_BM04") ? 5 : 3) || t.dt().trangThaiDeTai.equals("KHONG_DU_DK")) throw ApiException.xungDot("Đề tài không ở giai đoạn xét tiến độ.");
        if (moc.equals("TUAN_BM04")) {
            // Nhận xét nằm trên bài nộp tuần, nên chưa có bài thì phải báo chứ không bỏ qua.
            long maNop = in.intOr("ma_nop", 0); // có chọn bài thì ghi đúng bài đó, không thì bài tuần mới nhất
            NopSanPhamDot n = (maNop > 0 ? submissions.findById(maNop).filter(x -> x.maDeTai == id && x.mocTienDo.equals("TUAN_BM04"))
                    : submissions.findFirstByMaDeTaiAndMocTienDoOrderByMaNopDesc(id, "TUAN_BM04")).orElseThrow(() -> ApiException.xungDot(
                    "Nhóm chưa nộp bài tiến độ tuần nào nên chưa ghi nhận xét được. Muốn dặn nhóm trước, hãy dùng “Ghi yêu cầu theo mốc”."));
            n.nhanXetGvhd = themNhanXet(n.nhanXetGvhd, in.str("nhan_xet"));
            n.gvhdXacNhanGate = ok;
            if (!grade.isEmpty()) n.danhGia = grade;
            audit.log("XAC_NHAN_TIEN_DO_TUAN", "de_tai", id, null, Map.of("dung_tien_do", ok));
            return Res.ok("Đã ghi sổ tiến độ.");
        }
        String waiting = moc.equals("BC1") ? "DANG_THUC_HIEN" : "DA_CHAM_BC1";
        if (!t.dt().trangThaiDeTai.equals(waiting)) {
            throw ApiException.xungDot(moc.equals("BC1") ? "Đề tài đã được xét điều kiện tham gia BC1." : "Chỉ xét điều kiện tham gia BC2 sau khi đã chấm BC1.");
        }
        // Không cho dự và không cho bổ sung: nhóm không báo cáo trước Hội đồng, điểm mốc đó bằng 0, đề tài đi tiếp.
        boolean refused = !ok && Boolean.TRUE.equals(in.bool("khong_cho_du"));
        if (refused && in.str("nhan_xet").isEmpty()) throw ApiException.sai("Vui lòng ghi lý do không cho nhóm tham gia " + moc + ".");
        if (refused) {
            for (String sv : rules.memberIds(t.dt().maNhom)) {
                DiemHocPhan d = rules.editableScore(id, sv);
                if (moc.equals("BC1")) d.a13_15 = BigDecimal.ZERO;
                else d.a14_15 = BigDecimal.ZERO;
            }
        }
        if (ok) t.dt().trangThaiDeTai = "DU_DK_" + moc;
        else if (refused) t.dt().trangThaiDeTai = "DA_CHAM_" + moc;
        LocalDate han = moc.equals("BC1") ? rules.cohortOf(t.nhom()).hanNopBc1 : rules.cohortOf(t.nhom()).hanNopBc2;
        String quaHan = ok && han != null && LocalDate.now().isAfter(han) ? han.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "";
        audit.log("XET_DIEU_KIEN_" + moc, "de_tai", id, null, Map.of("dong_y", ok, "khong_cho_du", refused, "nhan_xet", in.str("nhan_xet"), "qua_han", quaHan));
        if (refused) return Res.ok("Đã ghi nhận nhóm không được dự " + moc + ": điểm " + moc + " là 0.");
        return Res.ok(ok ? "Đã đồng ý cho nhóm dự " + moc + "." + (quaHan.isEmpty() ? "" : " Hạn nộp " + moc + " đã hết từ " + quaHan + ", nhóm cần Giáo vụ Khoa gia hạn mới nộp được.") : "Đã ghi nhận nhóm chưa đủ điều kiện dự " + moc + ".");
    }

    /** Thêm vào sau nhận xét cũ của cùng bài nộp, không ghi đè. */
    private static String themNhanXet(String cu, String moi) {
        if (moi.isEmpty()) return cu;
        if (cu == null || cu.isBlank()) return moi;
        return cu + "\nNgày " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ": " + moi;
    }

    /** Nội dung Giáo vụ yêu cầu bổ sung cho báo cáo BC1, BC2 đang nộp; null khi không có hoặc nhóm đã nộp bản mới. */
    public String yeuCauBoSung(DeTai dt) {
        if (!dt.trangThaiDeTai.startsWith("DU_DK_BC")) return null;
        String moc = dt.trangThaiDeTai.substring("DU_DK_".length());
        NhatKy n = logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc("YEU_CAU_BO_SUNG_" + moc, String.valueOf(dt.maDeTai)).orElse(null);
        if (n == null) return null;
        long moiNhat = submissions.findFirstByMaDeTaiAndMocTienDoOrderByMaNopDesc(dt.maDeTai, moc).map(x -> x.maNop).orElse(0L);
        return ((Number) n.duLieuMoiJson.get("ma_nop")).longValue() == moiNhat ? String.valueOf(n.duLieuMoiJson.get("ly_do")) : null;
    }

    /** Giáo vụ tiếp nhận báo cáo {bc}, hoặc yêu cầu bổ sung {bc, approve: false, ly_do} (3.8). */
    public Res gvuSignBc(long id, Body in) {
        me.require("GVU");
        int bc = in.intOr("bc", 1);
        if (bc != 1 && bc != 2) throw ApiException.sai("Chỉ ký nhận báo cáo lần 1 hoặc lần 2.");
        var t = rules.topic(id);
        if (!submissions.existsByMaDeTaiAndMocTienDo(id, "BC" + bc)) throw ApiException.xungDot("Nhóm chưa nộp hồ sơ báo cáo này.");
        boolean daNhan = Boolean.TRUE.equals(bc == 2 ? t.dt().kyNhanBc2 : t.dt().kyNhanBc1);
        if (Boolean.FALSE.equals(in.bool("approve"))) {
            if (daNhan || !t.dt().trangThaiDeTai.equals("DU_DK_BC" + bc)) throw ApiException.xungDot("Báo cáo này đã được tiếp nhận hoặc đã chấm, không yêu cầu bổ sung được nữa.");
            String lyDo = in.lyDoTraLai("nhóm biết cần bổ sung gì");
            long maNop = submissions.findFirstByMaDeTaiAndMocTienDoOrderByMaNopDesc(id, "BC" + bc).orElseThrow().maNop;
            audit.log("YEU_CAU_BO_SUNG_BC" + bc, "de_tai", id, null, Map.of("ly_do", lyDo, "ma_nop", maNop));
            return Res.ok("Đã yêu cầu nhóm bổ sung và nộp lại.");
        }
        if (yeuCauBoSung(t.dt()) != null && t.dt().trangThaiDeTai.equals("DU_DK_BC" + bc)) throw ApiException.xungDot("Đang chờ nhóm nộp lại bản bổ sung.");
        if (bc == 2) t.dt().kyNhanBc2 = true;
        else t.dt().kyNhanBc1 = true;
        audit.log("KY_NHAN_DK_BC" + bc, "de_tai", id, null, Map.of("ky_nhan_bc" + bc, true));
        return Res.ok("Giáo vụ đã xác nhận nhận hồ sơ.");
    }

    /** Sổ theo dõi đề tài: cấp sổ BM-04, giấy mời GVHD, tiến độ bổ sung, kết quả bộ môn kiểm tra (FR-04.4). */
    public Res logbook(long id, Body in) {
        me.require("GVU");
        var t = rules.topic(id);
        if (TopicRules.rank(t.dt()) < 2) throw ApiException.xungDot("Chỉ ghi sổ theo dõi sau khi đề tài được phê duyệt.");
        if (!in.str("so_ngay_cap").isEmpty()) t.dt().soNgayCap = ngay(in.str("so_ngay_cap"));
        if (!in.str("giay_moi_ngay").isEmpty()) t.dt().giayMoiNgay = ngay(in.str("giay_moi_ngay"));
        if (!in.str("tien_do_bo_sung").isEmpty()) t.dt().tienDoBoSung = in.str("tien_do_bo_sung");
        if (!in.str("ket_qua_bo_mon").isEmpty()) t.dt().ketQuaBoMon = in.str("ket_qua_bo_mon");
        audit.log("GHI_SO_THEO_DOI", "de_tai", id, null, Map.of("ma_de_tai", id));
        return Res.ok("Đã ghi sổ theo dõi đề tài.");
    }

    private static LocalDate ngay(String s) {
        try { return LocalDate.parse(s); } catch (DateTimeParseException e) { throw ApiException.sai("Ngày không đúng định dạng."); }
    }
}
