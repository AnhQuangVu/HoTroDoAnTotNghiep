package vn.edu.hou.fit.doan.diem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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
    private final DonHoanBaoVeRepo hoan;
    private final KetQuaBuoiRepo sessions;
    private final XacNhanChinhSuaRepo corrections;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final NguoiDungRepo users;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;
    private final HoiDongService hoiDong;

    public ChamDiemService(ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets, BienBanHoiDongRepo minutes, DonHoanBaoVeRepo hoan,
                           KetQuaBuoiRepo sessions, XacNhanChinhSuaRepo corrections,
                           NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users, TopicRules rules,
                           AuditService audit, Me me, HoiDongService hoiDong) {
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.hoan = hoan;
        this.sessions = sessions;
        this.corrections = corrections;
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
        if (h.caHop.toLocalDate().isAfter(LocalDate.now())) throw ApiException.xungDot("Chưa đến ngày họp của hội đồng nên chưa nhập điểm được.");
        DeTai dt = rules.topic(maDeTai).dt();
        // Biên bản BC1, BC2 bị trả lại để sửa thì vẫn sửa được khi đề tài đã sang bước sau, miễn là chưa bảo vệ.
        boolean suaLai = !h.loaiHd.equals("BAO_VE") && TopicRules.rank(dt) < 6
                && minutes.findByMaHdAndMaDeTai(h.maHd, maDeTai).map(x -> !x.kyChuTich).orElse(false);
        if (!suaLai && !CON_CHAM.get(h.loaiHd).contains(dt.trangThaiDeTai)) {
            throw ApiException.xungDot("Đề tài không còn ở giai đoạn chấm của hội đồng này.");
        }
        if (h.loaiHd.equals("BAO_VE") && hoiDong.defenses(maDeTai).stream().anyMatch(x -> x.caHop.isAfter(h.caHop))) {
            throw ApiException.xungDot("Đề tài đã được xếp bảo vệ lần 2, không sửa điểm lần 1 được nữa.");
        }
        // Biên bản BC1, BC2 lệch bản giấy phải sửa trước, vì bảo vệ xong thì điểm đó không sửa được nữa.
        if (h.loaiHd.equals("BAO_VE")) slots.findByMaDeTai(maDeTai).stream().filter(p -> saiLech(p.maHd, maDeTai) != null)
                .map(p -> hoiDong.council(p.maHd)).filter(x -> !x.loaiHd.equals("BAO_VE")).findFirst().ifPresent(x -> {
            throw ApiException.xungDot("Biên bản của " + x.tenHd + " đang lệch với bản giấy. Thư ký hội đồng đó phải sửa trước khi nhập điểm bảo vệ.");
        });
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

    /** Khoa chưa trả lời đơn xin hoãn thì chưa biết sinh viên bị điểm 0 hay được hoãn (Phụ lục 20.1, 6c). */
    private void chanKhiChoDuyetHoan(long maHd, long maDeTai) {
        hoan.findByMaHdAndMaDeTai(maHd, maDeTai).stream().filter(x -> x.trangThai.equals("CHO_DUYET")).findFirst().ifPresent(x -> {
            throw ApiException.xungDot("Đơn xin hoãn bảo vệ của " + users.findById(x.maSv).orElseThrow().hoTen + " đang chờ Ban Chủ nhiệm Khoa duyệt.");
        });
    }

    /** Thiếu điểm thành phần thì tổng kết sai, mà bảo vệ xong lại không bổ sung được nữa. */
    private void chanThieuDiem(long maDeTai, List<String> team) {
        List<String> thieu = new ArrayList<>();
        boolean cuaHuongDan = false;
        for (String sv : team) {
            DiemHocPhan d = rules.editableScore(maDeTai, sv);
            List<String> cot = new ArrayList<>();
            if (d.a11_5 == null) cot.add("A11");
            if (d.a12_10 == null) cot.add("A12");
            cuaHuongDan |= !cot.isEmpty();
            if (d.a13_15 == null) cot.add("A13");
            if (d.a14_15 == null) cot.add("A14");
            if (!cot.isEmpty()) thieu.add(users.findById(sv).orElseThrow().hoTen + " (" + String.join(", ", cot) + ")");
        }
        if (!thieu.isEmpty()) throw ApiException.xungDot("Chưa lập được biên bản bảo vệ vì còn thiếu điểm thành phần: " + String.join("; ", thieu) + "."
                + (cuaHuongDan ? " Giảng viên hướng dẫn nhập A11, A12 trên phiếu nhận xét." : ""));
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
        // Biên bản và bảng điểm đã tính theo phiếu; sửa riêng phiếu thì hai nơi lệch nhau.
        if (minutes.findByMaHdAndMaDeTai(maHd, maDeTai).isPresent()) {
            throw ApiException.xungDot("Thư ký đã lập biên bản. Cần sửa điểm thì báo Thư ký sửa trước khi Chủ tịch ký chốt.");
        }
        chanKhiChoDuyetHoan(maHd, maDeTai);
        Map<String, Object> scores = in.map("scores");
        int saved = 0;
        for (String sv : hoiDong.examinees(h, maDeTai)) {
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
        chanKhiChoDuyetHoan(maHd, maDeTai);
        List<String> team = hoiDong.examinees(h, maDeTai);
        if (team.isEmpty()) throw ApiException.xungDot("Không có sinh viên nào phải chấm ở hội đồng này.");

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
        // người vắng hoặc không đủ điều kiện chắc chắn 0 điểm, không cần đủ điểm thành phần
        if (defense) chanThieuDiem(maDeTai, team.stream().filter(sv -> !Boolean.parseBoolean(Body.text(absent.get(sv))) && TopicRules.eligible(users.findById(sv).orElseThrow())).toList());
        Map<String, Object> w = rules.cohortOf(t.nhom()).cauHinhTrongSoJson; // trọng số của đợt mà đề tài thuộc về
        int passed = 0;
        List<String> truot = new ArrayList<>();
        boolean lapLan2 = minutes.findByMaHdAndMaDeTai(maHd, maDeTai).isPresent(); // sửa biên bản đã lập thì nhật ký ghi cả điểm cũ
        Map<String, Object> diemCu = new LinkedHashMap<>(), diemMoi = new LinkedHashMap<>();

        for (String sv : team) {
            boolean vang = Boolean.parseBoolean(Body.text(absent.get(sv)));
            boolean ok = !defense || TopicRules.eligible(users.findById(sv).orElseThrow());
            DiemHocPhan d = rules.editableScore(maDeTai, sv);
            BigDecimal avg = BigDecimal.ZERO;
            diemCu.put(sv, tomTat(h.loaiHd, d));
            // Người vắng (sinh viên hoặc thành viên) và người không đủ điều kiện không có phiếu chấm: bỏ phiếu đã ghi trước đó.
            for (var m : board) {
                if (vang || !ok || !scorers.contains(m.maGv)) sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, m.maGv, maDeTai, sv).ifPresent(sheets::delete);
            }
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
            if (h.loaiHd.equals("BC1")) { d.a13_15 = avg; diemMoi.put(sv, tomTat("BC1", d)); continue; }
            if (h.loaiHd.equals("BC2")) { d.a14_15 = avg; diemMoi.put(sv, tomTat("BC2", d)); continue; }

            BigDecimal pb = reviews.findByMaDeTaiAndLoaiPhieu(maDeTai, "BM08_GVPB")
                    .flatMap(n -> reviewScores.findByMaNxAndMaSv(n.maNx, sv)).map(x -> x.diemPhanBien).orElse(avg);
            // Vắng bảo vệ: A22 và tổng kết bằng 0, không đạt. Không đủ điều kiện bảo vệ (mục 5): điểm 0.
            BigDecimal a22 = vang || !ok ? BigDecimal.ZERO
                    : TopicRules.round1(pb.add(avg).divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP));
            d.diemTbcHd = avg;
            d.a22_55 = a22;
            d.vangBaoVe = vang;
            d.diemTongKet = vang || !ok ? BigDecimal.ZERO : TopicRules.round1(part(d.a11_5, w, "a11", "0.05")
                    .add(part(d.a12_10, w, "a12", "0.10")).add(part(d.a13_15, w, "a13", "0.15"))
                    .add(part(d.a14_15, w, "a14", "0.15")).add(part(a22, w, "a22", "0.55")));
            BigDecimal passScore = new BigDecimal(Body.text(w.getOrDefault("pass_score", "4.0")));
            d.ketQuaBaoVe = vang || !ok || Boolean.parseBoolean(Body.text(failed.get(sv))) || d.diemTongKet.compareTo(passScore) < 0 ? "KHONG_DAT" : "DAT";
            if (d.ketQuaBaoVe.equals("DAT")) passed++;
            else truot.add(users.findById(sv).orElseThrow().hoTen + (vang ? " (vắng)" : ok ? "" : " (không đủ điều kiện bảo vệ)"));
            diemMoi.put(sv, tomTat("BAO_VE", d));
            KetQuaBuoi k = sessions.findByMaHdAndMaDeTaiAndMaSv(maHd, maDeTai, sv).orElseGet(KetQuaBuoi::new);
            k.maHd = maHd;
            k.maDeTai = maDeTai;
            k.maSv = sv;
            k.diemA22 = a22;
            k.vang = vang;
            k.danhKhongDat = !vang && Boolean.parseBoolean(Body.text(failed.get(sv)));
            k.ketQua = d.ketQuaBaoVe;
            sessions.save(k);
        }

        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai).orElseGet(BienBanHoiDong::new);
        b.maHd = maHd;
        b.maDeTai = maDeTai;
        b.noiDungHoiDap = in.str("noi_dung_hoi_dap");
        String truoc = b.yeuCauChinhSua == null ? "" : b.yeuCauChinhSua;
        b.yeuCauChinhSua = in.str("yeu_cau_chinh_sua");
        if (defense && passed < team.size() && b.noiDungHoiDap.isEmpty()) {
            throw ApiException.sai("Sinh viên không đạt: " + String.join(", ", truot) + ". Vui lòng ghi lý do vào nội dung hỏi đáp.");
        }
        b.kyThuKy = true;
        b.kyChuTich = false;
        minutes.save(b);
        h.trangThai = "DA_NHAP_BIEN_BAN";
        if (defense) {
            // Sửa điểm của người đã nộp bản chỉnh sửa thì bản đó phải xác nhận lại. Bạn cùng nhóm bảo vệ buổi sau thì nộp bản riêng, không kéo theo người đã xong.
            String yeuCau = b.yeuCauChinhSua;
            var daNop = team.stream().map(sv -> rules.score(maDeTai, sv)).filter(d -> d.xacNhanChinhSua != null).toList();
            daNop.forEach(d -> d.xacNhanChinhSua = "DAT".equals(d.ketQuaBaoVe) ? "DANG_XET" : null);
            if (!daNop.isEmpty()) corrections.findByMaDeTai(maDeTai).ifPresent(x -> {
                if (x.xacNhanGvhd || x.xacNhanThuKyHd || x.giaoVuNhanLuuChieu) audit.log("XAC_NHAN_LAI_BAN_SUA", "de_tai", maDeTai, null, Map.of("ten_hd", h.tenHd));
                x.xacNhanGvhd = false;
                x.xacNhanThuKyHd = false;
                x.giaoVuNhanLuuChieu = false;
                if (!yeuCau.isEmpty() && !yeuCau.equals(truoc)) x.yeuCauSuaTiep = yeuCau;
            });
        }
        if (defense) {
            slot.ketLuanHd = passed > 0 ? "DAT_CHO_SUA" : "KHONG_DAT";
            // Chưa ai đạt: còn người chưa dùng hết hai lần thì chờ bảo vệ tiếp, không thì kết thúc (Phụ lục 20.1, 6c, 6d, 6e).
            boolean anyPassed = rules.memberIds(t.dt().maNhom).stream()
                    .anyMatch(sv -> "DAT".equals(rules.score(maDeTai, sv).ketQuaBaoVe));
            t.dt().trangThaiDeTai = anyPassed ? "DA_BAO_VE_CHO_SUA" : hoiDong.conLanBaoVe(maDeTai) ? "CHO_BAO_VE_LAI" : "KHONG_DAT";
        } else if (t.dt().trangThaiDeTai.equals("DU_DK_" + h.loaiHd)) {
            t.dt().trangThaiDeTai = "DA_CHAM_" + h.loaiHd;
        }
        audit.log("NHAP_DIEM_HOI_DONG", "phieu_cham_hoi_dong", maHd + "-" + maDeTai, lapLan2 ? Map.of("diem", diemCu) : null,
                Map.of("so_sv", team.size(), "loai_hd", h.loaiHd, "diem", diemMoi, "vang_thanh_vien", List.copyOf(away)));
        return Res.ok("Đã lưu điểm và biên bản, chờ Chủ tịch ký chốt.");
    }

    private static String tomTat(String loai, DiemHocPhan d) {
        if (loai.equals("BC1")) return "A13: " + d.a13_15;
        if (loai.equals("BC2")) return "A14: " + d.a14_15;
        return "A22: " + d.a22_55 + ", tổng kết: " + d.diemTongKet + ", " + d.ketQuaBaoVe;
    }

    /** Sai lệch với biên bản giấy mà Thư ký chưa sửa; null khi không có. */
    public String saiLech(long maHd, long maDeTai) {
        return audit.lyDoDangCho("GHI_NHAN_SAI_LECH", maDeTai + "-" + maHd, "NHAP_DIEM_HOI_DONG", maHd + "-" + maDeTai);
    }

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
        if (saiLech(maHd, maDeTai) != null) throw ApiException.xungDot("Giáo vụ ghi nhận biên bản lệch với bản giấy, chờ Thư ký sửa rồi mới ký lại.");
        b.kyChuTich = true;
        audit.log("CHU_TICH_KY_BIEN_BAN", "bien_ban_hoi_dong", maHd + "-" + maDeTai, null, Map.of("ky_chu_tich", true));
        return Res.ok("Đã ký chốt biên bản.");
    }

    /** Giáo vụ xác nhận khớp bản giấy, hoặc {approve: false, ly_do} ghi nhận sai lệch để Thư ký sửa và Chủ tịch ký lại (6.6). */
    public Res verifyMinutes(long maHd, long maDeTai, Body in) {
        me.require("GVU");
        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.xungDot("Thư ký hội đồng chưa lập biên bản cho đề tài này."));
        HoiDong h = hoiDong.council(maHd);
        if (!b.kyChuTich) throw ApiException.xungDot("Chủ tịch hội đồng chưa ký chốt biên bản này.");
        if (Boolean.FALSE.equals(in.bool("approve"))) {
            if (b.giaoVuDoiChieuBanCung) throw ApiException.xungDot("Biên bản này đã được xác nhận khớp với bản giấy.");
            if (h.loaiHd.equals("BAO_VE") ? hoiDong.defenses(maDeTai).stream().anyMatch(x -> x.caHop.isAfter(h.caHop)) : TopicRules.rank(rules.topic(maDeTai).dt()) >= 6) {
                throw ApiException.xungDot("Đề tài đã được xếp hoặc đã qua buổi bảo vệ sau, không sửa điểm buổi này được nữa.");
            }
            if (hoiDong.examinees(h, maDeTai).stream().anyMatch(sv -> Boolean.TRUE.equals(rules.score(maDeTai, sv).daKhoaSoHocPhan))) {
                throw ApiException.xungDot("Điểm đã khóa sổ, không sửa được nữa.");
            }
            String lyDo = in.lyDoTraLai("Thư ký biết chỗ cần sửa");
            b.kyChuTich = false;
            // Điểm sắp đổi thì chữ ký bảng điểm của Khoa (nếu có) không còn đúng, Khoa ký lại sau.
            hoiDong.examinees(h, maDeTai).forEach(sv -> rules.score(maDeTai, sv).bcnKyDuyet = false);
            audit.log("GHI_NHAN_SAI_LECH", "hoi_dong", maDeTai + "-" + maHd, null, Map.of("ly_do", lyDo, "ten_de_tai", rules.topic(maDeTai).dt().tenDeTai));
            return Res.ok("Đã ghi nhận sai lệch. Thư ký sửa lại rồi Chủ tịch ký lại.");
        }
        b.giaoVuDoiChieuBanCung = true;
        // Hội đồng chỉ khóa nhập điểm khi mọi đề tài đã có biên bản và đã đối chiếu.
        boolean all = slots.findByMaHd(maHd).stream()
                .allMatch(p -> minutes.findByMaHdAndMaDeTai(maHd, p.maDeTai).map(x -> x.giaoVuDoiChieuBanCung).orElse(false));
        if (all) h.trangThai = "DA_DOI_CHIEU_BAN_CUNG";
        audit.log("DOI_CHIEU_BAN_CUNG_UC16", "bien_ban_hoi_dong", maHd + "-" + maDeTai, null, Map.of("giao_vu_doi_chieu_ban_cung", true));
        return Res.ok("Đã đối chiếu biên bản với bản giấy.");
    }
}
