package vn.edu.hou.fit.doan.hoidong;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.tracuu.ReminderService;

/** Phân hệ 5 Quản lý hội đồng: 5.1 lập, 5.2 phân bổ đề tài, 5.3 kiểm tra trùng, 5.4 duyệt, 5.5 xếp phòng, 5.6 công bố. */
@Service
@Transactional
public class HoiDongService {
    private static final int RETAKE_DAYS = 45;
    private static final Map<String, String> VAI_TRO = Map.of("CHU_TICH", "Chủ tịch", "THU_KY", "Thư ký", "UY_VIEN", "Ủy viên");
    private static final Map<String, String> VIEC = Map.of("CHU_TICH", "chấm điểm và ký xác nhận biên bản",
            "THU_KY", "nhập điểm và lập biên bản", "UY_VIEN", "chấm điểm");
    private final HoiDongRepo councils;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final NguoiDungRepo users;
    private final DonHoanBaoVeRepo hoan;
    private final DiemHocPhanRepo scores;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;
    private final ReminderService mail;

    public HoiDongService(HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                          BienBanHoiDongRepo minutes, NguoiDungRepo users, DonHoanBaoVeRepo hoan, DiemHocPhanRepo scores,
                          TopicRules rules, AuditService audit, Me me, ReminderService mail) {
        this.councils = councils;
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.users = users;
        this.hoan = hoan;
        this.scores = scores;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
        this.mail = mail;
    }

    public HoiDong council(long id) {
        return councils.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy hội đồng."));
    }

    /** Các hội đồng bảo vệ đề tài đã được xếp vào, theo thứ tự thời gian (bỏ dự thảo bị yêu cầu sửa). */
    public List<HoiDong> defenses(long maDeTai) {
        return slots.findByMaDeTai(maDeTai).stream().map(p -> council(p.maHd))
                .filter(h -> h.loaiHd.equals("BAO_VE") && !h.trangThai.equals("YEU_CAU_SUA"))
                .sorted(Comparator.comparing((HoiDong h) -> h.caHop)).toList();
    }

    /** Còn biên bản bảo vệ chưa được Chủ tịch ký chốt, tức điểm vẫn có thể bị sửa. */
    public boolean chuaKyChot(long maDeTai) {
        return defenses(maDeTai).stream().anyMatch(h -> minutes.findByMaHdAndMaDeTai(h.maHd, maDeTai).map(b -> !b.kyChuTich).orElse(false));
    }

    /** Còn biên bản chưa đối chiếu với bản giấy. Khóa sổ rồi mới thấy lệch thì không sửa điểm được nữa. */
    public boolean chuaDoiChieu(long maDeTai) {
        return slots.findByMaDeTai(maDeTai).stream().anyMatch(p -> minutes.findByMaHdAndMaDeTai(p.maHd, maDeTai).map(b -> !b.giaoVuDoiChieuBanCung).orElse(false));
    }

    /** Như trên nhưng chỉ xét những buổi bảo vệ mà chính sinh viên này dự: biên bản buổi sau của bạn cùng nhóm không giữ bạn đã đạt lại. */
    public boolean chuaKyChot(long maDeTai, String sv) {
        return defenses(maDeTai).stream().anyMatch(h -> minutes.findByMaHdAndMaDeTai(h.maHd, maDeTai).map(b -> !b.kyChuTich).orElse(false) && examinees(h, maDeTai).contains(sv));
    }

    public boolean chuaDoiChieu(long maDeTai, String sv) {
        return slots.findByMaDeTai(maDeTai).stream().anyMatch(p -> minutes.findByMaHdAndMaDeTai(p.maHd, maDeTai).map(b -> !b.giaoVuDoiChieuBanCung).orElse(false)
                && examinees(council(p.maHd), maDeTai).contains(sv));
    }

    /** Ngày cuối còn được bảo vệ lần 2 của người đến hạn sớm nhất; null khi không ai chờ lần 2. */
    public LocalDate hanBaoVeLai(long maDeTai) { return hanBaoVeLai(maDeTai, team(maDeTai)); }

    public LocalDate hanBaoVeLai(long maDeTai, List<String> ai) {
        return ai.stream().filter(sv -> "KHONG_DAT".equals(ketQua(maDeTai, sv))).map(sv -> attempts(maDeTai, sv)).filter(x -> x.size() == 1)
                .map(x -> x.get(0).caHop.toLocalDate().plusDays(RETAKE_DAYS)).filter(d -> !d.isBefore(LocalDate.now())).min(Comparator.naturalOrder()).orElse(null);
    }

    private List<String> team(long maDeTai) { return rules.memberIds(rules.topic(maDeTai).dt().maNhom); }

    /** Kết quả bảo vệ mới nhất: DAT, KHONG_DAT, hoặc null khi chưa bảo vệ lần nào. */
    private String ketQua(long maDeTai, String sv) {
        return scores.findByMaDeTaiAndMaSv(maDeTai, sv).map(d -> d.ketQuaBaoVe).orElse(null);
    }

    private boolean anyFailed(long maDeTai) {
        return team(maDeTai).stream().anyMatch(sv -> "KHONG_DAT".equals(ketQua(maDeTai, sv)));
    }

    private boolean minuted(HoiDong h, long maDeTai) { return minutes.findByMaHdAndMaDeTai(h.maHd, maDeTai).isPresent(); }

    /** Sinh viên được Khoa đồng ý hoãn ở buổi bảo vệ này (Phụ lục 20.1, mục 6c). */
    public boolean duocHoan(long maHd, long maDeTai, String sv) {
        return hoan.findByMaHdAndMaDeTai(maHd, maDeTai).stream().anyMatch(x -> x.maSv.equals(sv) && x.trangThai.equals("DA_DUYET"));
    }

    /** Được hoãn và đến nay chưa bảo vệ lần nào, nên chưa có điểm. */
    public boolean choSauHoan(long maDeTai, String sv) {
        return scores.findByMaDeTaiAndMaSv(maDeTai, sv).map(d -> d.ketQuaBaoVe == null && d.diemTongKet == null).orElse(true)
                && hoan.findByMaDeTai(maDeTai).stream().anyMatch(x -> x.maSv.equals(sv) && x.trangThai.equals("DA_DUYET"));
    }

    /** Các buổi đã có biên bản mà sinh viên phải bảo vệ; buổi được hoãn không tính là một lần. */
    private List<HoiDong> attempts(long maDeTai, String sv) {
        return defenses(maDeTai).stream().filter(h -> minuted(h, maDeTai) && !duocHoan(h.maHd, maDeTai, sv)).toList();
    }

    /** Đã qua đúng một lần không đạt và ngày này còn trong 45 ngày kể từ lần đó, hoặc chưa bảo vệ lần nào. */
    private static boolean allowed(String ketQua, List<HoiDong> before, LocalDate day) {
        return before.isEmpty() || "KHONG_DAT".equals(ketQua) && before.size() == 1
                && !day.isAfter(before.get(0).caHop.toLocalDate().plusDays(RETAKE_DAYS));
    }

    /** Sinh viên còn được bảo vệ vào ngày này: chưa đạt lần 1, hoặc được hoãn nên chưa bảo vệ. */
    public List<String> conCho(long maDeTai, LocalDate day) {
        return team(maDeTai).stream().filter(sv -> !"DAT".equals(ketQua(maDeTai, sv))
                && allowed(ketQua(maDeTai, sv), attempts(maDeTai, sv), day)).toList();
    }

    /** Còn sinh viên chưa dùng hết hai lần bảo vệ. */
    public boolean conLanBaoVe(long maDeTai) {
        return team(maDeTai).stream().anyMatch(sv -> !"DAT".equals(ketQua(maDeTai, sv)) && attempts(maDeTai, sv).size() < 2);
    }

    /** Sinh viên được chấm ở hội đồng này: bỏ người được hoãn, người đã đạt và người hết lượt bảo vệ. */
    public List<String> examinees(HoiDong h, long maDeTai) {
        List<String> team = team(maDeTai);
        if (!h.loaiHd.equals("BAO_VE")) return team;
        List<String> graded = seats.findByMaHd(h.maHd).stream().map(m -> m.maGv).toList();
        return team.stream().filter(sv -> {
            if (duocHoan(h.maHd, maDeTai, sv)) return false;
            if (graded.stream().anyMatch(gv -> sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(h.maHd, gv, maDeTai, sv).isPresent())) return true;
            List<HoiDong> before = attempts(maDeTai, sv).stream().filter(x -> x.caHop.isBefore(h.caHop)).toList();
            return allowed(ketQua(maDeTai, sv), before, h.caHop.toLocalDate());
        }).toList();
    }

    /**
     * Còn chờ bảo vệ lần 2 (Phụ lục 20.1, mục 6d, 6e): có sinh viên chưa đạt ở lần 1, và hội đồng lần 2
     * chưa chấm xong hoặc chưa lập nhưng còn trong 45 ngày. Không có lần thứ ba.
     */
    public boolean waitingRetake(long maDeTai) { return !choLan2(maDeTai).isEmpty(); }

    private List<String> choLan2(long maDeTai) {
        List<HoiDong> planned = defenses(maDeTai).stream().filter(h -> !minuted(h, maDeTai)).toList();
        return team(maDeTai).stream().filter(sv -> "KHONG_DAT".equals(ketQua(maDeTai, sv))).filter(sv -> {
            List<HoiDong> done = attempts(maDeTai, sv);
            return done.size() == 1 && (allowed("KHONG_DAT", done, LocalDate.now())
                    || planned.stream().anyMatch(h -> examinees(h, maDeTai).contains(sv)));
        }).toList();
    }

    /** Sinh viên chưa có kết quả cuối: được hoãn hoặc còn chờ bảo vệ lần 2. Xét theo từng người, các bạn khác vẫn ký điểm và khóa sổ được. */
    public Set<String> chuaCoKetQuaCuoi(long maDeTai) {
        Set<String> out = new HashSet<>(choLan2(maDeTai));
        team(maDeTai).stream().filter(sv -> choSauHoan(maDeTai, sv)).forEach(out::add);
        return out;
    }

    /** Sinh viên còn việc hoặc đã đạt ở đợt khác, để Giáo vụ và Khoa xem lại trước khi cho làm ở đợt này; null khi không có gì. */
    public String dotKhac(String sv, String maDot) {
        List<String> out = new ArrayList<>();
        for (NhomSv g : rules.nhomDotKhac(sv, maDot)) {
            DeTai t = rules.topicOf(g.maNhom);
            if (t == null || TopicRules.DA_DUNG.equals(t.trangThaiDeTai)) continue;
            DiemHocPhan d = scores.findByMaDeTaiAndMaSv(t.maDeTai, sv).orElse(null);
            if (d != null && "DAT".equals(d.ketQuaBaoVe)) out.add("đã bảo vệ đạt ở đợt " + g.maDot);
            else if (d != null && Boolean.TRUE.equals(d.daKhoaSoHocPhan)) continue; // không đạt, làm lại ở đợt này là đúng
            else if (choLan2(t.maDeTai).contains(sv)) out.add("đang chờ bảo vệ lần 2 ở đợt " + g.maDot);
            else if (d == null || d.ketQuaBaoVe == null && !List.of("KHONG_DU_DK", "KHONG_DAT").contains(t.trangThaiDeTai)) out.add("còn đề tài chưa xong ở đợt " + g.maDot);
        }
        return out.isEmpty() ? null : String.join("; ", out);
    }

    /** Đợt khác mà sinh viên còn chờ bảo vệ lần 2; null khi không có. Còn chờ thì chưa được đăng ký đợt mới. */
    public String dotChoLan2(String sv, String maDot) {
        return rules.nhomDotKhac(sv, maDot).stream().filter(g -> {
            DeTai t = rules.topicOf(g.maNhom);
            return t != null && choLan2(t.maDeTai).contains(sv) && !scores.findByMaDeTaiAndMaSv(t.maDeTai, sv).map(d -> Boolean.TRUE.equals(d.daKhoaSoHocPhan)).orElse(false);
        }).map(g -> g.maDot).findFirst().orElse(null);
    }

    public void chanChoLan2(String sv, String hoTen, String maDot) {
        String cu = dotChoLan2(sv, maDot);
        if (cu != null) throw ApiException.xungDot("Sinh viên " + hoTen + " đang chờ bảo vệ lần 2 ở đợt " + cu + " nên chưa đăng ký đợt này được.");
    }

    /** Đề tài không còn ai làm: rút khỏi các buổi họp chưa có biên bản. Trả về mã thành viên của những hội đồng đã công bố lịch. */
    public Set<String> rutDeTaiDung(long maDeTai) {
        Set<String> out = new LinkedHashSet<>();
        for (PhanBoDeTai p : slots.findByMaDeTai(maDeTai)) {
            if (minutes.findByMaHdAndMaDeTai(p.maHd, maDeTai).isPresent()) continue;
            HoiDong h = council(p.maHd);
            if (DA_CO_LICH.contains(h.trangThai)) seats.findByMaHd(h.maHd).forEach(m -> out.add(m.maGv));
            rutKhoiHoiDong(h, p, "RUT_DE_TAI_DUNG");
        }
        return out;
    }

    /** BC1, BC2: đúng 3 người. Bảo vệ: số lẻ, tối thiểu 3 (Phụ lục 20.1, mục 1a). */
    private static void kiemTraSoNguoi(String loaiHd, int so) {
        if (!loaiHd.equals("BAO_VE") && so != 3) throw ApiException.sai("Hội đồng " + loaiHd + " gồm đúng 3 giảng viên: Chủ tịch, Thư ký và Ủy viên.");
        if (so < 3 || so % 2 == 0) throw ApiException.sai("Hội đồng phải có số thành viên lẻ và tối thiểu 3 giảng viên.");
    }

    /** Đúng một Chủ tịch, một Thư ký, không trùng người, đều là giảng viên. */
    private Set<String> validateMembers(List<Map<String, Object>> list) {
        Set<String> lecturers = new LinkedHashSet<>();
        int chairs = 0, secretaries = 0;
        for (var m : list) {
            String gv = Body.text(m.get("ma_gv"));
            String role = Body.text(m.get("vai_tro_hd"));
            if (!lecturers.add(gv)) throw ApiException.sai("Một giảng viên không thể giữ hai vị trí trong cùng hội đồng.");
            if (!rules.hasRole(gv, "GV")) throw ApiException.sai("Thành viên hội đồng phải là giảng viên.");
            if (!List.of("CHU_TICH", "UY_VIEN", "THU_KY").contains(role)) throw ApiException.sai("Vị trí trong hội đồng không hợp lệ.");
            if (role.equals("CHU_TICH")) chairs++;
            if (role.equals("THU_KY")) secretaries++;
        }
        if (chairs != 1 || secretaries != 1) throw ApiException.sai("Hội đồng cần đúng 01 Chủ tịch và 01 Thư ký.");
        return lecturers;
    }

    /**
     * Các hội đồng khác họp cùng ngày, cùng buổi (trước 12:00 là sáng, từ 12:00 là chiều).
     * So theo buổi vì giờ bắt đầu, kết thúc của mỗi hội đồng không cố định.
     */
    private List<HoiDong> cungBuoi(LocalDateTime caHop, Long tru) {
        LocalDateTime dau = caHop.toLocalDate().atStartOfDay(), trua = dau.plusHours(12);
        boolean sang = caHop.isBefore(trua);
        return councils.findByCaHopGreaterThanEqualAndCaHopLessThan(sang ? dau : trua, sang ? trua : dau.plusDays(1)).stream()
                .filter(x -> !x.maHd.equals(tru) && !x.trangThai.equals("YEU_CAU_SUA")
                        && !slots.findByMaHd(x.maHd).isEmpty()).toList(); // mọi đề tài đã được hoãn thì không giữ chỗ nữa
    }

    private void conDeTai(HoiDong h) {
        if (slots.findByMaHd(h.maHd).isEmpty()) throw ApiException.xungDot("Hội đồng không còn đề tài nào nên không họp nữa.");
    }

    private static String tenBuoi(LocalDateTime caHop) {
        return caHop.getHour() < 12 ? "sáng" : "chiều";
    }

    /** Trong một buổi, một giảng viên chỉ ngồi một hội đồng. */
    private void kiemTraTrungBuoi(LocalDateTime caHop, Long tru, Set<String> lecturers) {
        for (HoiDong other : cungBuoi(caHop, tru)) {
            if (seats.findByMaHd(other.maHd).stream().anyMatch(x -> lecturers.contains(x.maGv))) {
                throw ApiException.xungDot("Có giảng viên đã thuộc hội đồng \"" + other.tenHd + "\" trong cùng buổi " + tenBuoi(caHop) + " này.");
            }
        }
    }

    /** Thay đổi, bổ sung thành viên khi có lý do khách quan (FR-06.3, Phụ lục 20.1, mục 3b). */
    public Res changeMembers(long id, Body in) {
        me.require("BCN");
        councils.khoaXepLich();
        HoiDong h = council(id);
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi lý do thay đổi.");
        List<PhanBoDeTai> assigned = slots.findByMaHd(id);
        if (assigned.stream().anyMatch(x -> minutes.findByMaHdAndMaDeTai(id, x.maDeTai).isPresent())) {
            throw ApiException.xungDot("Hội đồng đã lập biên bản, không thay thành viên được nữa.");
        }
        List<Map<String, Object>> list = in.list("thanh_vien").stream().map(Body::asMap).toList();
        kiemTraSoNguoi(h.loaiHd, list.size());
        Set<String> lecturers = validateMembers(list);
        kiemTraTrungBuoi(h.caHop, h.maHd, lecturers);
        for (PhanBoDeTai x : assigned) {
            var t = rules.topic(x.maDeTai);
            boolean uyVien = h.loaiHd.equals("BAO_VE") && list.size() > 3 && list.stream()
                    .anyMatch(m -> Body.text(m.get("ma_gv")).equals(t.nhom().maGvhd) && Body.text(m.get("vai_tro_hd")).equals("UY_VIEN"));
            if (lecturers.contains(t.nhom().maGvhd) && !uyVien) {
                throw ApiException.xungDot("Đề tài \"" + t.dt().tenDeTai + "\" có giảng viên hướng dẫn trong danh sách mới.");
            }
        }
        List<String> before = seats.findByMaHd(id).stream().map(x -> x.maGv + ":" + x.vaiTroHd).toList();
        // Người ở lại giữ phiếu đã chấm, người ra khỏi hội đồng thì bỏ phiếu
        var boPhieu = sheets.findByMaHd(id).stream().filter(p -> !lecturers.contains(p.maGv)).toList();
        sheets.deleteAll(boPhieu);
        sheets.flush();
        Map<String, ThanhVienHoiDong> cu = new HashMap<>();
        seats.findByMaHd(id).forEach(x -> cu.put(x.maGv, x));
        seats.deleteAll(cu.values().stream().filter(x -> !lecturers.contains(x.maGv)).toList());
        cu.values().removeIf(x -> !lecturers.contains(x.maGv));
        cu.values().forEach(x -> x.vaiTroHd = "UY_VIEN"); // mỗi hội đồng một Chủ tịch, một Thư ký: nhả ghế cũ trước khi đổi chỗ
        seats.flush();
        List<ThanhVienHoiDong> moi = new ArrayList<>(); // người mới vào hoặc đổi vai trò
        for (var m : list) {
            ThanhVienHoiDong seat = cu.getOrDefault(Body.text(m.get("ma_gv")), new ThanhVienHoiDong());
            seat.maHd = id;
            seat.maGv = Body.text(m.get("ma_gv"));
            seat.vaiTroHd = Body.text(m.get("vai_tro_hd"));
            seats.save(seat);
            if (!before.contains(seat.maGv + ":" + seat.vaiTroHd)) moi.add(seat);
        }
        audit.log("THAY_DOI_THANH_VIEN_HOI_DONG", "hoi_dong", id, Map.of("thanh_vien", before),
                Map.of("thanh_vien", list, "ly_do", reason));
        seats.flush();
        return Res.ok("Đã thay đổi thành viên hội đồng." + (boPhieu.isEmpty() ? "" : " Phiếu chấm của người ra khỏi hội đồng đã được bỏ.") + (h.trangThai.equals("DA_CONG_BO") ? baoThanhVien(h, moi, cu.keySet()) : ""));
    }

    public Res create(Body in) {
        me.require("TBM");
        councils.khoaXepLich();
        String name = in.str("ten_hd");
        String kind = in.strOr("loai_hd", "BAO_VE");
        LocalDateTime time;
        try {
            time = LocalDateTime.parse(in.str("ca_hop").replace(' ', 'T'));
        } catch (DateTimeParseException e) {
            throw ApiException.sai("Vui lòng chọn ngày giờ họp.");
        }
        if (time.toLocalDate().isBefore(LocalDate.now())) throw ApiException.sai("Ngày họp đã qua, vui lòng chọn lại.");
        Set<Long> topicIds = new LinkedHashSet<>();
        for (Object v : in.list("de_tai_ids")) {
            if (!Body.isNumber(v)) throw ApiException.sai("Danh sách đề tài không hợp lệ.");
            topicIds.add(Long.parseLong(Body.text(v)));
        }
        List<Map<String, Object>> list = in.list("thanh_vien").stream().map(Body::asMap).toList();
        if (name.isEmpty() || topicIds.isEmpty()) throw ApiException.sai("Vui lòng nhập tên hội đồng và chọn ít nhất 1 đề tài.");
        if (!List.of("BAO_VE", "BC1", "BC2").contains(kind)) throw ApiException.sai("Loại hội đồng không hợp lệ.");
        kiemTraSoNguoi(kind, list.size());
        Set<String> lecturers = validateMembers(list);

        kiemTraTrungBuoi(time, null, lecturers);

        // Đề tài đúng giai đoạn, chưa thuộc hội đồng cùng loại; GVHD không chấm nhóm của mình.
        String dept = users.findById(me.id()).orElseThrow().maBoMon;
        String boMon = dept != null ? dept : in.strOr("ma_bo_mon", "CNPM");
        String need = "DU_DK_" + kind;
        for (Long id : topicIds) {
            var t = rules.topic(id);
            String title = "Đề tài \"" + t.dt().tenDeTai + "\"";
            if (!boMon.equals(t.nhom().maBoMon)) throw ApiException.cam(title + " không thuộc bộ môn của bạn.");
            // Bảo vệ tiếp: còn sinh viên chưa đạt ở lần 1, hoặc được hoãn nên chưa bảo vệ.
            boolean retake = kind.equals("BAO_VE") && List.of("CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA").contains(t.dt().trangThaiDeTai)
                    && (anyFailed(id) || team(id).stream().anyMatch(sv -> choSauHoan(id, sv)));
            if (retake) {
                List<HoiDong> before = defenses(id);
                if (before.stream().anyMatch(x -> !minuted(x, id))) throw ApiException.xungDot(title + " đã được xếp vào buổi bảo vệ tiếp theo.");
                if (chuaKyChot(id)) throw ApiException.xungDot(title + " chưa được Chủ tịch ký chốt biên bản bảo vệ lần trước.");
                if (!conLanBaoVe(id)) throw ApiException.xungDot(title + " đã bảo vệ lần 2; không tổ chức bảo vệ lần thứ ba.");
                if (before.stream().anyMatch(x -> !time.isAfter(x.caHop))) throw ApiException.xungDot(title + ": buổi bảo vệ mới phải sau buổi trước.");
                if (conCho(id, time.toLocalDate()).isEmpty()) {
                    throw ApiException.xungDot(title + ": bảo vệ lần 2 phải diễn ra trong 45 ngày kể từ lần 1.");
                }
                // còn bạn được hoãn nên buổi vẫn lập được, nhưng bạn chưa đạt lần 1 sẽ mất lượt mà không ai biết
                List<String> kip = conCho(id, time.toLocalDate());
                String tre = conCho(id, LocalDate.now()).stream().filter(sv -> !kip.contains(sv))
                        .map(sv -> users.findById(sv).orElseThrow().hoTen + " phải bảo vệ lần 2 trước hết ngày "
                                + attempts(id, sv).get(0).caHop.plusDays(RETAKE_DAYS).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                        .collect(java.util.stream.Collectors.joining("; "));
                if (!tre.isEmpty()) throw ApiException.xungDot(title + ": " + tre + " (45 ngày kể từ lần 1). Hãy chọn ngày họp sớm hơn.");
            }
            // Qua buổi bảo vệ sau thì điểm buổi trước không sửa được nữa, nên bản giấy phải đối chiếu xong trước khi xếp buổi.
            if (kind.equals("BAO_VE") && chuaDoiChieu(id)) {
                throw ApiException.xungDot(title + " còn biên bản chưa đối chiếu với bản giấy. Giáo vụ Khoa đối chiếu xong mới xếp được buổi bảo vệ.");
            }
            if (!retake && !need.equals(t.dt().trangThaiDeTai)) throw ApiException.xungDot(title + " chưa ở giai đoạn phù hợp để xếp vào hội đồng này.");
            if (!kind.equals("BAO_VE") && !Boolean.TRUE.equals(kind.equals("BC1") ? t.dt().kyNhanBc1 : t.dt().kyNhanBc2)) {
                throw ApiException.xungDot(title + " chưa được Giáo vụ tiếp nhận báo cáo " + kind + ".");
            }
            // GVHD chỉ được ngồi hội đồng bảo vệ nhóm mình khi hội đồng hơn 3 người, làm Ủy viên không chấm (Phụ lục 20.1, 1a).
            boolean gvhdUyVien = kind.equals("BAO_VE") && list.size() > 3 && list.stream()
                    .anyMatch(m -> Body.text(m.get("ma_gv")).equals(t.nhom().maGvhd) && Body.text(m.get("vai_tro_hd")).equals("UY_VIEN"));
            if (lecturers.contains(t.nhom().maGvhd) && !gvhdUyVien) {
                throw ApiException.xungDot(title + " có giảng viên hướng dẫn trong hội đồng. Hãy bỏ giảng viên đó khỏi hội đồng hoặc bỏ đề tài ra.");
            }
            // Dự thảo bị yêu cầu sửa được lập lại: bỏ đề tài khỏi dự thảo cũ.
            slots.findByMaDeTai(id).stream().filter(p -> council(p.maHd).trangThai.equals("YEU_CAU_SUA")).forEach(slots::delete);
            if (!retake && slots.findByMaDeTai(id).stream().map(p -> council(p.maHd))
                    .anyMatch(x -> x.loaiHd.equals(kind) && !x.trangThai.equals("YEU_CAU_SUA"))) {
                throw ApiException.xungDot(title + " đã thuộc một hội đồng khác.");
            }
        }

        HoiDong h = new HoiDong();
        h.maDot = rules.currentCohort().maDot;
        h.maBoMon = boMon;
        h.tenHd = name;
        h.loaiHd = kind;
        h.caHop = time;
        h.trangThai = "CHO_XEP_PHONG";
        councils.saveAndFlush(h);
        for (var m : list) {
            ThanhVienHoiDong s = new ThanhVienHoiDong();
            s.maHd = h.maHd;
            s.maGv = Body.text(m.get("ma_gv"));
            s.vaiTroHd = Body.text(m.get("vai_tro_hd"));
            seats.save(s);
        }
        int order = 1;
        for (Long id : topicIds) {
            PhanBoDeTai p = new PhanBoDeTai();
            p.maHd = h.maHd;
            p.maDeTai = id;
            p.thuTuBaoCao = order++;
            p.ketLuanHd = "CHO_BAO_VE";
            slots.save(p);
        }
        audit.log("LAP_HOI_DONG_UC10A", "hoi_dong", h.maHd, null, Map.of("ten_hd", name, "members", list.size()));
        List<String> absent = kind.equals("BAO_VE") ? topicIds.stream().map(x -> rules.topic(x).dt().maGvpb)
                .filter(gv -> gv != null && !lecturers.contains(gv)).distinct()
                .map(gv -> users.findById(gv).map(u -> u.hoTen).orElse(gv)).toList() : List.of();
        String hint = absent.isEmpty() ? "" : " Gợi ý: nên có giảng viên phản biện trong hội đồng (còn thiếu " + String.join(", ", absent) + ").";
        return Res.ok(Map.of("ma_hd", h.maHd), "Đã lập danh sách hội đồng, chờ Giáo vụ Khoa xếp phòng." + hint);
    }

    private static boolean quaNgay(HoiDong h) { return h.caHop.toLocalDate().isBefore(LocalDate.now()); }

    private static String tenNgay(HoiDong h) { return h.caHop.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")); }

    public Res decide(long id, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định phê duyệt hoặc yêu cầu sửa.");
        HoiDong h = council(id);
        // đã duyệt mà chưa kịp công bố thì ngày họp qua: Khoa trả lại được để chọn ngày khác
        if (!h.trangThai.equals("CHO_PHE_DUYET") && !(h.trangThai.equals("DA_DUYET_CHO_CONG_BO") && quaNgay(h))) {
            throw ApiException.xungDot("Hội đồng này không ở trạng thái chờ phê duyệt.");
        }
        conDeTai(h);
        if (ok && quaNgay(h)) throw ApiException.xungDot("Ngày họp " + tenNgay(h) + " đã qua. Hãy yêu cầu sửa để Trưởng bộ môn chọn ngày khác.");
        String lyDo = ok ? "" : in.lyDoTraLai("Trưởng bộ môn lập lại hội đồng");
        h.trangThai = ok ? "DA_DUYET_CHO_CONG_BO" : "YEU_CAU_SUA";
        audit.log(ok ? "PHE_DUYET_HOI_DONG_UC11" : "YEU_CAU_SUA_HOI_DONG", "hoi_dong", id, null, Map.of("trang_thai", h.trangThai, "ly_do", lyDo));
        return Res.ok(ok ? "Đã phê duyệt hội đồng và lịch, chờ Giáo vụ công bố." : "Đã yêu cầu chỉnh sửa hội đồng.");
    }

    public Res assignRoom(long id, Body in) {
        me.require("GVU"); // Giáo vụ Khoa xếp lịch cho mọi đợt, kể cả BC2
        councils.khoaXepLich();
        String room = in.str("phong_hoc");
        if (room.isEmpty()) throw ApiException.sai("Vui lòng nhập phòng học.");
        HoiDong h = council(id);
        if (h.trangThai.equals("YEU_CAU_SUA") || h.trangThai.equals("DA_NHAP_BIEN_BAN") || h.trangThai.equals("DA_DOI_CHIEU_BAN_CUNG")) {
            throw ApiException.xungDot("Hội đồng đang ở trạng thái không xếp phòng được.");
        }
        conDeTai(h);
        for (HoiDong other : cungBuoi(h.caHop, h.maHd)) {
            if (other.phongHoc != null && room.equalsIgnoreCase(other.phongHoc.trim())) {
                throw ApiException.xungDot("Phòng " + room + " đã xếp cho hội đồng \"" + other.tenHd + "\" trong cùng buổi " + tenBuoi(h.caHop) + ".");
            }
        }
        if (room.equals(h.phongHoc) && !h.trangThai.equals("CHO_XEP_PHONG")) throw ApiException.xungDot("Hội đồng đang ở đúng phòng " + room + ", chưa có gì thay đổi.");
        // Lịch đã công bố thì mọi người đã nhận thư ghi phòng cũ, phải báo lại (BaoKetQuaService gửi thư).
        boolean daCongBo = h.trangThai.equals("DA_CONG_BO");
        audit.log(daCongBo ? "DOI_PHONG_HOI_DONG" : "XEP_PHONG_UC12", "hoi_dong", id, Collections.singletonMap("phong_hoc", h.phongHoc), Map.of("phong_hoc", room));
        h.phongHoc = room;
        if (daCongBo) return Res.ok("Đã đổi phòng." + (mail.configured() ? " Hệ thống đang gửi email báo phòng mới cho sinh viên, giảng viên và thành viên hội đồng."
                : " Chưa cấu hình máy chủ thư nên chưa gửi được email báo phòng mới."));
        if (h.trangThai.equals("CHO_XEP_PHONG")) h.trangThai = "CHO_PHE_DUYET";
        return Res.ok(h.trangThai.equals("CHO_PHE_DUYET") ? "Đã xếp phòng, chờ Ban Chủ nhiệm Khoa phê duyệt." : "Đã cập nhật phòng.");
    }

    /** Giáo vụ công bố danh sách và lịch sau khi Ban Chủ nhiệm Khoa duyệt. */
    public Res publish(long id) {
        me.require("GVU");
        HoiDong h = council(id);
        if (!h.trangThai.equals("DA_DUYET_CHO_CONG_BO")) throw ApiException.xungDot("Chỉ công bố được hội đồng đã được phê duyệt và chưa công bố.");
        conDeTai(h);
        if (quaNgay(h)) throw ApiException.xungDot("Ngày họp " + tenNgay(h) + " đã qua nên không công bố được. Hãy báo Ban Chủ nhiệm Khoa trả lại hội đồng để Trưởng bộ môn chọn ngày khác.");
        h.trangThai = "DA_CONG_BO";
        audit.log("CONG_BO_LICH_HOI_DONG", "hoi_dong", id, null, Map.of("trang_thai", h.trangThai));
        List<ThanhVienHoiDong> board = seats.findByMaHd(id);
        councils.flush(); // dữ liệu ghi được rồi mới gửi thư
        return Res.ok("Đã công bố lịch hội đồng." + baoThanhVien(h, board, Set.of()));
    }

    /** Báo từng thành viên qua email, ghi đúng vai trò của người đó. Thư không gửi được thì lịch vẫn được công bố, chỉ nói rõ trong thông báo. */
    private String baoThanhVien(HoiDong h, List<ThanhVienHoiDong> board, Set<String> doiVaiTro) {
        if (board.isEmpty()) return "";
        if (!mail.configured()) return " Chưa cấu hình máy chủ thư nên chưa gửi được email báo thành viên hội đồng.";
        String luc = h.caHop.format(DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy"));
        StringBuilder deTai = new StringBuilder();
        slots.findByMaHd(h.maHd).stream().sorted(Comparator.comparing((PhanBoDeTai p) -> p.thuTuBaoCao))
                .forEach(p -> deTai.append("\n- ").append(rules.topic(p.maDeTai).dt().tenDeTai));
        List<String> chuaGui = new ArrayList<>();
        List<NguoiDung> nhan = new ArrayList<>();
        List<ReminderService.Thu> thu = new ArrayList<>();
        for (ThanhVienHoiDong m : board) {
            NguoiDung u = users.findById(m.maGv).orElseThrow();
            if (u.email == null || u.email.isBlank()) {
                chuaGui.add(u.hoTen);
                continue;
            }
            nhan.add(u);
            thu.add(new ReminderService.Thu(u.email, (doiVaiTro.contains(u.maNd) ? "[FITHOU] Đổi vai trò trong hội đồng: " : "[FITHOU] Lịch hội đồng: ") + h.tenHd + ", " + luc,
                    "Kính gửi thầy/cô " + u.hoTen + (doiVaiTro.contains(u.maNd) ? ",\n\nVai trò của thầy/cô trong hội đồng đã thay đổi, thay cho thư trước. Thầy/cô làm " : ",\n\nThầy/cô được phân công làm ") + VAI_TRO.get(m.vaiTroHd) + " của hội đồng sau.\n\nHội đồng: " + h.tenHd
                            + "\nThời gian: " + luc + "\nPhòng: " + h.phongHoc + "\nĐề tài:" + deTai
                            + "\n\nTại buổi họp, thầy/cô đăng nhập bằng tài khoản giảng viên của mình để " + VIEC.get(m.vaiTroHd) + ". Đây là thư tự động, không cần trả lời."));
        }
        List<Boolean> ok = mail.sendMails(thu);
        for (int i = 0; i < nhan.size(); i++) if (!ok.get(i)) chuaGui.add(nhan.get(i).hoTen);
        int daGui = board.size() - chuaGui.size();
        return (daGui > 0 ? " Đã gửi email báo " + daGui + " thành viên hội đồng." : "")
                + (chuaGui.isEmpty() ? "" : " Chưa gửi được email báo " + String.join(", ", chuaGui) + ".");
    }

    private boolean graded(long maHd, long maDeTai, String sv) {
        return seats.findByMaHd(maHd).stream().anyMatch(m -> sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, m.maGv, maDeTai, sv).isPresent());
    }

    /** Sinh viên nộp đơn xin hoãn bảo vệ cho riêng mình (Phụ lục 20.1, mục 6c). */
    public Res requestPostpone(long maHd, long maDeTai, Body in) {
        me.require("SV");
        HoiDong h = council(maHd);
        if (!h.loaiHd.equals("BAO_VE") || !List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN").contains(h.trangThai)
                || slots.findByMaHdAndMaDeTai(maHd, maDeTai).isEmpty()) {
            throw ApiException.xungDot("Chỉ xin hoãn được buổi bảo vệ đã công bố lịch.");
        }
        if (!team(maDeTai).contains(me.id())) throw ApiException.cam("Bạn không phải thành viên của nhóm thực hiện đề tài này.");
        if (minuted(h, maDeTai)) throw ApiException.xungDot("Hội đồng đã lập biên bản cho đề tài này, không xin hoãn được nữa.");
        var mine = hoan.findByMaDeTai(maDeTai).stream().filter(x -> x.maSv.equals(me.id())).toList();
        if (mine.stream().anyMatch(x -> x.trangThai.equals("CHO_DUYET"))) throw ApiException.xungDot("Bạn đã nộp đơn, đang chờ Ban Chủ nhiệm Khoa duyệt.");
        if (mine.stream().anyMatch(x -> x.trangThai.equals("DA_DUYET"))) throw ApiException.xungDot("Mỗi sinh viên chỉ được hoãn bảo vệ một lần, bạn đã được hoãn rồi.");
        if (!examinees(h, maDeTai).contains(me.id())) throw ApiException.xungDot("Bạn không phải bảo vệ ở buổi này.");
        if (graded(maHd, maDeTai, me.id())) throw ApiException.xungDot("Hội đồng đã chấm bạn ở buổi này, không xin hoãn được nữa.");
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ lý do xin hoãn bảo vệ.");
        if (reason.length() > 1000) throw ApiException.sai("Lý do tối đa 1000 ký tự.");
        DonHoanBaoVe x = new DonHoanBaoVe();
        x.maHd = maHd;
        x.maDeTai = maDeTai;
        x.maSv = me.id();
        x.lyDo = reason;
        hoan.save(x);
        audit.log("NOP_DON_HOAN_BAO_VE", "don_hoan_bao_ve", maHd + "-" + maDeTai, null, Map.of("ma_don", x.maDon));
        return Res.ok("Đã nộp đơn xin hoãn bảo vệ, chờ Ban Chủ nhiệm Khoa duyệt.");
    }

    /** Ban Chủ nhiệm Khoa duyệt đơn: đồng ý thì sinh viên không bị điểm 0 và chờ xếp buổi bảo vệ sau. */
    public Res decidePostpone(long maDon, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc từ chối.");
        DonHoanBaoVe x = hoan.findById(maDon).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đơn xin hoãn bảo vệ."));
        if (!x.trangThai.equals("CHO_DUYET")) throw ApiException.xungDot("Đơn này đã được xử lý.");
        HoiDong h = council(x.maHd);
        String key = x.maHd + "-" + x.maDeTai;
        if (!ok) {
            String reason = in.lyDoTraLai("sinh viên biết");
            if (reason.length() > 1000) throw ApiException.sai("Lý do tối đa 1000 ký tự.");
            x.lyDoTuChoi = reason;
            x.trangThai = "TU_CHOI";
            audit.log("TU_CHOI_DON_HOAN_BAO_VE", "don_hoan_bao_ve", key, null, Map.of("ma_don", maDon));
            return Res.ok("Đã từ chối đơn xin hoãn bảo vệ.");
        }
        if (graded(x.maHd, x.maDeTai, x.maSv) || minuted(h, x.maDeTai)) throw ApiException.xungDot("Hội đồng đã chấm sinh viên này, không thể hoãn.");
        x.trangThai = "DA_DUYET";
        hoan.saveAndFlush(x);
        audit.log("DUYET_DON_HOAN_BAO_VE", "don_hoan_bao_ve", key, null, Map.of("ma_don", maDon));
        if (!examinees(h, x.maDeTai).isEmpty()) return Res.ok("Đã đồng ý cho sinh viên hoãn bảo vệ.");
        // Không còn ai bảo vệ ở buổi này: rút đề tài khỏi hội đồng để xếp buổi khác.
        slots.findByMaHdAndMaDeTai(x.maHd, x.maDeTai).ifPresent(p -> rutKhoiHoiDong(h, p, "HOAN_HOP_HOI_DONG"));
        audit.log("HOAN_BAO_VE", "phan_bo_de_tai_hoi_dong", x.maHd + ":" + x.maDeTai, null, Map.of("ly_do", "Mọi sinh viên phải bảo vệ ở buổi này đều được hoãn"));
        return Res.ok("Đã đồng ý hoãn. Không còn sinh viên nào bảo vệ ở buổi này nên đề tài được rút khỏi hội đồng.");
    }

    private static final List<String> DA_CO_LICH = List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN", "DA_DOI_CHIEU_BAN_CUNG");

    private void rutKhoiHoiDong(HoiDong h, PhanBoDeTai slot, String viec) {
        slots.delete(slot);
        slots.flush();
        // các đề tài còn lại đã đối chiếu xong thì hội đồng cũng xong, không chờ đề tài vừa rút
        List<PhanBoDeTai> con = slots.findByMaHd(h.maHd);
        if (h.trangThai.equals("DA_NHAP_BIEN_BAN") && !con.isEmpty()
                && con.stream().allMatch(p -> minutes.findByMaHdAndMaDeTai(h.maHd, p.maDeTai).map(b -> b.giaoVuDoiChieuBanCung).orElse(false))) h.trangThai = "DA_DOI_CHIEU_BAN_CUNG";
        if (DA_CO_LICH.contains(h.trangThai)) {
            audit.log(viec, "hoi_dong", h.maHd, null, Map.of("ten_de_tai", rules.topic(slot.maDeTai).dt().tenDeTai));
        }
    }

    /** Hoãn buổi họp (bảo vệ, BC1 hoặc BC2): rút đề tài khỏi hội đồng khi chưa có biên bản, bỏ phiếu chấm đã ghi dở. */
    public Res postpone(long maHd, long maDeTai, Body in) {
        me.require("BCN");
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ lý do hoãn bảo vệ.");
        PhanBoDeTai slot = slots.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.khongThay("Đề tài không thuộc hội đồng này."));
        if (minutes.findByMaHdAndMaDeTai(maHd, maDeTai).isPresent()) {
            throw ApiException.xungDot("Hội đồng đã lập biên bản cho đề tài này, không thể hoãn.");
        }
        sheets.deleteAll(sheets.findByMaHdAndMaDeTai(maHd, maDeTai));
        sheets.flush();
        rutKhoiHoiDong(council(maHd), slot, "HOAN_HOP_HOI_DONG");
        // đơn đang chờ thì khép lại, không tính vào lượt hoãn duy nhất của sinh viên
        hoan.findByMaHdAndMaDeTai(maHd, maDeTai).stream().filter(x -> x.trangThai.equals("CHO_DUYET")).forEach(x -> x.trangThai = "HOI_DONG_HOAN");
        audit.log("HOAN_BAO_VE", "phan_bo_de_tai_hoi_dong", maHd + ":" + maDeTai, null, Map.of("ly_do", reason));
        return Res.ok("Đã rút đề tài khỏi hội đồng. Đề tài quay lại danh sách chờ xếp hội đồng.");
    }
}
