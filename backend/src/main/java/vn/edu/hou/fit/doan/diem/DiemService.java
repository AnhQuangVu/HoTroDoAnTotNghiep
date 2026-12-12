package vn.edu.hou.fit.doan.diem;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-15 và QT-16: xác nhận chỉnh sửa BM-11, lưu chiểu và khóa sổ điểm. */
@Service
@Transactional
public class DiemService {
    private final XacNhanChinhSuaRepo corrections;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public DiemService(XacNhanChinhSuaRepo corrections, LichSuTaiLieuRepo history, DiemHocPhanRepo scores, PhanBoDeTaiRepo slots,
                       ThanhVienHoiDongRepo seats, TopicRules rules, AuditService audit, Me me) {
        this.corrections = corrections;
        this.history = history;
        this.scores = scores;
        this.slots = slots;
        this.seats = seats;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res submitBm11(long id, Body in) {
        rules.memberTopic(id, 6, 6, "Chỉ nộp bản chỉnh sửa sau khi đã bảo vệ trước hội đồng.");
        String content = in.str("noi_dung_da_sua"), url = in.str("tep_bao_cao_luu_chieu_url");
        if (content.isEmpty() || url.isEmpty()) throw ApiException.sai("Vui lòng nhập giải trình chỉnh sửa và tải tệp lưu chiểu.");
        XacNhanChinhSua x = corrections.findByMaDeTai(id).orElseGet(XacNhanChinhSua::new);
        x.maDeTai = id;
        x.noiDungDaSua = content;
        x.tepBaoCaoLuuChieuUrl = url;
        corrections.save(x);
        LichSuTaiLieu h = new LichSuTaiLieu();
        h.maDeTai = id;
        h.loaiTaiLieu = "BAO_CAO_BM11";
        h.tepUrl = url;
        h.phienBan = history.findByMaDeTaiAndLoaiTaiLieu(id, "BAO_CAO_BM11").stream().mapToInt(v -> v.phienBan).max().orElse(0) + 1;
        history.save(h);
        audit.log("NOP_BM11_QT15", "xac_nhan_chinh_sua_bm11", id, null, Map.of("url", url));
        return Res.ok("Đã nộp bản chỉnh sửa sau bảo vệ BM-11.");
    }

    public Res sign(long id, Body in) {
        me.require("GV", "GVU");
        XacNhanChinhSua x = corrections.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy hồ sơ BM-11."));
        var t = rules.topic(x.maDeTai);
        String who = in.str("who");
        if (who.equals("gvhd") && me.is("GV")) {
            if (!me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ giảng viên hướng dẫn của đề tài mới được ký xác nhận này.");
            x.xacNhanGvhd = true;
            audit.log("KY_BM11_GVHD", "xac_nhan_chinh_sua_bm11", id, null, null);
        } else if (who.equals("tk") && me.is("GV")) {
            boolean secretary = slots.findByMaDeTai(x.maDeTai).stream().anyMatch(p -> seats.findByMaHd(p.maHd).stream()
                    .anyMatch(m -> m.vaiTroHd.equals("THU_KY") && m.maGv.equals(me.id())));
            if (!secretary) throw ApiException.cam("Chỉ Thư ký của hội đồng chấm đề tài này mới được ký xác nhận.");
            x.xacNhanThuKyHd = true;
            audit.log("KY_BM11_TK", "xac_nhan_chinh_sua_bm11", id, null, null);
        } else if (who.equals("gvu") && me.is("GVU")) {
            x.giaoVuNhanLuuChieu = true;
            audit.log("NHAN_LUU_CHIEU", "xac_nhan_chinh_sua_bm11", id, null, null);
        } else {
            throw ApiException.cam("Không đúng vai trò xác nhận.");
        }
        return Res.ok("Đã ghi nhận xác nhận BM-11.");
    }

    public Res lock(long id) {
        me.require("GVU");
        XacNhanChinhSua x = corrections.findByMaDeTai(id).orElse(null);
        if (x == null || !x.xacNhanGvhd || !x.xacNhanThuKyHd || !x.giaoVuNhanLuuChieu) {
            throw ApiException.xungDot("Chưa thể khóa sổ: cần đủ 3 xác nhận — giảng viên hướng dẫn, Thư ký hội đồng và Giáo vụ đã nhận 2 quyển lưu chiểu.");
        }
        DeTai dt = rules.topic(id).dt();
        if (!dt.trangThaiDeTai.equals("DA_BAO_VE_CHO_SUA")) throw ApiException.xungDot("Đề tài chưa ở trạng thái chờ khóa sổ hoặc đã được khóa sổ.");
        var list = scores.findByMaDeTai(id);
        if (list.stream().anyMatch(d -> d.a11_5 == null || d.a12_10 == null || d.a13_15 == null || d.a14_15 == null || d.a22_55 == null)) {
            throw ApiException.xungDot("Chưa thể khóa sổ: còn sinh viên thiếu điểm thành phần (A11, A12, A13, A14 hoặc A22).");
        }
        list.forEach(d -> d.daKhoaSoHocPhan = true);
        dt.trangThaiDeTai = "HOAN_THANH_LUU_CHIEU";
        audit.log("KHOA_SO_HOC_PHAN_UC19", "diem_hoc_phan_sv", id, Map.of("da_khoa_so_hoc_phan", false), Map.of("da_khoa_so_hoc_phan", true));
        return Res.ok("Đã khóa sổ học phần và lưu chiểu đề tài.");
    }
}
