package vn.edu.hou.fit.doan.diem;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.hoidong.HoiDongService;

/** Phân hệ 6 Quản lý điểm, chức năng 6.7–6.11: xác nhận chỉnh sửa BM-11, lưu chiểu, ký bảng điểm và khóa sổ điểm. */
@Service
@Transactional
public class DiemService {
    private final XacNhanChinhSuaRepo corrections;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final ThanhVienHoiDongRepo seats;
    private final TopicRules rules;
    private final DeTaiRepo topics;
    private final NhomSvRepo groups;
    private final AuditService audit;
    private final Me me;
    private final HoiDongService defense;
    private final NhatKyRepo logs;

    public DiemService(XacNhanChinhSuaRepo corrections, LichSuTaiLieuRepo history, DiemHocPhanRepo scores,
                       ThanhVienHoiDongRepo seats, TopicRules rules, AuditService audit, Me me,
                       DeTaiRepo topics, NhomSvRepo groups, HoiDongService defense, NhatKyRepo logs) {
        this.logs = logs;
        this.defense = defense;
        this.topics = topics;
        this.groups = groups;
        this.corrections = corrections;
        this.history = history;
        this.scores = scores;
        this.seats = seats;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res submitBm11(long id, Body in) {
        var t = rules.memberTopic(id, 6, 6, "Chỉ nộp bản chỉnh sửa sau khi đã bảo vệ trước hội đồng.");
        if (t.dt().trangThaiDeTai.equals("CHO_BAO_VE_LAI")) throw ApiException.xungDot("Đề tài chưa bảo vệ đạt, đang chờ bảo vệ lần 2.");
        if (defense.chuaKyChot(id, me.id())) throw ApiException.xungDot("Chủ tịch hội đồng chưa ký biên bản bảo vệ. Ký xong mới có yêu cầu chỉnh sửa chính thức.");
        // Bản này gồm mọi bạn đã đạt mà chưa được xác nhận xong; bạn đã xong thì giữ nguyên.
        var gom = scores.findByMaDeTai(id).stream().filter(d -> "DAT".equals(d.ketQuaBaoVe) && !XONG.equals(d.xacNhanChinhSua) && !defense.chuaKyChot(id, d.maSv)).toList();
        XacNhanChinhSua x = corrections.findByMaDeTai(id).orElseGet(XacNhanChinhSua::new);
        var deadline = rules.cohortOf(t.nhom()).hanChinhSuaBm11;
        // bị yêu cầu sửa tiếp thì vẫn được nộp lại sau hạn, nếu không cả hai bên cùng bị chặn
        // hạn của đợt tính cho lần 1, nên nhóm bảo vệ lần 2 hoặc được hoãn sang buổi khác không bị khóa theo hạn này
        if (x.yeuCauSuaTiep == null && defense.defenses(id).size() < 2 && !logs.existsByHanhDongAndMaBanGhiEndingWith("HOAN_BAO_VE", ":" + id) && deadline != null && java.time.LocalDate.now().isAfter(deadline)) throw ApiException.xungDot("Đã quá hạn nộp bản chỉnh sửa.");
        String content = in.str("noi_dung_da_sua"), url = in.tep("tep_bao_cao_luu_chieu_url", "pdf");
        if (content.isEmpty() || url.isEmpty()) throw ApiException.sai("Vui lòng nhập giải trình chỉnh sửa và tải tệp lưu chiểu.");
        if (gom.isEmpty()) throw ApiException.xungDot("Bản chỉnh sửa đã được xác nhận xong, không cần nộp lại.");
        x.maDeTai = id;
        x.noiDungDaSua = content;
        x.tepBaoCaoLuuChieuUrl = url;
        clearSignatures(x); // bản mới thì phải xác nhận lại từ đầu
        x.yeuCauSuaTiep = null;
        gom.forEach(d -> d.xacNhanChinhSua = "DANG_XET");
        corrections.save(x);
        LichSuTaiLieu h = new LichSuTaiLieu();
        h.maDeTai = id;
        h.loaiTaiLieu = "BAO_CAO_BM11";
        h.tepUrl = url;
        h.phienBan = history.findByMaDeTaiAndLoaiTaiLieu(id, "BAO_CAO_BM11").stream().mapToInt(v -> v.phienBan).max().orElse(0) + 1;
        history.save(h);
        audit.log("NOP_BM11_QT15", "xac_nhan_chinh_sua_bm11", id, null, Map.of("url", url));
        return Res.ok("Đã nộp bản chỉnh sửa sau bảo vệ.");
    }

    private static final String XONG = "XONG";

    private static void clearSignatures(XacNhanChinhSua x) {
        x.xacNhanGvhd = false;
        x.xacNhanThuKyHd = false;
        x.giaoVuNhanLuuChieu = false;
    }

    /**
     * {who: gvhd|tk, approve, ly_do}: ký xác nhận, hoặc approve = false để trả sinh viên sửa tiếp (6.8).
     * {who: gvu}: Giáo vụ nhận quyển lưu chiểu khi đã đủ hai chữ ký (6.10).
     */
    public Res sign(long id, Body in) {
        me.require("GV", "GVU");
        XacNhanChinhSua x = corrections.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy bản chỉnh sửa."));
        var t = rules.topic(x.maDeTai);
        String who = in.str("who");
        boolean advisor = who.equals("gvhd") && me.is("GV"), secretary = who.equals("tk") && me.is("GV");
        if (advisor && !me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ giảng viên hướng dẫn của đề tài mới được ký xác nhận này.");
        if (secretary && defense.defenses(x.maDeTai).stream().noneMatch(h -> seats.findByMaHd(h.maHd).stream()
                .anyMatch(m -> m.vaiTroHd.equals("THU_KY") && m.maGv.equals(me.id())))) {
            throw ApiException.cam("Chỉ Thư ký của hội đồng bảo vệ đề tài này mới được ký xác nhận.");
        }
        if (!advisor && !secretary && !(who.equals("gvu") && me.is("GVU"))) throw ApiException.cam("Không đúng vai trò xác nhận.");
        if (!t.dt().trangThaiDeTai.equals("DA_BAO_VE_CHO_SUA")) throw ApiException.xungDot("Đề tài không còn ở bước chỉnh sửa sau bảo vệ.");
        if (x.yeuCauSuaTiep != null) throw ApiException.xungDot("Bản chỉnh sửa đang được yêu cầu sửa tiếp, chờ sinh viên nộp lại.");
        if (!in.str("tep").isEmpty() && !in.str("tep").equals(x.tepBaoCaoLuuChieuUrl)) {
            throw ApiException.xungDot("Sinh viên vừa nộp bản mới. Hãy tải lại trang và xem bản mới trước khi ký.");
        }

        if (who.equals("gvu")) {
            if (!x.xacNhanGvhd || !x.xacNhanThuKyHd) {
                throw ApiException.xungDot("Chưa nhận được lưu chiểu: giấy xác nhận chỉnh sửa cần đủ chữ ký của giảng viên hướng dẫn và Thư ký hội đồng.");
            }
            x.giaoVuNhanLuuChieu = true;
            var gom = scores.findByMaDeTai(x.maDeTai).stream().filter(d -> "DANG_XET".equals(d.xacNhanChinhSua)).toList();
            gom.forEach(d -> d.xacNhanChinhSua = XONG);
            audit.log("NHAN_LUU_CHIEU", "xac_nhan_chinh_sua_bm11", id, null, Map.of("sinh_vien", gom.stream().map(d -> d.maSv).toList()));
            return Res.ok("Đã ghi nhận quyển lưu chiểu.");
        }
        if (Boolean.FALSE.equals(in.bool("approve"))) {
            if (x.giaoVuNhanLuuChieu) throw ApiException.xungDot("Giáo vụ đã nhận quyển lưu chiểu, không yêu cầu sửa tiếp được nữa.");
            String reason = in.str("ly_do");
            if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi nội dung cần sửa tiếp.");
            clearSignatures(x);
            x.yeuCauSuaTiep = reason;
            audit.log("YEU_CAU_SUA_TIEP_BM11", "xac_nhan_chinh_sua_bm11", x.maDeTai, null, Map.of("ly_do", reason));
            return Res.ok("Đã yêu cầu sinh viên sửa tiếp và nộp lại.");
        }
        if (advisor) x.xacNhanGvhd = true;
        else x.xacNhanThuKyHd = true;
        audit.log(advisor ? "KY_BM11_GVHD" : "KY_BM11_TK", "xac_nhan_chinh_sua_bm11", id, null, null);
        return Res.ok("Đã ghi nhận xác nhận chỉnh sửa.");
    }

    /** Đề tài đã có kết quả cuối: bảo vệ xong, bảo vệ không đạt, hoặc không được bảo vệ. */
    private static final List<String> CO_KET_QUA = List.of("DA_BAO_VE_CHO_SUA", "CHO_BAO_VE_LAI", "KHONG_DAT", "KHONG_DU_DK");

    /** Ban Chủ nhiệm Khoa ký duyệt bảng điểm tổng hợp của đợt hiện tại và đề tài đợt trước chưa xong (chức năng 6.9). */
    public Res signGradeTable() {
        me.require("BCN");
        String maDot = rules.currentCohort().maDot;
        Set<Long> groupIds = new HashSet<>();
        groups.findByMaDotOrderByMaNhomDesc(maDot).forEach(g -> groupIds.add(g.maNhom));
        rules.carriedOver().forEach(t -> groupIds.add(t.maNhom));
        int count = 0;
        for (DeTai dt : topics.findAll()) {
            if (!groupIds.contains(dt.maNhom) || !CO_KET_QUA.contains(dt.trangThaiDeTai)) continue;
            var list = scores.findByMaDeTai(dt.maDeTai);
            // Xét theo từng người: bạn được hoãn, chờ bảo vệ lần 2 hoặc còn biên bản chưa ký, chưa đối chiếu không làm các bạn khác phải chờ.
            Set<String> cho = chuaKyDuoc(dt.maDeTai);
            list = list.stream().filter(d -> !cho.contains(d.maSv)).toList();
            // Không đủ điều kiện bảo vệ theo kết luận của Giáo vụ thì không có điểm tổng kết, vẫn ký để khóa sổ được.
            if (!dt.trangThaiDeTai.equals("KHONG_DU_DK") && list.stream().anyMatch(DiemService::thieuDiem)) continue;
            for (var d : list) {
                if (d.bcnKyDuyet || d.daKhoaSoHocPhan) continue;
                d.bcnKyDuyet = true;
                count++;
            }
        }
        if (count == 0) throw ApiException.xungDot("Không có điểm nào chờ ký duyệt. Biên bản phải được Chủ tịch hội đồng ký chốt và Giáo vụ Khoa đối chiếu với bản giấy trước.");
        audit.log("BCN_KY_BANG_DIEM", "diem_hoc_phan_sv", maDot, null, Map.of("so_sv", count));
        return Res.ok("Đã ký duyệt bảng điểm của " + count + " sinh viên.");
    }

    /** Sinh viên chưa ký điểm được: chưa có kết quả cuối, hoặc biên bản buổi mình dự chưa được Chủ tịch ký, chưa được Giáo vụ đối chiếu với bản giấy. */
    public Set<String> chuaKyDuoc(long id) {
        Set<String> out = defense.chuaCoKetQuaCuoi(id);
        scores.findByMaDeTai(id).stream().filter(d -> defense.chuaKyChot(id, d.maSv) || defense.chuaDoiChieu(id, d.maSv)).forEach(d -> out.add(d.maSv));
        return out;
    }

    /** Vì sao chưa khóa sổ được cho sinh viên này; null khi khóa được. */
    private String vuongKhoaSo(DeTai dt, DiemHocPhan d) {
        if (defense.chuaKyChot(dt.maDeTai, d.maSv)) return "Chủ tịch hội đồng chưa ký chốt biên bản bảo vệ.";
        if (defense.chuaDoiChieu(dt.maDeTai, d.maSv)) return "còn biên bản hội đồng chưa đối chiếu với bản giấy. Khóa rồi thì không sửa điểm được nữa.";
        if (dt.trangThaiDeTai.equals("DA_BAO_VE_CHO_SUA")) {
            if ("DAT".equals(d.ketQuaBaoVe) && !XONG.equals(d.xacNhanChinhSua))
                return "cần đủ 3 xác nhận — giảng viên hướng dẫn, Thư ký hội đồng và Giáo vụ đã nhận 2 quyển lưu chiểu.";
            if (thieuDiem(d)) return "còn sinh viên thiếu điểm thành phần (A11, A12, A13, A14 hoặc A22).";
        }
        return d.bcnKyDuyet ? null : "Ban Chủ nhiệm Khoa chưa ký duyệt bảng điểm.";
    }

    /** Sinh viên Giáo vụ khóa sổ được ngay; các bạn còn lại khóa sau. */
    public List<String> khoaDuoc(DeTai dt) {
        if (!CO_KET_QUA.contains(dt.trangThaiDeTai)) return List.of();
        Set<String> cho = defense.chuaCoKetQuaCuoi(dt.maDeTai);
        return scores.findByMaDeTai(dt.maDeTai).stream().filter(d -> !d.daKhoaSoHocPhan && !cho.contains(d.maSv) && vuongKhoaSo(dt, d) == null).map(d -> d.maSv).toList();
    }

    public Res lock(long id) {
        me.require("GVU");
        DeTai dt = rules.topic(id).dt();
        if (!CO_KET_QUA.contains(dt.trangThaiDeTai)) throw ApiException.xungDot("Đề tài chưa có kết quả cuối để khóa sổ.");
        // Chỉ khóa điểm của người đã xong; còn người được hoãn, chờ lần 2 hoặc chưa đủ xác nhận thì đề tài vẫn mở.
        var all = scores.findByMaDeTai(id);
        if (all.stream().allMatch(d -> d.daKhoaSoHocPhan)) throw ApiException.xungDot("Đề tài đã được khóa sổ.");
        Set<String> cho = defense.chuaCoKetQuaCuoi(id);
        var xet = all.stream().filter(d -> !d.daKhoaSoHocPhan && !cho.contains(d.maSv)).toList();
        if (xet.isEmpty()) {
            throw ApiException.xungDot("Chưa thể khóa sổ: các sinh viên còn lại đang chờ bảo vệ (lần 2 trong 45 ngày kể từ lần 1, hoặc buổi sau khi được hoãn).");
        }
        // Quá 45 ngày mà không bảo vệ lại: không đạt, đơn vị đào tạo giao đề tài khác (Phụ lục 20.1, 6e).
        if (cho.isEmpty() && dt.trangThaiDeTai.equals("CHO_BAO_VE_LAI")) dt.trangThaiDeTai = "KHONG_DAT";
        var list = xet.stream().filter(d -> vuongKhoaSo(dt, d) == null).toList();
        if (list.isEmpty()) throw ApiException.xungDot("Chưa thể khóa sổ: " + vuongKhoaSo(dt, xet.get(0)));
        list.forEach(d -> d.daKhoaSoHocPhan = true);
        boolean open = all.stream().anyMatch(d -> !d.daKhoaSoHocPhan), passed = dt.trangThaiDeTai.equals("DA_BAO_VE_CHO_SUA");
        if (passed && !open) dt.trangThaiDeTai = "HOAN_THANH_LUU_CHIEU";
        audit.log("KHOA_SO_HOC_PHAN_UC19", "diem_hoc_phan_sv", id, Map.of("da_khoa_so_hoc_phan", false), Map.of("da_khoa_so_hoc_phan", true));
        return Res.ok(open ? "Đã khóa sổ cho " + list.size() + " sinh viên. Đề tài còn sinh viên " + (cho.isEmpty() ? "chưa xong." : "chờ bảo vệ.") : passed ? "Đã khóa sổ học phần và lưu chiểu đề tài." : "Đã khóa sổ học phần.");
    }

    /** Chưa có tổng kết, hoặc tổng kết được tính khi còn thiếu điểm thành phần; người bị 0 điểm thì không cần đủ thành phần. */
    private static boolean thieuDiem(DiemHocPhan d) {
        return d.diemTongKet == null || (d.diemTongKet.signum() > 0
                && (d.a11_5 == null || d.a12_10 == null || d.a13_15 == null || d.a14_15 == null || d.a22_55 == null));
    }
}
