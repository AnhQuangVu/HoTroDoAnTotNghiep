package vn.edu.hou.fit.doan.thuchien;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-06, QT-08, QT-09: sổ tiến độ BM-04, điểm báo cáo BC1 và BC2. */
@Service
@Transactional
public class ThucHienService {
    private final NopSanPhamDotRepo submissions;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public ThucHienService(NopSanPhamDotRepo submissions, TopicRules rules, AuditService audit, Me me) {
        this.submissions = submissions;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res submitProgress(long id, Body in) {
        var t = rules.memberTopic(id, 2, 4, "Chỉ nộp tiến độ khi đề cương đã được duyệt và trước khi kết thúc BC2.");
        String moc = in.strOr("moc_tien_do", "TUAN_BM04");
        int week = in.intOr("tuan_thu", 1);
        String report = in.str("tep_bao_cao_url");
        if (report.isEmpty()) throw ApiException.sai("Vui lòng tải lên tệp báo cáo.");
        if (week < 1 || week > 15) throw ApiException.sai("Tuần thực hiện phải từ 1 đến 15.");
        if (moc.equals("BC2") && TopicRules.rank(t.dt()) < 3) throw ApiException.xungDot("Cần hoàn thành báo cáo giữa kỳ (BC1) trước khi nộp BC2.");
        NopSanPhamDot n = new NopSanPhamDot();
        n.maDeTai = id;
        n.mocTienDo = List.of("TUAN_BM04", "BC1", "BC2", "BAO_VE").contains(moc) ? moc : "TUAN_BM04";
        n.tuanThu = week;
        n.tepBaoCaoUrl = report;
        n.tepSourceUrl = in.orNull("tep_source_url");
        submissions.save(n);
        audit.log("NOP_SAN_PHAM_DOT", "nop_san_pham_dot", n.maNop, null, Map.of("ma_de_tai", id, "moc", n.mocTienDo));
        return Res.ok(Map.of("ma_nop", n.maNop), "Đã nộp sản phẩm tiến độ.");
    }

    /**
     * Sổ tiến độ hằng tuần: giảng viên hướng dẫn xác nhận đúng tiến độ hay chưa (kèm điểm A11 nếu có).
     * BC1 và BC2: chỉ chấm điểm thành phần A13, A14, không có kết luận đạt hay không đạt.
     */
    public Res review(long id, Body in) {
        me.require("GV");
        String moc = in.strOr("moc", "TUAN_BM04");
        var t = rules.topic(id);
        if (!me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ GVHD mới được ghi tiến độ và điểm của đề tài.");
        if (!List.of("TUAN_BM04", "BC1", "BC2").contains(moc)) throw ApiException.sai("Mốc đánh giá không hợp lệ.");
        int rank = TopicRules.rank(t.dt());
        if (rank < 2) throw ApiException.xungDot("Đề cương chưa được duyệt nên chưa thể xét tiến độ.");
        if (moc.equals("BC2") && rank < 3) throw ApiException.xungDot("Cần chấm báo cáo giữa kỳ (BC1) trước khi chấm BC2.");
        if (rank >= 5) throw ApiException.xungDot("Đề tài đã qua giai đoạn báo cáo, không thể xét tiến độ nữa.");
        boolean weekly = moc.equals("TUAN_BM04");
        Boolean onTrack = weekly ? in.requireBool("approve", "Vui lòng chọn đúng tiến độ hay chưa đúng tiến độ.") : null;
        Map<String, Object> scores = in.map("scores");
        for (String sv : rules.memberIds(t.dt().maNhom)) {
            if (!Body.isNumber(scores.get(sv))) {
                if (!weekly) throw ApiException.sai("Vui lòng nhập điểm cho tất cả thành viên (thang 0–10).");
                continue;
            }
            DiemHocPhan d = rules.editableScore(id, sv);
            switch (moc) {
                case "BC1" -> d.a13_15 = Body.score(scores.get(sv));
                case "BC2" -> d.a14_15 = Body.score(scores.get(sv));
                default -> d.a11_5 = Body.score(scores.get(sv));
            }
        }
        submissions.findFirstByMaDeTaiOrderByMaNopDesc(id).ifPresent(n -> {
            n.nhanXetGvhd = in.str("nhan_xet");
            if (weekly) n.gvhdXacNhanGate = onTrack;
        });
        if (moc.equals("BC1") && rank < 3) t.dt().trangThaiDeTai = "DA_CHAM_BC1";
        if (moc.equals("BC2") && rank < 4) t.dt().trangThaiDeTai = "DA_CHAM_BC2";
        audit.log(weekly ? "XAC_NHAN_TIEN_DO_TUAN" : "CHAM_DIEM_" + moc, "de_tai", id, null, Map.of("moc", moc));
        return Res.ok(weekly ? "Đã ghi sổ tiến độ." : "Đã ghi điểm " + moc + ".");
    }

    public Res gvuSignBc(long id, Body in) {
        me.require("GVU");
        int bc = in.intOr("bc", 1);
        if (bc != 1 && bc != 2) throw ApiException.sai("Chỉ ký nhận báo cáo lần 1 hoặc lần 2.");
        var t = rules.topic(id);
        if (TopicRules.rank(t.dt()) < (bc == 2 ? 4 : 3)) throw ApiException.xungDot("Đề tài chưa hoàn thành báo cáo này nên chưa thể ký nhận.");
        if (bc == 2) t.dt().kyNhanBc2 = true;
        else t.dt().kyNhanBc1 = true;
        audit.log("KY_NHAN_DK_BC" + bc, "de_tai", id, null, Map.of("ky_nhan_bc" + bc, true));
        return Res.ok("Giáo vụ đã xác nhận danh sách.");
    }
}
