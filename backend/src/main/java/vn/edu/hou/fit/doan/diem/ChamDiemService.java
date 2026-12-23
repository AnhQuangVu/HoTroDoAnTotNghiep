package vn.edu.hou.fit.doan.diem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.hoidong.HoiDongService;

/** Phân hệ 6 Quản lý điểm: 6.1 chấm, 6.2 nhập điểm, 6.3 biên bản, 6.4 ký chốt, 6.5 tính điểm, 6.6 đối chiếu bản cứng. */
@Service
@Transactional
public class ChamDiemService {
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final NguoiDungRepo users;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;
    private final HoiDongService hoiDong;

    public ChamDiemService(ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets, BienBanHoiDongRepo minutes,
                           NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users, TopicRules rules,
                           AuditService audit, Me me, HoiDongService hoiDong) {
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.users = users;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
        this.hoiDong = hoiDong;
    }

    /** Trạng thái đề tài còn được nhập/sửa điểm ở từng loại hội đồng. */
    private static final Map<String, List<String>> CON_CHAM = Map.of(
            "BC1", List.of("DU_DK_BC1", "DA_CHAM_BC1"),
            "BC2", List.of("DU_DK_BC2", "DA_CHAM_BC2"),
            "BAO_VE", List.of("DU_DK_BAO_VE", "CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA", "KHONG_DAT"));

    /** Hội đồng đã công bố, đề tài thuộc hội đồng, đúng giai đoạn và biên bản chưa được Chủ tịch ký chốt. */
    private PhanBoDeTai openSlot(HoiDong h, long maDeTai) {
        if (!List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN").contains(h.trangThai)) {
            throw ApiException.xungDot("Hội đồng chưa công bố lịch hoặc biên bản đã được đối chiếu nên không nhập/sửa điểm được.");
        }
        PhanBoDeTai slot = slots.findByMaHdAndMaDeTai(h.maHd, maDeTai)
                .orElseThrow(() -> ApiException.khongThay("Đề tài này không thuộc hội đồng đang chọn."));
        if (!CON_CHAM.get(h.loaiHd).contains(rules.topic(maDeTai).dt().trangThaiDeTai)) {
            throw ApiException.xungDot("Đề tài không còn ở giai đoạn chấm của hội đồng này.");
        }
        if (h.loaiHd.equals("BAO_VE") && hoiDong.defenses(maDeTai).stream().anyMatch(x -> x.caHop.isAfter(h.caHop))) {
            throw ApiException.xungDot("Đề tài đã được xếp bảo vệ lần 2, không sửa điểm lần 1 được nữa.");
        }
        if (minutes.findByMaHdAndMaDeTai(h.maHd, maDeTai).map(x -> x.kyChuTich).orElse(false)) {
            throw ApiException.xungDot("Chủ tịch đã ký chốt biên bản, không sửa điểm được nữa.");
        }
        return slot;
    }

    private void putSheet(long maHd, String gv, long maDeTai, String sv, BigDecimal score) {
        PhieuChamHoiDong p = sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, gv, maDeTai, sv).orElseGet(PhieuChamHoiDong::new);
        p.maHd = maHd;
        p.maGv = gv;
        p.maDeTai = maDeTai;
        p.maSv = sv;
        p.diemCaNhan = score;
        sheets.save(p);
    }

    /** Sinh viên được chấm ở hội đồng này: lần 2 chỉ gồm người chưa đạt ở lần 1 (hoặc đã có phiếu ở lần 2). */
    private List<String> examinees(HoiDong h, long maDeTai, List<String> team) {
        if (!hoiDong.isRetake(h, maDeTai)) return team;
        List<String> graded = seats.findByMaHd(h.maHd).stream().map(m -> m.maGv).toList();
        return team.stream().filter(sv -> "KHONG_DAT".equals(rules.score(maDeTai, sv).ketQuaBaoVe)
                || graded.stream().anyMatch(gv -> sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(h.maHd, gv, maDeTai, sv).isPresent())).toList();
    }

    /** Chủ tịch, Ủy viên tự ghi điểm của mình: {scores:{ma_sv:điểm}} (chức năng 6.1). */
    public Res myScores(long maHd, long maDeTai, Body in) {
        me.require("GV");
        HoiDong h = hoiDong.council(maHd);
        openSlot(h, maDeTai);
        if (seats.findByMaHd(maHd).stream().noneMatch(m -> m.maGv.equals(me.id()) && !m.vaiTroHd.equals("THU_KY"))) {
            throw ApiException.cam("Chỉ Chủ tịch và Ủy viên của hội đồng này tự ghi phiếu chấm; Thư ký nhập ở mục biên bản.");
        }
        var t = rules.topic(maDeTai);
        if (me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Giảng viên hướng dẫn không chấm sinh viên của mình.");
        Map<String, Object> scores = in.map("scores");
        int saved = 0;
        for (String sv : examinees(h, maDeTai, rules.memberIds(t.dt().maNhom))) {
            if (!Body.isNumber(scores.get(sv))) continue;
            putSheet(maHd, me.id(), maDeTai, sv, Body.score(scores.get(sv)));
            saved++;
        }
        if (saved == 0) throw ApiException.sai("Vui lòng nhập điểm cho ít nhất một sinh viên (thang 0–10).");
        audit.log("GHI_PHIEU_CHAM_CA_NHAN", "phieu_cham_hoi_dong", maHd + "-" + maDeTai, null, Map.of("so_sv", saved));
        return Res.ok("Đã lưu phiếu chấm của bạn.");
    }

    /**
     * Thư ký nhập điểm và lập biên bản: {scores:{ma_sv:{ma_gv:điểm}}, vang_bao_ve:{ma_sv:true},
     * khong_dat:{ma_sv:true}, vang_thanh_vien:[ma_gv]}. Ô để trống thì lấy phiếu thành viên đã tự ghi.
     */
    public Res submitScores(long maHd, long maDeTai, Body in) {
        me.require("GV");
        HoiDong h = hoiDong.council(maHd);
        List<ThanhVienHoiDong> board = seats.findByMaHd(maHd);
        if (board.stream().noneMatch(m -> m.vaiTroHd.equals("THU_KY") && m.maGv.equals(me.id()))) {
            throw ApiException.cam("Chỉ Thư ký hội đồng mới được nhập điểm và lập biên bản.");
        }
        PhanBoDeTai slot = openSlot(h, maDeTai);
        var t = rules.topic(maDeTai);
        boolean retake = hoiDong.isRetake(h, maDeTai);
        List<String> team = examinees(h, maDeTai, rules.memberIds(t.dt().maNhom));

        // Không họp khi vắng từ 1/3 số thành viên, hoặc vắng Chủ tịch hay Thư ký (Phụ lục 20.1, 3a).
        Set<String> away = new HashSet<>(in.list("vang_thanh_vien").stream().map(Body::text).toList());
        long missing = board.stream().filter(m -> away.contains(m.maGv)).count();
        if (missing * 3 >= board.size() || board.stream().anyMatch(m -> away.contains(m.maGv) && !m.vaiTroHd.equals("UY_VIEN"))) {
            throw ApiException.xungDot("Họp không hợp lệ: vắng Chủ tịch, Thư ký hoặc từ 1/3 tổng số thành viên.");
        }
        List<String> scorers = board.stream().map(m -> m.maGv)
                .filter(gv -> !away.contains(gv) && !gv.equals(t.nhom().maGvhd)).toList();
        if (scorers.isEmpty()) throw ApiException.xungDot("Không có thành viên nào được chấm đề tài này.");

        Map<String, Object> scores = in.map("scores");
        Map<String, Object> absent = in.map("vang_bao_ve");
        Map<String, Object> failed = in.map("khong_dat");
        boolean defense = h.loaiHd.equals("BAO_VE");
        int passed = 0;

        for (String sv : team) {
            boolean vang = Boolean.parseBoolean(Body.text(absent.get(sv)));
            boolean ok = !defense || TopicRules.eligible(users.findById(sv).orElseThrow());
            DiemHocPhan d = rules.editableScore(maDeTai, sv);
            BigDecimal avg = BigDecimal.ZERO;
            if (!vang && ok) {
                BigDecimal sum = BigDecimal.ZERO;
                for (String gv : scorers) {
                    Object typed = Body.asMap(scores.get(sv)).get(gv);
                    BigDecimal v = Body.isNumber(typed) ? Body.score(typed)
                            : sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, gv, maDeTai, sv).map(x -> x.diemCaNhan)
                            .orElseThrow(() -> ApiException.sai("Vui lòng nhập đủ điểm của từng thành viên được chấm cho mọi sinh viên có mặt (thang 0–10)."));
                    putSheet(maHd, gv, maDeTai, sv, v);
                    sum = sum.add(v);
                }
                avg = TopicRules.round1(sum.divide(BigDecimal.valueOf(scorers.size()), 4, RoundingMode.HALF_UP));
            }
            if (h.loaiHd.equals("BC1")) { d.a13_15 = avg; continue; }
            if (h.loaiHd.equals("BC2")) { d.a14_15 = avg; continue; }

            BigDecimal pb = reviews.findByMaDeTaiAndLoaiPhieu(maDeTai, "BM08_GVPB")
                    .flatMap(n -> reviewScores.findByMaNxAndMaSv(n.maNx, sv)).map(x -> x.diemPhanBien).orElse(avg);
            // Vắng bảo vệ: A22 và tổng kết bằng 0, không đạt. Không đủ điều kiện bảo vệ (mục 5): điểm 0.
            BigDecimal a22 = vang || !ok ? BigDecimal.ZERO
                    : TopicRules.round1(pb.add(avg).divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP));
            d.diemTbcHd = avg;
            d.a22_55 = a22;
            d.vangBaoVe = vang;
            d.diemTongKet = vang || !ok ? BigDecimal.ZERO : TopicRules.round1(part(d.a11_5, w(), "a11", "0.05")
                    .add(part(d.a12_10, w(), "a12", "0.10")).add(part(d.a13_15, w(), "a13", "0.15"))
                    .add(part(d.a14_15, w(), "a14", "0.15")).add(part(a22, w(), "a22", "0.55")));
            BigDecimal passScore = new BigDecimal(Body.text(w().getOrDefault("pass_score", "4.0")));
            d.ketQuaBaoVe = vang || !ok || Boolean.parseBoolean(Body.text(failed.get(sv))) || d.diemTongKet.compareTo(passScore) < 0 ? "KHONG_DAT" : "DAT";
            if (d.ketQuaBaoVe.equals("DAT")) passed++;
        }

        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai).orElseGet(BienBanHoiDong::new);
        b.maHd = maHd;
        b.maDeTai = maDeTai;
        b.noiDungHoiDap = in.str("noi_dung_hoi_dap");
        b.yeuCauChinhSua = in.str("yeu_cau_chinh_sua");
        if (defense && passed < team.size() && b.noiDungHoiDap.isEmpty()) {
            throw ApiException.sai("Có sinh viên bảo vệ không đạt: vui lòng ghi lý do vào nội dung biên bản.");
        }
        b.kyThuKy = true;
        b.kyChuTich = false;
        minutes.save(b);
        h.trangThai = "DA_NHAP_BIEN_BAN";
        if (defense) {
            slot.ketLuanHd = passed > 0 ? "DAT_CHO_SUA" : "KHONG_DAT";
            // Cả nhóm chưa đạt: lần 1 thì chờ bảo vệ lại, lần 2 thì kết thúc (Phụ lục 20.1, 6d, 6e).
            boolean anyPassed = rules.memberIds(t.dt().maNhom).stream()
                    .anyMatch(sv -> "DAT".equals(rules.score(maDeTai, sv).ketQuaBaoVe));
            t.dt().trangThaiDeTai = anyPassed ? "DA_BAO_VE_CHO_SUA" : retake ? "KHONG_DAT" : "CHO_BAO_VE_LAI";
        } else {
            t.dt().trangThaiDeTai = "DA_CHAM_" + h.loaiHd;
        }
        audit.log("NHAP_DIEM_HOI_DONG", "phieu_cham_hoi_dong", maHd + "-" + maDeTai, null, Map.of("so_sv", team.size(), "loai_hd", h.loaiHd));
        return Res.ok("Đã lưu điểm và biên bản, chờ Chủ tịch ký chốt.");
    }

    private Map<String, Object> w() { return rules.currentCohort().cauHinhTrongSoJson; }

    private static BigDecimal part(BigDecimal score, Map<String, Object> weights, String key, String def) {
        Object w = weights == null ? null : weights.get(key);
        return (score == null ? BigDecimal.ZERO : score).multiply(new BigDecimal(w == null ? def : String.valueOf(w)));
    }

    /** Chủ tịch ký chốt biên bản (chức năng 6.4). Không đồng ý thì không ký, Thư ký sửa lại. */
    public Res chairSign(long maHd, long maDeTai) {
        me.require("GV");
        if (seats.findByMaHd(maHd).stream().noneMatch(m -> m.vaiTroHd.equals("CHU_TICH") && m.maGv.equals(me.id()))) {
            throw ApiException.cam("Chỉ Chủ tịch hội đồng mới được ký chốt biên bản.");
        }
        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.xungDot("Thư ký hội đồng chưa lập biên bản cho đề tài này."));
        if (b.kyChuTich) throw ApiException.xungDot("Biên bản này đã được ký chốt.");
        b.kyChuTich = true;
        audit.log("CHU_TICH_KY_BIEN_BAN", "bien_ban_hoi_dong", maHd + "-" + maDeTai, null, Map.of("ky_chu_tich", true));
        return Res.ok("Đã ký chốt biên bản.");
    }

    public Res verifyMinutes(long maHd, long maDeTai) {
        me.require("GVU");
        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.xungDot("Thư ký hội đồng chưa lập biên bản cho đề tài này."));
        HoiDong h = hoiDong.council(maHd);
        if (!b.kyChuTich) throw ApiException.xungDot("Chủ tịch hội đồng chưa ký chốt biên bản này.");
        b.giaoVuDoiChieuBanCung = true;
        // Hội đồng chỉ khóa nhập điểm khi mọi đề tài đã có biên bản và đã đối chiếu.
        boolean all = slots.findByMaHd(maHd).stream()
                .allMatch(p -> minutes.findByMaHdAndMaDeTai(maHd, p.maDeTai).map(x -> x.giaoVuDoiChieuBanCung).orElse(false));
        if (all) h.trangThai = "DA_DOI_CHIEU_BAN_CUNG";
        audit.log("DOI_CHIEU_BAN_CUNG_UC16", "bien_ban_hoi_dong", maHd + "-" + maDeTai, null, Map.of("giao_vu_doi_chieu_ban_cung", true));
        return Res.ok("Đã đối chiếu biên bản bản cứng.");
    }
}
