package vn.edu.hou.fit.doan.thuchien;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.tracuu.SimilarityService;

/** Phân hệ 3, chức năng 3.3–3.5: đổi tên đề tài (QT-05). GVHD cho ý kiến rồi Khoa xác nhận, theo mẫu đơn. */
@Service
@Transactional
public class DoiTenDeTaiService {
    private final YeuCauDoiDeTaiRepo renames;
    private final TopicRules rules;
    private final SimilarityService similarity;
    private final AuditService audit;
    private final Me me;

    public DoiTenDeTaiService(YeuCauDoiDeTaiRepo renames, TopicRules rules, SimilarityService similarity, AuditService audit, Me me) {
        this.similarity = similarity;
        this.renames = renames;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res requestRename(long id, Body in) {
        var t = rules.memberTopic(id, 2, 3, "Chỉ được xin đổi tên khi đề cương đã được duyệt và trước báo cáo chuyên môn (BC2).");
        String title = in.str("ten_moi"), reason = in.str("ly_do");
        if (title.isEmpty() || reason.isEmpty()) throw ApiException.sai("Vui lòng nhập tên mới và lý do.");
        var han = rules.cohortOf(t.nhom()).hanDoiDeTai;
        if (han != null && java.time.LocalDate.now().isAfter(han)) throw ApiException.xungDot("Đã quá hạn xin đổi tên đề tài.");
        if (renames.existsByMaDeTaiAndTrangThaiIn(id, List.of("CHO_GVHD", "CHO_KHOA"))) {
            throw ApiException.xungDot("Đã có một yêu cầu đổi tên đang chờ duyệt.");
        }
        if (TopicRules.cungTen(title, t.dt().tenDeTai)) throw ApiException.sai("Tên mới giống hệt tên hiện tại.");
        String trung = rules.nhomTrungTen(id, title);
        YeuCauDoiDeTai y = new YeuCauDoiDeTai();
        y.maDeTai = id;
        y.tenCu = t.dt().tenDeTai;
        y.tenMoi = title;
        y.lyDo = reason;
        renames.save(y);
        audit.log("XIN_DOI_TEN_DE_TAI", "yeu_cau_doi_de_tai", y.maYc, Map.of("ten_cu", y.tenCu), Map.of("ten_moi", title));
        return Res.ok(Map.of("ma_yc", y.maYc), "Đã gửi yêu cầu đổi tên đề tài (chờ GVHD)." + (trung == null ? "" : " Lưu ý: tên này trùng với đề tài của " + trung + "."));
    }

    public Res decideRename(long id, Body in) {
        me.require("GV", "BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc từ chối.");
        YeuCauDoiDeTai y = renames.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy yêu cầu đổi tên."));
        var t = rules.topic(y.maDeTai);
        String old = y.trangThai, lyDo = ok ? "" : in.str("ly_do");
        if (me.is("GV")) {
            if (!me.id().equals(t.nhom().maGvhd) || !old.equals("CHO_GVHD")) throw ApiException.cam("Yêu cầu này không chờ ý kiến của bạn.");
            checkDecision(ok, in, t.dt());
            y.duyetGvhd = ok;
            y.trangThai = ok ? "CHO_KHOA" : "TU_CHOI";
            audit.log("GVHD_DUYET_DOI_TEN", "yeu_cau_doi_de_tai", id, Map.of("trang_thai", old), Map.of("trang_thai", y.trangThai, "ly_do", lyDo));
            return Res.ok(ok ? "Đã chuyển yêu cầu lên Khoa." : "Đã từ chối yêu cầu đổi tên.");
        }
        if (!old.equals("CHO_KHOA")) throw ApiException.xungDot("Yêu cầu này chưa đến bước Khoa duyệt hoặc đã được xử lý.");
        checkDecision(ok, in, t.dt());
        y.duyetKhoa = ok;
        y.trangThai = ok ? "DA_DUYET" : "TU_CHOI";
        if (ok) {
            t.dt().tenDeTai = y.tenMoi;
            t.dt().tyLeTrungAi = BigDecimal.valueOf(similarity.titleOverlap(y.tenMoi, t.dt().mucTieu, y.maDeTai));
        }
        audit.log(ok ? "KHOA_DUYET_DOI_TEN" : "KHOA_KHONG_DUYET_DOI_TEN", "yeu_cau_doi_de_tai", id, Map.of("ten_cu", y.tenCu), Map.of("ten_moi", y.tenMoi, "trang_thai", y.trangThai, "ly_do", lyDo));
        return Res.ok(ok ? "Đã duyệt đổi tên đề tài chính thức." : "Đã từ chối yêu cầu đổi tên.");
    }

    private static void checkDecision(boolean ok, Body in, DeTai dt) {
        if (!ok) in.lyDoTraLai("sinh viên biết vì sao không được đổi tên");
        else if (TopicRules.rank(dt) > 3) throw ApiException.xungDot("Đề tài đã qua báo cáo chuyên môn (BC2) nên không đổi tên được nữa. Hãy từ chối yêu cầu này.");
    }
}
