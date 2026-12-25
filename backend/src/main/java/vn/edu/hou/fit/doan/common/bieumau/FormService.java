package vn.edu.hou.fit.doan.common.bieumau;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Xuất biểu mẫu BM ra Word, điền sẵn dữ liệu đang có; phần chữ ký để trống để ký bản cứng. */
@Service
@Transactional(readOnly = true)
public class FormService {
    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put("BM-02", "Phiếu thông tin đồ án, khóa luận");
        NAMES.put("BM-04", "Sổ theo dõi tiến độ");
        NAMES.put("BM-05", "Biên bản đánh giá lần 1 (BC1)");
        NAMES.put("BM-06", "Biên bản đánh giá lần 2 (BC2)");
        NAMES.put("BM-07", "Phiếu nhận xét hướng dẫn");
        NAMES.put("BM-08", "Phiếu nhận xét phản biện");
        NAMES.put("BM-09", "Danh mục hồ sơ đăng ký bảo vệ");
        NAMES.put("BM-10a", "Phiếu đánh giá của thành viên hội đồng");
        NAMES.put("BM-10b", "Phiếu tổng hợp điểm");
        NAMES.put("BM-10c", "Biên bản họp hội đồng bảo vệ");
        NAMES.put("BM-11", "Giấy xác nhận chỉnh sửa");
    }
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");
    private static final List<String> SEAT_ORDER = List.of("CHU_TICH", "THU_KY", "UY_VIEN");
    private static final Map<String, String> SEAT = Map.of("CHU_TICH", "Chủ tịch", "THU_KY", "Thư ký", "UY_VIEN", "Ủy viên");

    private final NguoiDungRepo users;
    private final ThanhVienNhomRepo members;
    private final DiemHocPhanRepo scores;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final HoSoBaoVeRepo dossiers;
    private final HoiDongRepo councils;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final DonHoanBaoVeRepo hoan;
    private final KetQuaBuoiRepo sessions;
    private final XacNhanChinhSuaRepo corrections;
    private final NopSanPhamDotRepo submissions;
    private final DonBm01Repo petitions;
    private final TopicRules rules;
    private final Me me;

    public FormService(NguoiDungRepo users, ThanhVienNhomRepo members, DiemHocPhanRepo scores, NhanXetRepo reviews,
                       DiemPhanBienRepo reviewScores, HoSoBaoVeRepo dossiers, HoiDongRepo councils, ThanhVienHoiDongRepo seats,
                       PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets, BienBanHoiDongRepo minutes, DonHoanBaoVeRepo hoan, KetQuaBuoiRepo sessions,
                       XacNhanChinhSuaRepo corrections, NopSanPhamDotRepo submissions, DonBm01Repo petitions, TopicRules rules, Me me) {
        this.users = users;
        this.members = members;
        this.scores = scores;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.dossiers = dossiers;
        this.councils = councils;
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.hoan = hoan;
        this.sessions = sessions;
        this.corrections = corrections;
        this.submissions = submissions;
        this.petitions = petitions;
        this.rules = rules;
        this.me = me;
    }

    /** Sinh viên: đề tài của nhóm mình. Giảng viên: mình hướng dẫn, phản biện hoặc ngồi hội đồng. */
    private TopicRules.Topic visible(long id) {
        var t = rules.topic(id);
        String uid = me.id();
        boolean ok = switch (me.role()) {
            case "ADMIN", "BCN", "GVU", "TBM" -> true;
            case "SV" -> members.findByMaNhomAndMaSv(t.dt().maNhom, uid).isPresent();
            case "GV" -> uid.equals(t.nhom().maGvhd) || uid.equals(t.dt().maGvpb)
                    || slots.findByMaDeTai(id).stream().anyMatch(p -> seats.findByMaHd(p.maHd).stream().anyMatch(s -> s.maGv.equals(uid)));
            default -> false;
        };
        if (!ok) throw ApiException.cam("Bạn không có quyền xem biểu mẫu của đề tài này.");
        return t;
    }

    private record Board(HoiDong h, BienBanHoiDong b) {}

    /** Hội đồng mới nhất của loại đó đã có biên bản; sinh viên chỉ thấy khi Chủ tịch đã ký. */
    private Optional<Board> board(long topic, String kind) { return board(topic, kind, null); }

    /** Có maHd thì chỉ lấy đúng hội đồng đó (xuất lại biên bản bảo vệ lần 1). */
    private Optional<Board> board(long topic, String kind, Long maHd) {
        return boards(topic, kind).stream().filter(x -> maHd == null || x.h().maHd.equals(maHd))
                .max(Comparator.comparing((Board x) -> x.h().caHop));
    }

    private List<Board> boards(long topic, String kind) {
        return slots.findByMaDeTai(topic).stream()
                .map(p -> councils.findById(p.maHd).orElseThrow())
                .filter(h -> h.loaiHd.equals(kind))
                .flatMap(h -> minutes.findByMaHdAndMaDeTai(h.maHd, topic).stream().map(b -> new Board(h, b)))
                .filter(x -> !me.is("SV") || x.b().kyChuTich).toList();
    }

    private boolean available(long id, String code, Long maHd) {
        return switch (code) {
            case "BM-02", "BM-04" -> true;
            case "BM-05" -> board(id, "BC1").isPresent();
            case "BM-06" -> board(id, "BC2").isPresent();
            case "BM-07" -> reviews.findByMaDeTaiAndLoaiPhieu(id, "BM07_GVHD").isPresent();
            case "BM-08" -> reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB").isPresent();
            case "BM-09" -> dossiers.findByMaDeTai(id).isPresent();
            // Phiếu chấm cá nhân không công bố cho sinh viên.
            case "BM-10a", "BM-10b" -> !me.is("SV") && board(id, "BAO_VE", maHd).isPresent();
            case "BM-10c" -> board(id, "BAO_VE", maHd).isPresent();
            case "BM-11" -> corrections.findByMaDeTai(id).isPresent();
            default -> false;
        };
    }

    public List<Map<String, String>> list(long id) { return list(id, null); }

    private List<Map<String, String>> list(long id, Long maHd) {
        visible(id);
        return NAMES.entrySet().stream().filter(e -> available(id, e.getKey(), maHd))
                .map(e -> Map.of("ma", e.getKey(), "ten", e.getValue())).toList();
    }

    public Docx document(long id, String code) { return document(id, code, null); }

    private Docx document(long id, String code, Long maHd) {
        var t = visible(id);
        if (!available(id, code, maHd)) throw ApiException.khongThay("Chưa có dữ liệu để xuất biểu mẫu này.");
        Docx d = header();
        switch (code) {
            case "BM-02" -> info(d, t);
            case "BM-04" -> logbook(d, t);
            case "BM-05" -> progressMinutes(d, t, board(id, "BC1").orElseThrow(), 1);
            case "BM-06" -> progressMinutes(d, t, board(id, "BC2").orElseThrow(), 2);
            case "BM-07" -> supervisorReview(d, t, reviews.findByMaDeTaiAndLoaiPhieu(id, "BM07_GVHD").orElseThrow());
            case "BM-08" -> reviewerReview(d, t, reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB").orElseThrow());
            case "BM-09" -> checklist(d, t, dossiers.findByMaDeTai(id).orElseThrow());
            case "BM-10a" -> memberSheets(d, t, board(id, "BAO_VE", maHd).orElseThrow());
            case "BM-10b" -> summary(d, t, board(id, "BAO_VE", maHd).orElseThrow());
            case "BM-10c" -> defenseMinutes(d, t, board(id, "BAO_VE", maHd).orElseThrow());
            default -> correction(d, t, corrections.findByMaDeTai(id).orElseThrow());
        }
        return d;
    }

    /** Trọn bộ biểu mẫu đã có dữ liệu của mọi đề tài trong một hội đồng, mỗi đề tài một thư mục. */
    public byte[] councilBundle(long maHd) {
        me.require("ADMIN", "BCN", "GVU", "TBM");
        var assigned = slots.findByMaHd(maHd);
        Long only = councils.findById(maHd).filter(h -> h.loaiHd.equals("BAO_VE")).map(h -> h.maHd).orElse(null);
        if (assigned.isEmpty()) throw ApiException.khongThay("Hội đồng này chưa có đề tài.");
        var bytes = new java.io.ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(bytes, java.nio.charset.StandardCharsets.UTF_8)) {
            for (var p : assigned) {
                for (var form : list(p.maDeTai, only)) {
                    zip.putNextEntry(new java.util.zip.ZipEntry("de-tai-" + p.maDeTai + "/" + form.get("ten") + ".docx"));
                    zip.write(document(p.maDeTai, form.get("ma"), only).build());
                    zip.closeEntry();
                }
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** BM-01: đơn xin làm đồ án, khóa luận của sinh viên diện xét riêng. */
    public Docx petition(long id) {
        DonBm01 p = petitions.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đơn."));
        if (!me.is("ADMIN", "BCN", "GVU", "TBM") && !me.id().equals(p.maSv) && !me.id().equals(p.maGvhdDuKien)) {
            throw ApiException.cam("Bạn không có quyền xem đơn này.");
        }
        NguoiDung sv = user(p.maSv);
        return header().center("ĐƠN XIN LÀM ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP")
                .p("Kính gửi: Ban Chủ nhiệm Khoa Công nghệ Thông tin – Trường Đại học Mở Hà Nội")
                .p("Tên em là: " + sv.hoTen + "    Mã sinh viên: " + sv.maNd)
                .p("Sinh viên lớp: " + blank(sv.lopHanhChinh))
                .p("Số tín chỉ tích lũy: " + blank(sv.soTcTichLuy))
                .p("Lý do đề nghị được xét riêng:\n" + blank(p.lyDo))
                .p("Giảng viên được mời hướng dẫn: " + name(p.maGvhdDuKien))
                .p("Em xin cam đoan sẽ nỗ lực hết sức để đạt kết quả tốt nhất. Em xin chân thành cảm ơn!")
                .right("Hà Nội, ngày ..... tháng ..... năm 20.....")
                .signatures("Ý kiến giảng viên được mời hướng dẫn", "Sinh viên");
    }

    private static Docx header() {
        return new Docx().center("TRƯỜNG ĐẠI HỌC MỞ HÀ NỘI\nKHOA CÔNG NGHỆ THÔNG TIN")
                .center("CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM\nĐộc lập - Tự do - Hạnh phúc").p("");
    }

    private NguoiDung user(String id) { return users.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy người dùng.")); }
    private String name(String id) { return id == null ? "" : users.findById(id).map(u -> u.hoTen).orElse(id); }
    private static String blank(Object v) { return v == null || v.toString().isBlank() ? "........................................" : v.toString(); }
    private static String num(BigDecimal v) { return v == null ? "" : v.stripTrailingZeros().toPlainString().replace('.', ','); }

    /** Điểm thang 10 viết bằng chữ, đọc đúng các chữ số in ở ô bằng số (tối đa hai chữ số thập phân). */
    static String words(BigDecimal v) {
        if (v == null) return "";
        String[] digit = {"không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín", "mười"};
        String[] parts = v.setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().split("\\.");
        StringBuilder s = new StringBuilder(digit[Integer.parseInt(parts[0])]);
        if (parts.length > 1) {
            s.append(" phẩy");
            for (char c : parts[1].toCharArray()) s.append(' ').append(digit[c - '0']);
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private List<NguoiDung> team(TopicRules.Topic t) { return rules.memberIds(t.dt().maNhom).stream().map(this::user).toList(); }
    private Optional<DiemHocPhan> score(TopicRules.Topic t, NguoiDung sv) { return scores.findByMaDeTaiAndMaSv(t.dt().maDeTai, sv.maNd); }

    private record KetQua(NguoiDung sv, BigDecimal a22, String ketQua) {}

    /**
     * Người dự và kết quả của đúng một buổi bảo vệ, lấy từ kết quả đã lưu của buổi đó. Dữ liệu cũ chưa lưu theo buổi
     * thì tính lại từ phiếu chấm, vì bảng điểm chỉ giữ lần cuối.
     */
    private List<KetQua> results(TopicRules.Topic t, Board x) {
        long id = t.dt().maDeTai;
        List<KetQuaBuoi> saved = sessions.findByMaHdAndMaDeTai(x.h().maHd, id);
        if (!saved.isEmpty()) {
            return team(t).stream().flatMap(sv -> saved.stream().filter(k -> k.maSv.equals(sv.maNd))
                    .map(k -> new KetQua(sv, k.diemA22, k.ketQua.equals("DAT") ? "Đạt" : "Không đạt"))).toList();
        }
        List<Board> all = boards(id, "BAO_VE");
        boolean retake = all.stream().anyMatch(o -> o.h().caHop.isBefore(x.h().caHop));
        List<Board> later = all.stream().filter(o -> o.h().caHop.isAfter(x.h().caHop)).toList();
        List<KetQua> out = new ArrayList<>();
        for (NguoiDung sv : team(t)) {
            if (hoan.findByMaHdAndMaDeTai(x.h().maHd, id).stream().anyMatch(z -> z.maSv.equals(sv.maNd) && z.trangThai.equals("DA_DUYET"))) continue; // được hoãn nên không dự buổi này
            var s = score(t, sv);
            boolean absentLast = s.map(z -> z.vangBaoVe).orElse(false);
            List<BigDecimal> here = marks(x.h().maHd, id, sv.maNd);
            if (retake && here.isEmpty() && !absentLast) continue;
            boolean again = !later.isEmpty() && (absentLast || later.stream().anyMatch(o -> !marks(o.h().maHd, id, sv.maNd).isEmpty()));
            if (!again) {
                out.add(new KetQua(sv, s.map(z -> z.a22_55).orElse(null), s.map(z -> "DAT".equals(z.ketQuaBaoVe) ? "Đạt" : "Không đạt").orElse("")));
                continue;
            }
            BigDecimal a22 = BigDecimal.ZERO;
            if (!here.isEmpty()) {
                BigDecimal avg = TopicRules.round1(here.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(here.size()), 4, java.math.RoundingMode.HALF_UP));
                BigDecimal pb = reviews.findByMaDeTaiAndLoaiPhieu(id, "BM08_GVPB")
                        .flatMap(n -> reviewScores.findByMaNxAndMaSv(n.maNx, sv.maNd)).map(z -> z.diemPhanBien).orElse(avg);
                a22 = TopicRules.round1(pb.add(avg).divide(BigDecimal.valueOf(2), 4, java.math.RoundingMode.HALF_UP));
            }
            out.add(new KetQua(sv, a22, "Không đạt"));
        }
        return out;
    }

    private List<BigDecimal> marks(Long maHd, Long topic, String sv) {
        return seats.findByMaHd(maHd).stream().flatMap(m -> sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, m.maGv, topic, sv).stream())
                .map(p -> p.diemCaNhan).toList();
    }

    private Docx students(Docx d, TopicRules.Topic t) { return students(d, t, team(t)); }

    private Docx students(Docx d, TopicRules.Topic t, List<NguoiDung> people) {
        d.p("Tên đề tài: " + t.dt().tenDeTai);
        List<List<String>> rows = new ArrayList<>(List.of(List.of("TT", "Họ và tên", "Mã sinh viên", "Lớp")));
        int i = 1;
        for (NguoiDung sv : people) rows.add(List.of(String.valueOf(i++), sv.hoTen, sv.maNd, sv.lopHanhChinh == null ? "" : sv.lopHanhChinh));
        return d.table(rows).p("Giảng viên hướng dẫn: " + name(t.nhom().maGvhd));
    }

    private void info(Docx d, TopicRules.Topic t) {
        d.center("THÔNG TIN ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP ĐẠI HỌC");
        students(d, t).p("Ngành/Chuyên ngành: ........................................")
                .p("Mục tiêu: " + blank(t.dt().mucTieu)).p("Phạm vi: " + blank(t.dt().phamVi)).p("Công nghệ: " + blank(t.dt().congNghe))
                .p("Tóm tắt nội dung đề tài (200-400 từ):\n\n\n\n").p("Tóm tắt các kết quả (200-400 từ):\n\n\n\n")
                .p("Khả năng ứng dụng trong thực tiễn:\n\n").p("Hướng phát triển tiếp theo:\n\n")
                .right("Hà Nội, ngày ..... tháng ..... năm 20.....").signatures("Người hướng dẫn", "Sinh viên thực hiện");
    }

    private void logbook(Docx d, TopicRules.Topic t) {
        d.center("SỔ THEO DÕI TIẾN ĐỘ ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP");
        students(d, t).p("Ngày cấp sổ: " + (t.dt().soNgayCap == null ? "" : t.dt().soNgayCap.format(DAY)));
        List<List<String>> rows = new ArrayList<>(List.of(List.of("Mốc", "Ngày nộp", "Nhận xét của giảng viên", "GVHD xác nhận")));
        submissions.findAll().stream().filter(x -> x.maDeTai.equals(t.dt().maDeTai)).sorted(Comparator.comparing((NopSanPhamDot x) -> x.ngayNop))
                .forEach(x -> rows.add(List.of("TUAN_BM04".equals(x.mocTienDo) ? "Tuần " + x.tuanThu : x.mocTienDo,
                        x.ngayNop.format(DAY), x.nhanXetGvhd == null ? "" : x.nhanXetGvhd, Boolean.TRUE.equals(x.gvhdXacNhanGate) ? "Đã xác nhận" : "")));
        d.table(rows).p("Tiến độ bổ sung: " + blank(t.dt().tienDoBoSung)).p("Kết quả bộ môn kiểm tra: " + blank(t.dt().ketQuaBoMon))
                .signatures("Giảng viên hướng dẫn", "Giáo vụ Khoa");
    }

    private List<ThanhVienHoiDong> boardMembers(HoiDong h) {
        return seats.findByMaHd(h.maHd).stream().sorted(Comparator.comparing(s -> SEAT_ORDER.indexOf(s.vaiTroHd))).toList();
    }

    private void progressMinutes(Docx d, TopicRules.Topic t, Board x, int round) {
        d.center("BIÊN BẢN\nĐÁNH GIÁ QUÁ TRÌNH ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP LẦN " + round)
                .p("Hội đồng: " + x.h().tenHd + "    Thời gian: " + x.h().caHop.format(TIME) + "    Phòng: " + blank(x.h().phongHoc));
        students(d, t).bold("Nội dung đánh giá, hỏi đáp").p(blank(x.b().noiDungHoiDap))
                .bold("Yêu cầu chỉnh sửa").p(blank(x.b().yeuCauChinhSua)).bold("Điểm đánh giá");
        List<List<String>> rows = new ArrayList<>(List.of(List.of("TT", "Họ tên sinh viên", "Điểm trung bình", "Bằng chữ")));
        int i = 1;
        for (NguoiDung sv : team(t)) {
            BigDecimal v = score(t, sv).map(s -> round == 1 ? s.a13_15 : s.a14_15).orElse(null);
            rows.add(List.of(String.valueOf(i++), sv.hoTen, num(v), words(v)));
        }
        d.table(rows).right("Hà Nội, ngày " + x.h().caHop.format(DAY)).signatures("Ủy viên", "Chủ tịch Hội đồng", "Ủy viên thư ký");
    }

    private void supervisorReview(Docx d, TopicRules.Topic t, NhanXet n) {
        d.center("NHẬN XÉT HƯỚNG DẪN ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP ĐẠI HỌC");
        students(d, t).bold("Nội dung nhận xét").p(n.noiDungNhanXet)
                .bold("Kết luận: " + (n.ketLuanChoBaoVe ? "ĐỒNG Ý" : "KHÔNG ĐỒNG Ý") + " cho sinh viên bảo vệ.")
                .bold("Điểm đánh giá cho từng sinh viên");
        List<List<String>> rows = new ArrayList<>(List.of(List.of("Sinh viên", "A11 – Tuân thủ kế hoạch (5%)", "Bằng chữ", "A12 – Điểm người hướng dẫn (10%)", "Bằng chữ")));
        for (NguoiDung sv : team(t)) {
            var s = score(t, sv);
            BigDecimal a11 = s.map(z -> z.a11_5).orElse(null), a12 = s.map(z -> z.a12_10).orElse(null);
            rows.add(List.of(sv.hoTen, num(a11), words(a11), num(a12), words(a12)));
        }
        NguoiDung gv = user(n.maGv);
        d.table(rows).p("Người hướng dẫn: " + gv.hoTen + "    Học vị: " + blank(gv.hocVi))
                .right("Hà Nội, ngày ..... tháng ..... năm 20.....").signatures("", "Người hướng dẫn");
    }

    private void reviewerReview(Docx d, TopicRules.Topic t, NhanXet n) {
        NguoiDung gv = user(n.maGv);
        d.center("PHIẾU NHẬN XÉT KHÓA LUẬN TỐT NGHIỆP\n(Dùng cho người phản biện)").bold("I. Thông tin chung")
                .p("Người phản biện: " + gv.hoTen + "    Học vị: " + blank(gv.hocVi));
        students(d, t).bold("II. Nhận xét về khóa luận").p(n.noiDungNhanXet)
                .bold("III. Câu hỏi sinh viên phải trả lời trước Hội đồng");
        int i = 1;
        for (String q : n.cauHoiPhanBien == null ? List.<String>of() : n.cauHoiPhanBien) d.p(i++ + ". " + q);
        d.bold("IV. Điểm phản biện");
        List<List<String>> rows = new ArrayList<>(List.of(List.of("Họ và tên", "Điểm bằng số", "Điểm bằng chữ")));
        for (NguoiDung sv : team(t)) {
            BigDecimal v = reviewScores.findByMaNxAndMaSv(n.maNx, sv.maNd).map(x -> x.diemPhanBien).orElse(null);
            rows.add(List.of(sv.hoTen, num(v), words(v)));
        }
        d.table(rows).bold("V. Đánh giá chung: " + (n.ketLuanChoBaoVe ? "Được bảo vệ" : "Không được bảo vệ"))
                .signatures("", "Người phản biện");
    }

    private void checklist(Docx d, TopicRules.Topic t, HoSoBaoVe h) {
        d.center("BỘ HỒ SƠ ĐĂNG KÝ BẢO VỆ ĐỒ ÁN/KHÓA LUẬN");
        students(d, t);
        List<List<String>> rows = new ArrayList<>(List.of(List.of("Thành phần hồ sơ", "Tình trạng")));
        String[][] items = {{"Phiếu thông tin đề tài", h.bm02Url}, {"Báo cáo toàn văn", h.baoCaoUrl},
                {"Bản tóm tắt", h.tomTatUrl}, {"Slide", h.slideUrl}, {"Mã nguồn", h.sourceCodeUrl}};
        for (String[] x : items) rows.add(List.of(x[0], x[1] == null || x[1].isBlank() ? "Chưa nộp" : "Đã nộp trên hệ thống"));
        rows.add(List.of("Phiếu nhận xét của giảng viên hướng dẫn", reviews.findByMaDeTaiAndLoaiPhieu(h.maDeTai, "BM07_GVHD").isPresent() ? "Có trên hệ thống" : "Chưa có"));
        for (String paper : List.of("Biên lai học phí", "Sổ theo dõi tiến độ", "03 quyển tóm tắt A5", "02 quyển báo cáo bìa mềm có chữ ký GVHD")) {
            rows.add(List.of(paper + " (bản giấy)", "☐"));
        }
        d.table(rows).p("Giáo vụ Khoa: " + (h.duDieuKienHoSo ? "Hồ sơ đủ." : "Chưa xác nhận.")).signatures("Sinh viên", "Giáo vụ Khoa");
    }

    private void memberSheets(Docx d, TopicRules.Topic t, Board x) {
        boolean first = true;
        for (ThanhVienHoiDong m : boardMembers(x.h())) {
            NguoiDung gv = user(m.maGv);
            for (NguoiDung sv : team(t)) {
                var sheet = sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(x.h().maHd, m.maGv, t.dt().maDeTai, sv.maNd);
                if (sheet.isEmpty()) continue;
                if (!first) d.pageBreak();
                first = false;
                d.center("PHIẾU ĐÁNH GIÁ KHÓA LUẬN TỐT NGHIỆP\n(Dùng cho các thành viên Hội đồng)")
                        .p("Thành viên Hội đồng: " + gv.hoTen + "    Học vị: " + blank(gv.hocVi))
                        .p("Trách nhiệm trong Hội đồng: " + SEAT.get(m.vaiTroHd))
                        .p("Sinh viên: " + sv.hoTen + "    Mã sinh viên: " + sv.maNd + "    Lớp: " + blank(sv.lopHanhChinh))
                        .p("Tên đề tài: " + t.dt().tenDeTai).p("Người hướng dẫn: " + name(t.nhom().maGvhd))
                        .p("Điểm kết luận bằng số: " + num(sheet.get().diemCaNhan)).p("Bằng chữ: " + words(sheet.get().diemCaNhan))
                        .p("Nhận xét: " + blank(sheet.get().nhanXetRieng)).signatures("", "Thành viên Hội đồng");
            }
        }
        if (first) d.p("Chưa có phiếu chấm của thành viên nào.");
    }

    private void summary(Docx d, TopicRules.Topic t, Board x) {
        boolean first = true;
        for (KetQua k : results(t, x)) {
            NguoiDung sv = k.sv();
            if (!first) d.pageBreak();
            first = false;
            BigDecimal v = k.a22();
            d.center("PHIẾU TỔNG HỢP ĐIỂM\nĐÁNH GIÁ KHÓA LUẬN TỐT NGHIỆP")
                    .p("Sinh viên: " + sv.hoTen + "    Mã sinh viên: " + sv.maNd + "    Lớp: " + blank(sv.lopHanhChinh))
                    .p("Tên đề tài: " + t.dt().tenDeTai).p("Người hướng dẫn: " + name(t.nhom().maGvhd))
                    .p("Điểm kết luận của Hội đồng bằng số: " + num(v)).p("Bằng chữ: " + words(v))
                    .signatures("", "Thư ký Hội đồng");
        }
    }

    private void defenseMinutes(Docx d, TopicRules.Topic t, Board x) {
        List<ThanhVienHoiDong> list = boardMembers(x.h());
        d.center("BIÊN BẢN HỌP HỘI ĐỒNG\nĐÁNH GIÁ KHÓA LUẬN TỐT NGHIỆP")
                .p("Thời gian: " + x.h().caHop.format(TIME)).p("Địa điểm: " + blank(x.h().phongHoc))
                .p("Thành viên Hội đồng (Tổng số: " + list.size() + ", có mặt: ....., vắng mặt: .....):");
        int i = 1;
        for (ThanhVienHoiDong m : list) d.p(i++ + ". " + name(m.maGv) + " – " + SEAT.get(m.vaiTroHd));
        List<KetQua> kq = results(t, x);
        students(d, t, kq.stream().map(KetQua::sv).toList()).bold("I. Nhận xét, đánh giá").p(blank(x.b().noiDungHoiDap))
                .bold("II. Kiến nghị").p(blank(x.b().yeuCauChinhSua)).bold("III. Kết luận của Hội đồng");
        List<List<String>> rows = new ArrayList<>(List.of(List.of("Sinh viên", "Điểm bằng số", "Bằng chữ", "Kết quả")));
        for (KetQua k : kq) rows.add(List.of(k.sv().hoTen, num(k.a22()), words(k.a22()), k.ketQua()));
        d.table(rows).p("Buổi chấm kết thúc hồi ..... cùng ngày, biên bản đã được đọc lại cho mọi người có mặt cùng nghe.")
                .signatures("Thư ký", "Chủ tịch");
    }

    private void correction(Docx d, TopicRules.Topic t, XacNhanChinhSua x) {
        d.center("GIẤY XÁC NHẬN CHỈNH SỬA ĐỒ ÁN/KHÓA LUẬN TỐT NGHIỆP\n(Theo yêu cầu của Hội đồng chấm bảo vệ)").bold("Thông tin chung");
        students(d, t).bold("Nội dung đã chỉnh sửa theo yêu cầu trong Biên bản bảo vệ").p(x.noiDungDaSua)
                .p("Xác nhận của Giảng viên hướng dẫn: " + (x.xacNhanGvhd ? "đã xác nhận trên hệ thống" : "........................................"))
                .right("Hà Nội, ngày " + LocalDate.now().format(DAY))
                .signatures("Giảng viên hướng dẫn", "TM Hội đồng (Thư ký)", "Sinh viên")
                .p("Lưu ý: Giấy xác nhận này cùng bản sao Biên bản Hội đồng bảo vệ đóng vào cuối quyển báo cáo trước khi nộp.");
    }
}
