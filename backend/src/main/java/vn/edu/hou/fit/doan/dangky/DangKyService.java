package vn.edu.hou.fit.doan.dangky;

import vn.edu.hou.fit.doan.tracuu.ReminderService;
import vn.edu.hou.fit.doan.tracuu.SimilarityService;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Phân hệ 2.0 Quản lý đăng ký đề tài: rà soát (2.4), đơn xét riêng (2.5–2.6), định mức (2.7, 2.15), lập nhóm (2.8), phân công GVHD (2.9), đề cương và phê duyệt đề tài (2.11–2.14), duyệt danh sách (2.16). */
@Service
@Transactional
public class DangKyService {
    private static final int TOI_DA_MOT_NAM = 10;

    private final DotDoAnRepo cohorts;
    private final NhanXetRepo reviews;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final HoiDongRepo councils;
    private final DonBm01Repo petitions;
    private final DonHoanBaoVeRepo hoan;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final YeuCauDoiDeTaiRepo renames;
    private final vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final NguyenVongRepo wishes;
    private final BoMonRepo departments;
    private final NguoiDungRepo users;
    private final DeTaiRepo topics;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final SimilarityService similarity;
    private final TopicRules rules;
    private final ReminderService mail;
    private final AuditService audit;
    private final Me me;

    public DangKyService(DonBm01Repo petitions, NhomSvRepo groups, ThanhVienNhomRepo members, NguyenVongRepo wishes,
                         BoMonRepo departments, NguoiDungRepo users, DeTaiRepo topics, LichSuTaiLieuRepo history,
                         DiemHocPhanRepo scores, SimilarityService similarity,
                         TopicRules rules, AuditService audit, Me me, DotDoAnRepo cohorts, NhanXetRepo reviews,
                         PhanBoDeTaiRepo slots, ThanhVienHoiDongRepo seats, HoiDongRepo councils, ReminderService mail,
                         DonHoanBaoVeRepo hoan, PhieuChamHoiDongRepo sheets, BienBanHoiDongRepo minutes,
                         YeuCauDoiDeTaiRepo renames, vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong) {
        this.renames = renames;
        this.hoiDong = hoiDong;
        this.hoan = hoan;
        this.sheets = sheets;
        this.minutes = minutes;
        this.mail = mail;
        this.cohorts = cohorts;
        this.reviews = reviews;
        this.slots = slots;
        this.seats = seats;
        this.councils = councils;
        this.petitions = petitions;
        this.groups = groups;
        this.members = members;
        this.wishes = wishes;
        this.departments = departments;
        this.users = users;
        this.topics = topics;
        this.history = history;
        this.scores = scores;
        this.similarity = similarity;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    // ---------- QT-01 ----------
    public Res submitBm01(Body in) {
        me.require("SV");
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng nhập lý do nộp đơn đặc cách.");
        DotDoAn dot = rules.currentCohort();
        String maDot = dot.maDot;
        if (dot.hanNopDonBm01 != null && java.time.LocalDate.now().isAfter(dot.hanNopDonBm01)) throw ApiException.xungDot("Đã quá hạn nộp đơn xét riêng.");
        NguoiDung sv = users.findById(me.id()).orElseThrow();
        if (maDot.equals(sv.dkMaDot) && List.of("DU_DK", "DA_DUYET").contains(String.valueOf(sv.dkTrangThai))) {
            throw ApiException.xungDot("Bạn đã đủ điều kiện nên không cần nộp đơn xét riêng.");
        }
        if (maDot.equals(sv.dkMaDot) && THOI_LAM.equals(sv.dkTrangThai)) throw ApiException.xungDot("Giáo vụ Khoa đã ghi nhận bạn thôi làm đồ án trong đợt này.");
        hoiDong.chanChoLan2(sv.maNd, sv.hoTen, maDot);
        DonBm01 d = petitions.findByMaDotAndMaSv(maDot, me.id()).orElseGet(DonBm01::new);
        if (d.maBm01 != null && !DA_KHEP.equals(d.trangThai)) throw ApiException.xungDot("Bạn đã nộp đơn xét riêng trong đợt này rồi.");
        d.maDot = maDot;
        d.maSv = me.id();
        d.maGvhdDuKien = in.orNull("ma_gvhd_du_kien");
        d.lyDo = reason;
        d.trangThai = "CHO_DUYET"; // giảng viên dự kiến chỉ để Khoa tham khảo, không phải một bước duyệt
        petitions.save(d);
        audit.log("NOP_DON_BM01", "don_bm01", d.maBm01, null, Map.of("ma_sv", me.id()));
        return Res.ok(Map.of("ma_bm01", d.maBm01), "Đã nộp đơn xét riêng.");
    }

    /** Đơn khép lại vì không cần xét nữa (đã được duyệt theo danh sách, hoặc thôi làm). Sau này cần thì sinh viên nộp lại được. */
    static final String DA_KHEP = "DA_KHEP";

    private void khepDonXetRieng(String maDot, String sv) {
        petitions.findByMaDotAndMaSv(maDot, sv).filter(d -> List.of("CHO_DUYET", "CHO_GV").contains(d.trangThai)).ifPresent(d -> {
            d.trangThai = DA_KHEP;
            // thôi làm thì đã có thư riêng
            if (!users.findById(sv).map(u -> THOI_LAM.equals(u.dkTrangThai)).orElse(false)) audit.log("KHEP_DON_XET_RIENG", "don_bm01", d.maBm01, null, Map.of("ma_sv", sv));
        });
    }

    public Res decideBm01(long id, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc từ chối.");
        DonBm01 d = petitions.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đơn xét riêng."));
        if (!List.of("CHO_DUYET", "CHO_GV").contains(d.trangThai)) { // CHO_GV: đơn cũ còn chờ giảng viên
            throw ApiException.xungDot("Đơn này đã được xử lý.");
        }
        if (ok) hoiDong.chanChoLan2(d.maSv, users.findById(d.maSv).orElseThrow().hoTen, d.maDot);
        String lyDo = ok ? "" : in.lyDoTraLai("sinh viên biết vì sao đơn bị từ chối");
        String old = d.trangThai;
        d.trangThai = ok ? "DA_DUYET" : "TU_CHOI";
        audit.log(ok ? "DUYET_BM01" : "TU_CHOI_BM01", "don_bm01", id,
                Map.of("trang_thai", old), ok ? Map.of("trang_thai", d.trangThai) : Map.of("trang_thai", d.trangThai, "ly_do", lyDo));
        return Res.ok(Map.of("trang_thai", d.trangThai), "Đã cập nhật trạng thái đơn xét riêng.");
    }

    // ---------- QT-02 ----------
    /** Giáo vụ Khoa lập một nhóm: chọn thành viên, nhóm trưởng, nguyện vọng giảng viên. */
    public Res createGroup(Body in) {
        me.require("GVU");
        DotDoAn dot = rules.currentCohort();
        Set<String> ids = new LinkedHashSet<>();
        in.list("members").stream().map(Body::text).filter(s -> !s.isEmpty()).forEach(ids::add);
        String leader = in.str("ma_truong_nhom");
        if (leader.isEmpty()) throw ApiException.sai("Vui lòng chọn nhóm trưởng.");
        if (!ids.contains(leader)) throw ApiException.sai("Nhóm trưởng phải là một thành viên của nhóm.");
        String gv = in.orNull("nv1");
        if (gv != null && !rules.hasRole(gv, "GV")) throw ApiException.sai("Tài khoản được chọn không phải giảng viên.");
        List<NguoiDung> list = new ArrayList<>();
        for (String id : ids) {
            NguoiDung sv = users.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên " + id + "."));
            if (!rules.hasRole(id, "SV")) throw ApiException.sai("Danh sách thành viên có tài khoản không phải sinh viên.");
            hoiDong.chanChoLan2(id, sv.hoTen, dot.maDot);
            if (!duocLamDoAn(dot.maDot, sv)) {
                throw ApiException.xungDot("Sinh viên " + sv.hoTen + " chưa có trong danh sách đủ điều kiện được Ban Chủ nhiệm Khoa duyệt.");
            }
            if (members.findByMaDotAndMaSv(dot.maDot, id).isPresent()) {
                throw ApiException.xungDot("Sinh viên " + sv.hoTen + " đã thuộc một nhóm khác trong đợt này.");
            }
            list.add(sv);
        }
        String conflict = GhepNhom.khongHopLe(list, gioiHan(dot, "min_group_members", 3), gioiHan(dot, "max_group_members", 5));
        if (conflict != null) throw ApiException.sai("Chưa lập được nhóm: " + conflict + ".");
        Long id = saveGroup(dot, in.str("ten_nhom"), in.strOr("ma_bo_mon", "CNPM"), list, leader, gv);
        return Res.ok(Map.of("ma_nhom", id), "Đã lập nhóm sinh viên.");
    }

    /**
     * Lập nhóm hàng loạt theo mã nhóm sinh viên đã khai trên form. Gửi xem_truoc thì chỉ trả về các nhóm dự kiến, không ghi gì.
     * Có chon (khóa các nhóm Giáo vụ đã xem) thì lập đúng các nhóm đó; không có thì chỉ lập nhóm khớp hoàn toàn.
     */
    public Res createGroupsFromForm(Body in) {
        me.require("GVU");
        DotDoAn dot = rules.currentCohort();
        List<NguoiDung> cho = new ArrayList<>();
        Map<NguoiDung, String> khac = new LinkedHashMap<>();
        int noCode = 0;
        Set<String> daCoNhom = members.findByMaDot(dot.maDot).stream().map(m -> m.maSv).collect(Collectors.toSet());
        for (NguoiDung u : users.findByDkMaDotOrderByMaNdAsc(dot.maDot)) {
            boolean coNhom = daCoNhom.contains(u.maNd), choLan2 = hoiDong.dotChoLan2(u.maNd, dot.maDot) != null, duoc = !choLan2 && duocLamDoAn(dot.maDot, u);
            if (duoc && !coNhom && u.dkMaNhom == null) noCode++;
            else if (duoc && !coNhom) cho.add(u);
            else if (u.dkMaNhom != null) khac.put(u, coNhom ? "đã có nhóm" : THOI_LAM.equals(u.dkTrangThai) ? "đã thôi làm đồ án" : choLan2 ? "đang chờ bảo vệ lần 2 ở đợt trước" : "chưa được Ban Chủ nhiệm Khoa duyệt");
        }
        List<GhepNhom.Nhom> duKien = GhepNhom.xep(cho, khac, gioiHan(dot, "min_group_members", 3), gioiHan(dot, "max_group_members", 5));
        if (Boolean.TRUE.equals(in.bool("xem_truoc"))) return Res.ok(Map.of("nhom", duKien.stream().map(this::xemTruoc).toList(), "chua_co_nhom", noCode), "Các nhóm dự kiến.");

        List<BoMon> depts = departments.findAll();
        String fallback = in.str("ma_bo_mon");
        if (depts.stream().noneMatch(b -> b.maBoMon.equals(fallback))) throw ApiException.sai("Vui lòng chọn bộ môn.");
        if (duKien.isEmpty() && noCode == 0) throw ApiException.xungDot("Không còn sinh viên đủ điều kiện nào chưa có nhóm.");
        Set<String> chon = (in.has("chon") ? in.list("chon").stream().map(Body::text)
                : duKien.stream().filter(n -> n.ketQua == GhepNhom.KetQua.KHOP).map(GhepNhom.Nhom::khoa)).collect(Collectors.toSet());
        if (in.has("chon")) {
            if (chon.isEmpty()) throw ApiException.sai("Vui lòng chọn ít nhất một nhóm để lập.");
            List<String> con = duKien.stream().filter(n -> n.ketQua != GhepNhom.KetQua.CHUA_DUOC).map(GhepNhom.Nhom::khoa).toList();
            if (!con.containsAll(chon)) throw ApiException.xungDot("Danh sách sinh viên vừa thay đổi so với lúc bạn xem. Hãy mở lại để xem danh sách nhóm mới.");
        }
        List<NguoiDung> lecturers = users.findAll().stream().filter(u -> rules.hasRole(u.maNd, "GV")).toList();
        List<String> problems = new ArrayList<>(), notes = new ArrayList<>();
        int created = 0, conLai = noCode + cho.size();
        for (GhepNhom.Nhom n : duKien) {
            if (!chon.contains(n.khoa())) {
                if (!n.lyDo.isEmpty()) problems.add("Mã nhóm " + n.ma + ": " + String.join("; ", n.lyDo) + ".");
                continue;
            }
            String wish = n.giangVien();
            NguoiDung gv = timGiangVien(lecturers, wish);
            if (wish != null && gv == null) notes.add("Mã nhóm " + n.ma + ": không khớp được giảng viên \"" + wish + "\", chưa ghi nguyện vọng.");
            String dept = gv != null && gv.maBoMon != null ? gv.maBoMon : boMonTheoNganh(depts, n.sv.get(0).chuyenNganh, fallback);
            saveGroup(dot, FormDangKy.cacMaSv(n.ma).isEmpty() ? n.ma : "", dept, n.sv, n.sv.get(0).maNd, gv == null ? null : gv.maNd);
            created++;
            conLai -= n.sv.size();
        }
        int chuaLap = duKien.size() - created;
        String message = "Đã lập " + created + " nhóm theo mã nhóm trên form"
                + (chuaLap == 0 ? "" : ", " + chuaLap + " mã nhóm chưa lập")
                + (conLai == 0 ? "." : ". Còn " + conLai + " sinh viên chưa có nhóm.");
        return Res.ok(Map.of("created", created, "chua_co_nhom", conLai, "errors", problems, "warnings", notes), message);
    }

    private Map<String, Object> xemTruoc(GhepNhom.Nhom n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("khoa", n.khoa());
        m.put("ma_nhom", n.ma);
        m.put("ket_qua", n.ketQua.name());
        m.put("ly_do", n.lyDo);
        m.put("ghi_chu", n.ghiChu);
        m.put("giang_vien", n.giangVien());
        // tên đề tài gõ hoa thường, xuống dòng khác nhau vẫn là một
        Map<String, String> deTai = new LinkedHashMap<>();
        for (NguoiDung u : n.sv) if (u.dkTenDeTai != null) deTai.putIfAbsent(FormDangKy.khoaNhom(u.dkTenDeTai), u.dkTenDeTai.replaceAll("\\s+", " ").trim());
        m.put("de_tai", deTai.values());
        m.put("thanh_vien", n.sv.stream().map(u -> Map.of("ma_sv", u.maNd, "ho_ten", u.hoTen, "lop", u.lopHanhChinh == null ? "" : u.lopHanhChinh)).toList());
        return m;
    }

    /** Đổi nhóm trưởng (form không khai ai là nhóm trưởng nên lập hàng loạt lấy người đầu danh sách). */
    public Res changeLeader(long maNhom, Body in) {
        me.require("GVU");
        String sv = in.str("ma_sv");
        List<ThanhVienNhom> list = members.findByMaNhom(maNhom);
        if (list.stream().noneMatch(m -> m.maSv.equals(sv))) throw ApiException.sai("Nhóm trưởng phải là một thành viên của nhóm.");
        list.forEach(m -> m.laTruongNhom = m.maSv.equals(sv));
        audit.log("DOI_NHOM_TRUONG", "nhom_sv", maNhom, null, Map.of("ma_sv", sv));
        return Res.ok("Đã đổi nhóm trưởng.");
    }

    private boolean duocLamDoAn(String maDot, NguoiDung sv) {
        if (maDot.equals(sv.dkMaDot) && THOI_LAM.equals(sv.dkTrangThai)) return false;
        return maDot.equals(sv.dkMaDot) && "DA_DUYET".equals(sv.dkTrangThai)
                || petitions.existsByMaDotAndMaSvAndTrangThai(maDot, sv.maNd, "DA_DUYET");
    }

    private static int gioiHan(DotDoAn dot, String key, int def) {
        return dot.cauHinhTrongSoJson != null && dot.cauHinhTrongSoJson.get(key) instanceof Number n ? n.intValue() : def;
    }

    /** Khớp theo tên, bỏ học hàm, học vị. Trùng tên thì không đoán. */
    private static NguoiDung timGiangVien(List<NguoiDung> lecturers, String name) {
        if (name == null) return null;
        List<NguoiDung> hit = lecturers.stream().filter(u -> FormDangKy.tenNguoi(u.hoTen).equals(FormDangKy.tenNguoi(name))).toList();
        return hit.size() == 1 ? hit.get(0) : null;
    }

    /** Bộ môn có tên chung nhiều từ nhất với chuyên ngành; không có từ nào chung thì dùng bộ môn Giáo vụ chọn. */
    private static String boMonTheoNganh(List<BoMon> depts, String major, String fallback) {
        Set<String> words = tuRieng(major);
        String best = fallback;
        int most = 0;
        for (BoMon b : depts) {
            Set<String> common = tuRieng(b.tenBoMon);
            common.retainAll(words);
            if (common.size() > most) { most = common.size(); best = b.maBoMon; }
        }
        return best;
    }

    private static Set<String> tuRieng(String s) {
        Set<String> out = new HashSet<>(List.of(FormDangKy.khongDau(s).split("[^a-z0-9]+")));
        out.removeAll(List.of("", "cong", "nghe", "thong", "tin", "he", "va"));
        return out;
    }

    private Long saveGroup(DotDoAn dot, String name, String dept, List<NguoiDung> list, String leader, String gv) {
        NhomSv g = new NhomSv();
        g.maDot = dot.maDot;
        g.maBoMon = dept;
        g.tenNhom = tenChuaDung(dot.maDot, name);
        g.trangThaiNhom = "CHO_PHAN_CONG";
        groups.saveAndFlush(g);
        for (NguoiDung sv : list) {
            ThanhVienNhom m = new ThanhVienNhom();
            m.maNhom = g.maNhom;
            m.maDot = dot.maDot;
            m.maSv = sv.maNd;
            m.laTruongNhom = sv.maNd.equals(leader);
            members.save(m);
        }
        if (gv != null) addWish(g.maNhom, gv, 1);
        audit.log("LAP_NHOM_SV", "nhom_sv", g.maNhom, null, Map.of("ten_nhom", g.tenNhom, "members", list.stream().map(u -> u.maNd).toList()));
        return g.maNhom;
    }

    /** Trong một đợt không có hai nhóm cùng tên: nhóm sau thêm (2), (3); không đặt tên thì đánh số tiếp theo còn trống. */
    private String tenChuaDung(String maDot, String name) {
        Set<String> co = new HashSet<>();
        groups.findByMaDotOrderByMaNhomDesc(maDot).forEach(g -> { if (g.tenNhom != null) co.add(FormDangKy.khongDau(g.tenNhom)); });
        String goc = name.length() > 74 ? name.substring(0, 74) : name, ten = goc;
        for (int i = goc.isEmpty() ? co.size() + 1 : 2; ten.isEmpty() || co.contains(FormDangKy.khongDau(ten)); i++) ten = goc.isEmpty() ? "Nhóm " + i : goc + " (" + i + ")";
        return ten;
    }

    private void addWish(Long group, String lecturer, int order) {
        NguyenVong w = new NguyenVong();
        w.maNhom = group;
        w.maGv = lecturer;
        w.thuTuUuTien = order;
        wishes.save(w);
    }

    /** Định mức đang chờ Khoa duyệt khi số bộ môn đề xuất khác số đang áp dụng. */
    private static boolean quotaPending(BoMon b) { return !b.dinhMucDeXuat.equals(b.dinhMucDuyet); }

    /** Trưởng bộ môn đề xuất {ma_bo_mon, value} (2.7); Ban Chủ nhiệm Khoa duyệt hoặc trả lại {ma_bo_mon, approve} (2.15). */
    public Res updateQuota(Body in) {
        me.require("TBM", "BCN");
        BoMon b = departments.findById(in.str("ma_bo_mon")).orElseThrow(() -> ApiException.khongThay("Không tìm thấy bộ môn."));
        return me.is("TBM") ? proposeQuota(b, in) : decideQuota(b, in);
    }

    private Res proposeQuota(BoMon b, Body in) {
        int value = in.intOr("value", 3);
        if (value < 2 || value > 3) throw ApiException.sai("Định mức hướng dẫn phải từ 2 đến 3 nhóm mỗi giảng viên.");
        String dept = users.findById(me.id()).orElseThrow().maBoMon;
        if (dept != null && !dept.equals(b.maBoMon)) throw ApiException.cam("Bạn chỉ đề xuất định mức cho bộ môn của mình.");
        audit.log("DE_XUAT_DINH_MUC_UC09C", "bo_mon", b.maBoMon, Map.of("dinh_muc_de_xuat", b.dinhMucDeXuat), Map.of("dinh_muc_de_xuat", value));
        b.dinhMucDeXuat = value;
        return Res.ok(quotaPending(b) ? "Đã gửi đề xuất định mức, chờ Ban Chủ nhiệm Khoa duyệt."
                : "Định mức đề xuất bằng định mức đang áp dụng nên không cần duyệt.");
    }

    private Res decideQuota(BoMon b, Body in) {
        boolean ok = in.requireBool("approve", "Thiếu quyết định duyệt hoặc trả lại.");
        if (!quotaPending(b)) throw ApiException.xungDot("Bộ môn không có đề xuất định mức đang chờ duyệt.");
        if (ok) {
            audit.log("DUYET_DINH_MUC", "bo_mon", b.maBoMon, Map.of("dinh_muc_duyet", b.dinhMucDuyet), Map.of("dinh_muc_duyet", b.dinhMucDeXuat));
            b.dinhMucDuyet = b.dinhMucDeXuat;
            return Res.ok("Đã duyệt định mức hướng dẫn.");
        }
        String lyDo = in.lyDoTraLai("Trưởng bộ môn đề xuất lại");
        audit.log("KHONG_DUYET_DINH_MUC", "bo_mon", b.maBoMon, Map.of("dinh_muc_de_xuat", b.dinhMucDeXuat), Map.of("ly_do", lyDo));
        b.dinhMucDeXuat = b.dinhMucDuyet;
        return Res.ok("Đã trả lại để Trưởng bộ môn đề xuất lại định mức.");
    }

    /** Trưởng bộ môn phân công; phân công chỉ có hiệu lực khi Ban Chủ nhiệm Khoa duyệt. */
    public Res assignGvhd(long maNhom, Body in) {
        me.require("TBM");
        String gv = in.str("ma_gvhd");
        if (gv.isEmpty()) throw ApiException.sai("Vui lòng chọn giảng viên hướng dẫn.");
        NhomSv g = groups.findById(maNhom).orElseThrow(() -> ApiException.khongThay("Không tìm thấy nhóm sinh viên."));
        String dept = users.findById(me.id()).orElseThrow().maBoMon;
        if (dept != null && !dept.equals(g.maBoMon)) throw ApiException.cam("Bạn chỉ phân công cho nhóm thuộc bộ môn của mình.");
        if (gv.equals(g.maGvhd)) throw ApiException.xungDot("Giảng viên này đang là người hướng dẫn của nhóm.");
        kiemTraGvhd(g, gv, in.str("ly_do"));
        g.maGvhdDeXuat = gv;
        audit.log("TBM_PHAN_CONG_GVHD", "nhom_sv", maNhom, Collections.singletonMap("ma_gvhd", g.maGvhd),
                Map.of("ma_gvhd_de_xuat", gv, "ly_do", in.str("ly_do")));
        return Res.ok("Đã phân công, chờ Ban Chủ nhiệm Khoa duyệt.");
    }

    public Res decideGvhd(long maNhom, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định duyệt hoặc không duyệt.");
        NhomSv g = groups.findById(maNhom).orElseThrow(() -> ApiException.khongThay("Không tìm thấy nhóm sinh viên."));
        String gv = g.maGvhdDeXuat;
        if (gv == null) throw ApiException.xungDot("Nhóm này không có phân công nào đang chờ duyệt.");
        if (!ok) {
            String lyDo = in.lyDoTraLai("Trưởng bộ môn đề xuất lại");
            g.maGvhdDeXuat = null;
            audit.log("BCN_KHONG_DUYET_GVHD", "nhom_sv", maNhom, Map.of("ma_gvhd_de_xuat", gv), Map.of("ly_do", lyDo));
            return Res.ok("Đã trả lại để Trưởng bộ môn phân công lại.");
        }
        // Kiểm tra lại: định mức hoặc phản biện có thể đã đổi từ lúc Trưởng bộ môn phân công.
        kiemTraGvhd(g, gv, "Đã ghi khi phân công");
        String old = g.maGvhd;
        g.maGvhd = gv;
        g.maGvhdDeXuat = null;
        g.trangThaiNhom = "DA_PHAN_GVHD";
        wishes.findByMaNhom(maNhom).forEach(w -> w.trangThai = w.maGv.equals(gv) ? "DUOC_CHON" : "TU_CHOI");
        audit.log("PHAN_CONG_GVHD_UC09A", "nhom_sv", maNhom, Collections.singletonMap("ma_gvhd", old), Map.of("ma_gvhd", gv));
        groups.flush(); // dữ liệu ghi được rồi mới gửi thư
        return Res.ok("Đã duyệt phân công giảng viên hướng dẫn." + baoGiangVien(g, gv));
    }

    /** Khoa duyệt xong thì báo giảng viên qua email. Thư không gửi được thì quyết định duyệt vẫn giữ, chỉ nói rõ trong thông báo. */
    private String baoGiangVien(NhomSv g, String gv) {
        NguoiDung u = users.findById(gv).orElseThrow();
        if (!mail.configured()) return " Chưa cấu hình máy chủ thư nên chưa gửi được email báo giảng viên.";
        StringBuilder ds = new StringBuilder();
        for (ThanhVienNhom m : members.findByMaNhom(g.maNhom)) {
            NguoiDung sv = users.findById(m.maSv).orElseThrow();
            ds.append("\n- ").append(sv.hoTen).append(" (").append(sv.maNd).append(")");
            if (sv.lopHanhChinh != null) ds.append(", lớp ").append(sv.lopHanhChinh);
            if (Boolean.TRUE.equals(m.laTruongNhom)) ds.append(", nhóm trưởng");
            if (sv.email != null && !sv.email.isBlank()) ds.append(", email ").append(sv.email);
            if (sv.soDienThoai != null && !sv.soDienThoai.isBlank()) ds.append(", điện thoại ").append(sv.soDienThoai);
        }
        boolean ok = u.email != null && !u.email.isBlank() && mail.sendMails(List.of(new ReminderService.Thu(u.email, "[FITHOU] Phân công hướng dẫn: " + g.tenNhom,
                "Kính gửi thầy/cô " + u.hoTen + ",\n\nBan Chủ nhiệm Khoa đã duyệt phân công thầy/cô hướng dẫn nhóm sinh viên sau, đợt " + g.maDot + ".\n\nTên nhóm: " + g.tenNhom + "\nThành viên:" + ds
                        + "\n\nThầy/cô đăng nhập hệ thống để xem nhóm và duyệt đề cương khi nhóm nộp. Đây là thư tự động, không cần trả lời."))).get(0);
        return ok ? " Đã gửi email báo " + u.hoTen + "." : " Chưa gửi được email báo " + u.hoTen + ".";
    }

    private void kiemTraGvhd(NhomSv g, String gv, String lyDo) {
        DeTai dt = topics.findByMaNhom(g.maNhom).orElse(null);
        if (dt != null) {
            if (TopicRules.rank(dt) >= 5) throw ApiException.xungDot("Đề tài đã vào giai đoạn phản biện/bảo vệ, không thể đổi người hướng dẫn.");
            if (g.maGvhd != null && lyDo.isEmpty()) throw ApiException.sai("Đổi người hướng dẫn khi nhóm đã có đề tài cần ghi rõ lý do.");
            if (gv.equals(dt.maGvpb) || gv.equals(dt.maGvpbDeXuat)) {
                throw ApiException.xungDot("Giảng viên này đang được chỉ định phản biện đề tài của nhóm, không thể làm người hướng dẫn.");
            }
            if (reviews.findByMaDeTaiAndLoaiPhieu(dt.maDeTai, "BM07_GVHD").isPresent()) {
                throw ApiException.xungDot("Người hướng dẫn hiện tại đã lập phiếu nhận xét nên không đổi người hướng dẫn được nữa.");
            }
            for (PhanBoDeTai p : slots.findByMaDeTai(dt.maDeTai)) { // hội đồng còn phải chấm thì người hướng dẫn không được ngồi
                HoiDong h = councils.findById(p.maHd).orElseThrow();
                if (List.of("YEU_CAU_SUA", "DA_NHAP_BIEN_BAN", "DA_DOI_CHIEU_BAN_CUNG").contains(h.trangThai)) continue;
                if (seats.findByMaHd(h.maHd).stream().anyMatch(m -> m.maGv.equals(gv))) {
                    throw ApiException.xungDot("Giảng viên này đang ngồi hội đồng \"" + h.tenHd + "\" sắp chấm đề tài của nhóm, không thể làm người hướng dẫn.");
                }
            }
        }
        // Khóa dòng giảng viên để hai yêu cầu đồng thời không cùng vượt định mức.
        NguoiDung lecturer = users.khoaDong(gv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy giảng viên."));
        if (!rules.hasRole(gv, "GV")) throw ApiException.sai("Tài khoản được chọn không phải giảng viên.");
        int limit = lecturer.maBoMon == null ? 3 : departments.findById(lecturer.maBoMon).map(b -> b.dinhMucDuyet).orElse(3);
        long used = groups.demTrongDot(g.maDot, gv, g.maNhom);
        if (used >= limit) {
            throw ApiException.xungDot("Giảng viên " + lecturer.hoTen + " đã đạt định mức tối đa (" + used + "/" + limit + " nhóm trong đợt).");
        }
        String namHoc = cohorts.findById(g.maDot).orElseThrow().namHoc;
        long inYear = groups.demTrongNam(namHoc, gv, g.maNhom);
        if (inYear >= TOI_DA_MOT_NAM) {
            throw ApiException.xungDot("Giảng viên " + lecturer.hoTen + " đã hướng dẫn " + inYear + " nhóm trong năm học "
                    + namHoc + " (tối đa " + TOI_DA_MOT_NAM + ").");
        }
    }

    /** Rút hoặc gỡ thành viên khi đề cương chưa được duyệt. */
    public Res removeMember(long maNhom, Body in) {
        me.require("SV", "GVU", "BCN");
        String sv = me.is("SV") ? me.id() : in.str("ma_sv");
        ThanhVienNhom m = members.findByMaNhomAndMaSv(maNhom, sv)
                .orElseThrow(() -> ApiException.khongThay("Sinh viên này không thuộc nhóm."));
        DeTai dt = topics.findByMaNhom(maNhom).orElse(null);
        if (m.laTruongNhom) {
            if (members.findByMaNhom(maNhom).size() > 1) throw ApiException.xungDot("Không thể rút nhóm trưởng. Hãy nhờ Giáo vụ Khoa đổi nhóm trưởng trước.");
            if (dt != null) throw ApiException.xungDot("Nhóm đã đăng ký đề tài nên không giải thể được. Hãy nhờ Giáo vụ Khoa thêm thành viên cho đủ nhóm.");
            // Người cuối cùng: giải thể nhóm để sinh viên được ghép vào nhóm khác.
            giaiThe(m);
            return Res.ok("Nhóm không còn thành viên nên đã được giải thể. Giáo vụ Khoa xếp sinh viên này vào nhóm khác.");
        }
        if (dt != null && TopicRules.rank(dt) > 1) throw ApiException.xungDot("Đề cương đã được duyệt, không thể thay đổi thành viên nhóm.");
        if (dt != null && dt.trangThaiDeTai.equals("CHO_KHOA_DUYET")) {
            throw ApiException.xungDot("Đề cương của nhóm đã được chấm điểm. Chỉ đổi được thành viên khi Khoa trả lại đề tài cho nhóm sửa.");
        }
        if (dt != null) scores.findByMaDeTaiAndMaSv(dt.maDeTai, sv).ifPresent(scores::delete);
        members.delete(m);
        audit.log("RUT_KHOI_NHOM", "thanh_vien_nhom", maNhom + ":" + sv, null, null);
        return Res.ok(me.is("SV") ? "Bạn đã rút khỏi nhóm." : "Đã gỡ thành viên khỏi nhóm.");
    }

    private void giaiThe(ThanhVienNhom m) {
        NhomSv g = groups.findById(m.maNhom).orElseThrow();
        String ten = g.tenNhom;
        wishes.deleteAll(wishes.findByMaNhom(m.maNhom));
        wishes.flush();
        members.delete(m);
        members.flush();
        groups.delete(g);
        audit.log("GIAI_THE_NHOM", "nhom_sv", m.maNhom, Map.of("ten_nhom", ten, "ma_sv", m.maSv), null);
    }

    static final String THOI_LAM = "THOI_LAM";

    /**
     * Giáo vụ ghi nhận sinh viên thôi làm đồ án, kể cả khi đề tài đang thực hiện. Sinh viên ra khỏi nhóm và không được xếp nhóm nữa;
     * các bạn còn lại làm tiếp, không còn ai thì đề tài dừng. Điểm đã có của bạn đó được giữ trong nhật ký hệ thống.
     */
    public Res withdraw(String sv, Body in) {
        me.require("GVU");
        String lyDo = in.str("ly_do");
        if (lyDo.isEmpty()) throw ApiException.sai("Vui lòng ghi lý do sinh viên thôi làm đồ án.");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        // Sinh viên đã đăng ký đợt mới mà còn nhóm ở đợt trước: Giáo vụ chọn dòng của đợt nào thì thôi làm ở đợt đó.
        String maDotDk = u.dkMaDot != null ? u.dkMaDot : rules.currentCohort().maDot, maDot = in.str("ma_dot").isEmpty() ? maDotDk : in.str("ma_dot");
        boolean dotDangKy = maDot.equals(maDotDk);
        ThanhVienNhom m = members.findByMaDotAndMaSv(maDot, sv).orElse(null);
        if (!dotDangKy && m == null) throw ApiException.xungDot("Sinh viên này không còn trong nhóm nào ở đợt " + maDot + ".");
        if (dotDangKy && THOI_LAM.equals(u.dkTrangThai)) throw ApiException.xungDot("Sinh viên này đã được ghi nhận thôi làm đồ án.");
        if (m == null && u.dkTrangThai == null) throw ApiException.xungDot("Sinh viên này không có trong danh sách làm đồ án.");
        Long nhom = m == null ? null : m.maNhom;
        NhomSv cuaNhom = m == null ? null : groups.findById(nhom).orElseThrow();
        Map<String, Object> cu = new LinkedHashMap<>(), dung = new LinkedHashMap<>();
        cu.put("dk_trang_thai", String.valueOf(u.dkTrangThai));
        if (m != null) {
            DeTai dt = topics.findByMaNhom(nhom).orElse(null);
            boolean motMinh = members.findByMaNhom(nhom).size() == 1;
            if (TopicRules.rank(dt) >= 6) throw ApiException.xungDot("Đề tài của nhóm đã bảo vệ nên không ghi nhận thôi làm được nữa.");
            if (dt != null && slots.findByMaDeTai(dt.maDeTai).stream().anyMatch(p -> sheets.existsByMaHdAndMaDeTai(p.maHd, dt.maDeTai)
                    && minutes.findByMaHdAndMaDeTai(p.maHd, dt.maDeTai).isEmpty())) {
                throw ApiException.xungDot(dt.trangThaiDeTai.startsWith("DU_DK_BC") ? "Hội đồng đang chấm đề tài của nhóm. Hãy ghi nhận sau khi Thư ký lập xong biên bản."
                        : "Hội đồng bảo vệ đang chấm đề tài của nhóm nên không ghi nhận thôi làm được nữa. Sinh viên không bảo vệ thì Thư ký ghi vắng mặt trong biên bản.");
            }
            if (m.laTruongNhom && !motMinh) throw ApiException.xungDot("Bạn này là nhóm trưởng. Hãy đổi nhóm trưởng trước rồi ghi nhận.");
            if (motMinh && dt == null) giaiThe(m);
            else {
                if (dt != null) {
                    scores.findByMaDeTaiAndMaSv(dt.maDeTai, sv).ifPresent(d -> {
                        if (Boolean.TRUE.equals(d.daKhoaSoHocPhan)) throw ApiException.xungDot("Điểm của sinh viên này đã khóa sổ.");
                        cu.put("diem", java.util.Arrays.asList(d.a11_5, d.a12_10, d.a13_15, d.a14_15, d.a22_55, d.diemTongKet).toString());
                        scores.delete(d);
                    });
                    // đơn đang chờ của bạn này mà để lại thì hội đồng không nhập điểm được cho các bạn khác
                    hoan.findByMaDeTai(dt.maDeTai).stream().filter(x -> x.maSv.equals(sv) && x.trangThai.equals("CHO_DUYET")).forEach(x -> {
                        x.trangThai = "TU_CHOI";
                        x.lyDoTuChoi = "Sinh viên thôi làm đồ án";
                    });
                }
                members.delete(m);
                if (motMinh) dung = dungDeTai(cuaNhom, dt, cu);
            }
        }
        if (dotDangKy) {
            u.dkMaDot = maDot;
            u.dkTrangThai = THOI_LAM;
            u.dkGhiChu = lyDo;
            khepDonXetRieng(maDot, sv);
        }
        boolean conNhom = nhom != null && groups.existsById(nhom);
        boolean giaiThe = nhom != null && !conNhom;
        Map<String, Object> moi = new LinkedHashMap<>(Map.of("ma_sv", sv, "ho_ten", u.hoTen, "ly_do", lyDo));
        moi.putAll(dung);
        if (!dotDangKy) moi.put("dot_khac", maDot);
        if (giaiThe && cuaNhom.maGvhd != null) { // nhóm mất rồi thì thư báo giảng viên phải lấy từ đây
            moi.put("ma_gvhd", cuaNhom.maGvhd);
            moi.put("ten_nhom", cuaNhom.tenNhom);
        }
        audit.log("THOI_LAM_DO_AN", conNhom ? "nhom_sv" : "nguoi_dung", conNhom ? nhom : sv, cu, moi);
        int min = gioiHan(rules.currentCohort(), "min_group_members", 3), con = conNhom ? members.findByMaNhom(nhom).stream().filter(x -> !x.maSv.equals(sv)).toList().size() : min;
        String conDotKhac = String.join(", ", rules.nhomDotKhac(sv, maDot).stream().filter(g -> {
            DeTai t = rules.topicOf(g.maNhom);
            return t != null && TopicRules.rank(t) < 6 && scores.findByMaDeTaiAndMaSv(t.maDeTai, sv).map(d -> !Boolean.TRUE.equals(d.daKhoaSoHocPhan)).orElse(true);
        }).map(g -> g.maDot).toList());
        return Res.ok("Đã ghi nhận sinh viên " + u.hoTen + " thôi làm đồ án" + (dotDangKy ? "." : " ở đợt " + maDot + ".") + (giaiThe ? " Nhóm không còn ai nên đã giải thể." : !dung.isEmpty() ? " Nhóm không còn ai nên đề tài đã dừng." : con >= min ? ""
                : " Nhóm còn " + con + " thành viên" + (TopicRules.rank(topics.findByMaNhom(nhom).orElse(null)) > 1 ? "."
                : topics.findByMaNhom(nhom).filter(t -> t.trangThaiDeTai.equals("CHO_KHOA_DUYET")).isPresent() ? ", chưa đủ " + min + ". Đề tài đang chờ Khoa duyệt: Khoa trả lại đề tài thì mới thêm được người."
                : ", cần thêm người trước khi đề tài được duyệt."))
                + (conDotKhac.isEmpty() ? "" : " Sinh viên này vẫn còn trong nhóm ở đợt " + conDotKhac + "."));
    }

    /** Không còn ai làm: đề tài dừng, việc đang chờ của đề tài được khép lại; bài đã nộp và nhận xét vẫn giữ để tra cứu. */
    private Map<String, Object> dungDeTai(NhomSv g, DeTai dt, Map<String, Object> cu) {
        cu.put("trang_thai_de_tai", dt.trangThaiDeTai);
        Set<String> bao = new LinkedHashSet<>(hoiDong.rutDeTaiDung(dt.maDeTai));
        if (dt.maGvpb != null) bao.add(dt.maGvpb);
        dt.trangThaiDeTai = TopicRules.DA_DUNG;
        dt.maGvpbDeXuat = null;
        g.maGvhdDeXuat = null;
        renames.findByMaDeTaiIn(List.of(dt.maDeTai)).stream().filter(y -> List.of("CHO_GVHD", "CHO_KHOA").contains(y.trangThai)).forEach(y -> y.trangThai = "TU_CHOI");
        return Map.of("de_tai_dung", dt.tenDeTai, "bao_them", List.copyOf(bao));
    }

    /** Gỡ bớt thành viên có thể làm nhóm thiếu người; phải bổ sung đủ mới đi tiếp. */
    private void kiemTraDuNguoi(NhomSv g, String cachSua) {
        int min = gioiHan(rules.cohortOf(g), "min_group_members", 3), co = members.findByMaNhom(g.maNhom).size();
        if (co < min) throw ApiException.xungDot("Nhóm có " + co + " thành viên, chưa đủ tối thiểu " + min + ". " + cachSua);
    }

    private static final String NHO_THEM_NGUOI = "Hãy nhờ Giáo vụ Khoa thêm thành viên.";

    public Res addMember(long maNhom, Body in) {
        me.require("GVU", "TBM", "BCN");
        String sv = in.str("ma_sv");
        if (sv.isEmpty()) throw ApiException.sai("Vui lòng chọn sinh viên cần thêm.");
        NhomSv g = groups.findById(maNhom).orElseThrow(() -> ApiException.khongThay("Không tìm thấy nhóm sinh viên."));
        DeTai dt = topics.findByMaNhom(maNhom).orElse(null);
        if (TopicRules.rank(dt) >= 2) throw ApiException.xungDot("Đề tài của nhóm đã được phê duyệt, không thể thêm thành viên mới.");
        if (dt != null && dt.trangThaiDeTai.equals("CHO_KHOA_DUYET")) { // người vào sau sẽ không có điểm đề cương, không khóa sổ được
            throw ApiException.xungDot("Đề cương của nhóm đã được chấm điểm. Chỉ thêm được thành viên khi Khoa trả lại đề tài cho nhóm sửa.");
        }
        if (!rules.hasRole(sv, "SV")) throw ApiException.sai("Tài khoản được chọn không phải sinh viên.");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        hoiDong.chanChoLan2(sv, u.hoTen, g.maDot);
        if (!duocLamDoAn(g.maDot, u)) {
            throw ApiException.xungDot("Sinh viên " + u.hoTen + " chưa được duyệt đủ điều kiện tham gia đợt này.");
        }
        if (members.findByMaDotAndMaSv(g.maDot, sv).isPresent()) {
            throw ApiException.xungDot("Sinh viên " + u.hoTen + " đã thuộc một nhóm khác trong đợt này.");
        }
        DotDoAn dot = rules.cohortOf(g);
        int maxMembers = gioiHan(dot, "max_group_members", 5);
        if (members.findByMaNhom(maNhom).size() >= maxMembers) {
            throw ApiException.xungDot("Nhóm đã đạt số thành viên tối đa (" + maxMembers + ").");
        }
        if (u.dkLoaiHocPhan != null && members.findByMaNhom(maNhom).stream().map(x -> users.findById(x.maSv).orElseThrow().dkLoaiHocPhan)
                .anyMatch(l -> l != null && !l.equals(u.dkLoaiHocPhan))) {
            throw ApiException.xungDot("Sinh viên " + u.hoTen + " đăng ký " + (u.dkLoaiHocPhan.equals("KLTN") ? "khóa luận" : "đồ án") + ", khác với các bạn trong nhóm.");
        }
        ThanhVienNhom m = new ThanhVienNhom();
        m.maNhom = maNhom;
        m.maDot = g.maDot;
        m.maSv = sv;
        m.laTruongNhom = false;
        members.save(m);
        audit.log("THEM_THANH_VIEN_NHOM", "nhom_sv", maNhom, null, Map.of("ma_sv", sv));
        return Res.ok("Đã thêm sinh viên " + u.hoTen + " vào nhóm.");
    }

    // ---------- QT-03, QT-04 ----------
    public Res registerTopic(Body in) {
        me.require("SV");
        String title = in.str("ten_de_tai");
        String url = in.tep("de_cuong_bm03_url", Body.TAI_LIEU);
        if (title.isEmpty() || url.isEmpty()) throw ApiException.sai("Vui lòng nhập tên đề tài và tải lên tệp đề cương.");
        String goal = in.str("muc_tieu"), scope = in.str("pham_vi"), tech = in.str("cong_nghe");
        if (goal.isEmpty() || scope.isEmpty() || tech.isEmpty()) throw ApiException.sai("Vui lòng nhập mục tiêu, phạm vi và công nghệ của đề tài.");
        ThanhVienNhom m = members.findByMaDotAndMaSv(rules.currentCohort().maDot, me.id())
                .orElseThrow(() -> ApiException.sai("Bạn chưa thuộc nhóm nào trong đợt này."));
        NhomSv g = groups.findById(m.maNhom).orElseThrow();
        if (g.maGvhd == null) throw ApiException.sai("Nhóm chưa có giảng viên hướng dẫn nên chưa đăng ký đề tài được.");
        kiemTraDuNguoi(g, NHO_THEM_NGUOI);
        if (topics.findByMaNhom(g.maNhom).isPresent()) throw ApiException.xungDot("Nhóm này đã đăng ký đề tài rồi.");
        var deadline = rules.currentCohort().hanNopDeCuong; // quá hạn thì khóa nộp (FR-04.1)
        if (deadline != null && java.time.LocalDate.now().isAfter(deadline)) throw ApiException.xungDot("Đã quá hạn nộp đề cương.");

        double overlap = similarity.titleOverlap(title, goal, 0); // chỉ so từ, không chờ AI khi nộp
        DeTai dt = new DeTai();
        dt.maNhom = g.maNhom;
        // Theo loại sinh viên đã khai trên form; không khai thì lấy loại chọn khi đăng ký.
        String loai = rules.memberIds(g.maNhom).stream().map(sv -> users.findById(sv).orElseThrow().dkLoaiHocPhan)
                .filter(Objects::nonNull).findFirst().orElse(in.str("loai_hoc_phan"));
        dt.loaiHocPhan = loai.equals("KLTN") ? "KLTN" : "DATN";
        dt.tenDeTai = title;
        dt.mucTieu = goal;
        dt.phamVi = scope;
        dt.congNghe = tech;
        dt.deCuongBm03Url = url;
        dt.tyLeTrungAi = BigDecimal.valueOf(overlap);
        topics.save(dt);
        addVersion(dt.maDeTai, "DE_CUONG_BM03", url);
        for (String sv : rules.memberIds(g.maNhom)) {
            DiemHocPhan d = new DiemHocPhan();
            d.maDeTai = dt.maDeTai;
            d.maSv = sv;
            scores.save(d);
        }
        audit.log("DANG_KY_BM03", "de_tai", dt.maDeTai, null, Map.of("ten_de_tai", title, "trung_ai", dt.tyLeTrungAi));
        return Res.ok(Map.of("ma_de_tai", dt.maDeTai), "Đã đăng ký đề tài và nộp đề cương.");
    }

    private void addVersion(Long topic, String kind, String url) {
        LichSuTaiLieu h = new LichSuTaiLieu();
        h.maDeTai = topic;
        h.loaiTaiLieu = kind;
        h.tepUrl = url;
        h.phienBan = history.findByMaDeTaiAndLoaiTaiLieu(topic, kind).stream().mapToInt(x -> x.phienBan).max().orElse(0) + 1;
        history.save(h);
    }

    public Res approveOutline(long id, Body in) {
        me.require("GV");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc yêu cầu sửa.");
        var t = rules.topic(id);
        if (!me.id().equals(t.nhom().maGvhd)) throw ApiException.cam("Chỉ GVHD của đề tài mới được duyệt đề cương.");
        DeTai dt = t.dt();
        if (!dt.trangThaiDeTai.equals("MOI_DANG_KY")) throw ApiException.xungDot("Đề cương này không ở trạng thái chờ duyệt.");
        if (ok) {
            // duyệt xong thì không thêm người được nữa, nên phải đủ người từ bước này
            kiemTraDuNguoi(t.nhom(), NHO_THEM_NGUOI);
            dt.deCuongDuyet = true;
            dt.trangThaiDeTai = "CHO_KHOA_DUYET";
            audit.log("DUYET_BM03_CHAM_A12", "de_tai", id, null, Map.of("trang_thai", dt.trangThaiDeTai));
            return Res.ok("Đã duyệt đề cương. Đề tài chờ Ban Chủ nhiệm Khoa phê duyệt.");
        }
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ nội dung cần sinh viên chỉnh sửa.");
        dt.deCuongDuyet = false;
        dt.trangThaiDeTai = "CHO_SUA_DE_CUONG";
        audit.log("TU_CHOI_YEU_CAU_SUA_BM03", "de_tai", id, null, Map.of("ly_do", reason));
        return Res.ok("Đã gửi yêu cầu chỉnh sửa đề cương.");
    }

    /** QT-04: Ban Chủ nhiệm Khoa phê duyệt đề tài. */
    public Res approveTopic(long id, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định phê duyệt hoặc yêu cầu sửa.");
        DeTai dt = rules.topic(id).dt();
        if (!dt.trangThaiDeTai.equals("CHO_KHOA_DUYET")) throw ApiException.xungDot("Đề tài này không ở trạng thái chờ Khoa phê duyệt.");
        if (ok) {
            kiemTraDuNguoi(rules.topic(id).nhom(), "Hãy trả lại đề tài để Giáo vụ Khoa thêm thành viên.");
            dt.trangThaiDeTai = "DANG_THUC_HIEN";
            audit.log("PHE_DUYET_DE_TAI", "de_tai", id, null, Map.of("trang_thai", dt.trangThaiDeTai));
            return Res.ok("Đã phê duyệt đề tài.");
        }
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ nội dung nhóm cần chỉnh sửa hoặc đổi đề tài.");
        dt.deCuongDuyet = false;
        dt.trangThaiDeTai = "CHO_SUA_DE_CUONG";
        audit.log("TU_CHOI_YEU_CAU_SUA_BM03", "de_tai", id, null, Map.of("ly_do", reason));
        return Res.ok("Đã trả lại đề tài để nhóm chỉnh sửa.");
    }

    // ---------- QT-01: đăng ký làm đồ án, rà soát điều kiện (FR-02.1) ----------
    public Res reviewCourse(String sv, Body in) {
        me.require("GVU");
        boolean ok = in.requireBool("eligible", "Vui lòng chọn đủ điều kiện hay không đủ điều kiện.");
        String note = in.str("ghi_chu");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        if (!rules.currentCohort().maDot.equals(u.dkMaDot)) throw ApiException.xungDot("Sinh viên này không có trong danh sách đăng ký của đợt hiện tại.");
        if ("DA_DUYET".equals(u.dkTrangThai)) throw ApiException.xungDot("Danh sách có sinh viên này đã được Ban Chủ nhiệm Khoa duyệt.");
        if (!ok && note.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ điều kiện còn thiếu.");
        if (ok) hoiDong.chanChoLan2(sv, u.hoTen, u.dkMaDot);
        u.dkTrangThai = ok ? "DU_DK" : "KHONG_DU_DK";
        u.dkGhiChu = note.isEmpty() ? null : note;
        audit.log("RA_SOAT_DIEU_KIEN", "nguoi_dung", sv, null, Map.of("trang_thai", u.dkTrangThai));
        return Res.ok("Đã ghi kết quả rà soát.");
    }

    public Res approveEligibleOne(Body in) {
        me.require("BCN");
        String sv = in.str("ma_sv");
        if (sv.isEmpty()) return approveEligibleList();
        boolean ok = in.requireBool("approve", "Vui lòng chọn duyệt hoặc trả lại.");
        String note = in.str("ghi_chu");
        String maDot = rules.currentCohort().maDot;
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        if (!maDot.equals(u.dkMaDot) || !"DU_DK".equals(u.dkTrangThai)) {
            throw ApiException.xungDot("Sinh viên này chưa ở trạng thái chờ Khoa duyệt.");
        }
        if (!ok && note.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ lý do khi trả lại.");
        if (ok) hoiDong.chanChoLan2(sv, u.hoTen, maDot);
        // trả lại thì về bước rà soát, để Giáo vụ thấy việc và lý do
        u.dkTrangThai = ok ? "DA_DUYET" : "CHO_RA_SOAT";
        u.dkGhiChu = ok ? note.isEmpty() ? null : note : KHOA_TRA_LAI + note;
        if (ok) khepDonXetRieng(maDot, sv);
        audit.log("BCN_DUYET_SV", "nguoi_dung", sv, null, Map.of("trang_thai", u.dkTrangThai));
        return Res.ok(ok ? "Đã duyệt sinh viên " + u.hoTen + "." : "Đã trả lại hồ sơ sinh viên " + u.hoTen + " để Giáo vụ Khoa rà soát lại.");
    }

    public Res approveEligibleList() {
        me.require("BCN");
        String maDot = rules.currentCohort().maDot;
        List<NguoiDung> list = users.findByDkMaDotAndDkTrangThai(maDot, "DU_DK");
        if (list.isEmpty()) throw ApiException.xungDot("Chưa có sinh viên đủ điều kiện nào chờ duyệt.");
        int tong = list.size();
        list = list.stream().filter(u -> hoiDong.dotChoLan2(u.maNd, maDot) == null).toList();
        int bo = tong - list.size();
        if (list.isEmpty()) throw ApiException.xungDot("Các sinh viên chờ duyệt đều đang chờ bảo vệ lần 2 ở đợt trước nên chưa duyệt được.");
        list.forEach(u -> {
            u.dkTrangThai = "DA_DUYET";
            khepDonXetRieng(maDot, u.maNd);
        });
        audit.log("BCN_DUYET_DS_DU_DIEU_KIEN", "dot_do_an", maDot, null, Map.of("so_sv", list.size()));
        return Res.ok("Đã duyệt danh sách " + list.size() + " sinh viên đủ điều kiện." + (bo == 0 ? "" : " Còn " + bo + " sinh viên đang chờ bảo vệ lần 2 ở đợt trước nên chưa duyệt."));
    }

    private static final String KHOA_TRA_LAI = "Khoa trả lại: ";

    /** Ghi chú do lần đối chiếu tự động trước ghi khi thiếu tín chỉ. */
    private static final String MAY_KET_LUAN = "mới tích lũy \\d+/\\d+ tín chỉ(; (chưa học xong môn bắt buộc|còn nợ học phí|đang bị kỷ luật))*";

    /**
     * Đối chiếu tự động 4 điều kiện (FR-02.1) cho các form đang chờ: tín chỉ, môn bắt buộc, học phí, kỷ luật.
     * Tín chỉ so theo hệ của sinh viên: {so_tc_ky_su, so_tc_cu_nhan}, hệ lấy theo đuôi KS của lớp.
     * Thiếu dữ liệu hoặc lớp không khớp loại đăng ký thì để Giáo vụ rà tay, không tự kết luận.
     * Bạn trước đó bị máy kết luận thiếu tín chỉ thì xét lại, vì mức tín chỉ hoặc số tín chỉ có thể đã đổi; kết luận do người ghi thì giữ nguyên.
     */
    public Res autoCheck(Body in) {
        me.require("GVU");
        int kySu = in.intOr("so_tc_ky_su", 0), cuNhan = in.intOr("so_tc_cu_nhan", 0);
        if (kySu < 1 || cuNhan < 1) throw ApiException.sai("Vui lòng nhập số tín chỉ tối thiểu của cả hệ kỹ sư và hệ cử nhân.");
        List<String> raTay = new ArrayList<>();
        int passed = 0, failed = 0, unknown = 0;
        String maDot = rules.currentCohort().maDot;
        List<NguoiDung> list = new ArrayList<>(users.findByDkMaDotAndDkTrangThai(maDot, "CHO_RA_SOAT"));
        list.removeIf(u -> { // Khoa trả lại thì người phải xem, máy không tự kết luận lại
            boolean traLai = u.dkGhiChu != null && u.dkGhiChu.startsWith(KHOA_TRA_LAI);
            if (traLai) raTay.add(u.hoTen + " (" + u.maNd + "): " + u.dkGhiChu + ".");
            String choLan2 = traLai ? null : hoiDong.dotChoLan2(u.maNd, maDot);
            if (choLan2 != null) raTay.add(u.hoTen + " (" + u.maNd + "): đang chờ bảo vệ lần 2 ở đợt " + choLan2 + ".");
            return traLai || choLan2 != null;
        });
        users.findByDkMaDotAndDkTrangThai(maDot, "KHONG_DU_DK").stream().filter(u -> u.dkGhiChu != null && u.dkGhiChu.matches(MAY_KET_LUAN)).forEach(list::add);
        for (NguoiDung u : users.findByDkMaDotAndDkTrangThai(maDot, "DU_DK")) {
            int min = "KY_SU_DATN".equals(FormDangKy.heTheoLop(u.lopHanhChinh)) ? kySu : cuNhan;
            if (u.soTcTichLuy != null && u.soTcTichLuy < min) raTay.add(u.hoTen + " (" + u.maNd + "): đang ghi đủ điều kiện nhưng mới tích lũy " + u.soTcTichLuy + "/" + min + " tín chỉ.");
        }
        if (list.isEmpty()) return Res.ok(Map.of("warnings", raTay), "Không có sinh viên nào chờ đối chiếu.");
        for (NguoiDung u : list) {
            List<String> missing = new ArrayList<>();
            String lech = FormDangKy.lechHe(u.lopHanhChinh, u.dkLoaiHocPhan);
            int min = "KY_SU_DATN".equals(FormDangKy.heTheoLop(u.lopHanhChinh)) ? kySu : cuNhan;
            if (lech == null && u.soTcTichLuy != null && u.soTcTichLuy < min) missing.add("mới tích lũy " + u.soTcTichLuy + "/" + min + " tín chỉ");
            if (Boolean.FALSE.equals(u.monBatBuocOk)) missing.add("chưa học xong môn bắt buộc");
            if (Boolean.FALSE.equals(u.hocPhiOk)) missing.add("còn nợ học phí");
            if (Boolean.FALSE.equals(u.kyLuatOk)) missing.add("đang bị kỷ luật");
            if (!missing.isEmpty()) {
                u.dkTrangThai = "KHONG_DU_DK";
                u.dkGhiChu = String.join("; ", missing);
                failed++;
            } else if (lech != null || u.soTcTichLuy == null || u.monBatBuocOk == null) {
                List<String> lyDo = new ArrayList<>();
                if (lech != null) lyDo.add(lech);
                if (u.soTcTichLuy == null) lyDo.add("chưa có số tín chỉ");
                if (u.monBatBuocOk == null) lyDo.add(u.dkMonChuaHoc != null ? "còn môn chưa học: " + u.dkMonChuaHoc : "chưa có thông tin môn bắt buộc");
                u.dkTrangThai = "CHO_RA_SOAT";
                u.dkGhiChu = "Cần rà tay: " + String.join("; ", lyDo);
                raTay.add(u.hoTen + " (" + u.maNd + "): " + String.join("; ", lyDo) + ".");
                unknown++;
            } else {
                u.dkTrangThai = "DU_DK";
                u.dkGhiChu = null;
                passed++;
            }
        }
        audit.log("DOI_CHIEU_TU_DONG", "nguoi_dung", "", null, Map.of("tc_ky_su", kySu, "tc_cu_nhan", cuNhan, "du", passed, "khong_du", failed, "ra_tay", unknown));
        return Res.ok(Map.of("warnings", raTay), "Đủ điều kiện: " + passed + ", không đủ: " + failed + ", cần rà tay: " + unknown + ".");
    }

    public Res resubmitOutline(long id, Body in) {
        var t = rules.memberTopic(id, 1, 1, "Đề cương hiện không có yêu cầu chỉnh sửa.");
        if (!t.dt().trangThaiDeTai.equals("CHO_SUA_DE_CUONG")) throw ApiException.xungDot("Đề cương hiện không có yêu cầu chỉnh sửa.");
        kiemTraDuNguoi(t.nhom(), NHO_THEM_NGUOI);
        String url = in.tep("de_cuong_bm03_url", Body.TAI_LIEU);
        if (url.isEmpty()) throw ApiException.sai("Vui lòng tải lên bản đề cương đã chỉnh sửa.");
        DeTai dt = t.dt();
        // Bị yêu cầu sửa thì được sửa cả tên và nội dung đề tài; ô không gửi thì giữ nguyên.
        if (!in.str("ten_de_tai").isEmpty()) dt.tenDeTai = in.str("ten_de_tai");
        if (!in.str("muc_tieu").isEmpty()) dt.mucTieu = in.str("muc_tieu");
        if (!in.str("pham_vi").isEmpty()) dt.phamVi = in.str("pham_vi");
        if (!in.str("cong_nghe").isEmpty()) dt.congNghe = in.str("cong_nghe");
        dt.tyLeTrungAi = BigDecimal.valueOf(similarity.titleOverlap(dt.tenDeTai, dt.mucTieu == null ? "" : dt.mucTieu, id));
        addVersion(id, "DE_CUONG_BM03", url);
        dt.deCuongBm03Url = url;
        dt.trangThaiDeTai = "MOI_DANG_KY";
        audit.log("NOP_LAI_DE_CUONG_BM03", "de_tai", id, null, Map.of("url", url, "ten_de_tai", dt.tenDeTai));
        return Res.ok("Đã nộp lại đề cương, chờ giảng viên hướng dẫn duyệt.");
    }
}
