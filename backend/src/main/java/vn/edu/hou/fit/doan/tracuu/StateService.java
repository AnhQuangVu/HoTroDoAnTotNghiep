package vn.edu.hou.fit.doan.tracuu;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.diem.ChamDiemService;
import vn.edu.hou.fit.doan.hoidong.HoiDongService;
import vn.edu.hou.fit.doan.thuchien.ThucHienService;
import vn.edu.hou.fit.doan.xetbaove.XetBaoVeService;

/**
 * Phân hệ 7 Hỗ trợ tra cứu, chức năng 7.3 và 7.5: tra cứu.
 * Dữ liệu cho giao diện, thu hẹp theo vai trò, và tra cứu các đợt cũ.
 */
@Service
@Transactional(readOnly = true)
public class StateService {
    private static final Set<String> DA_CONG_BO = Set.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN", "DA_DOI_CHIEU_BAN_CUNG");

    private static final List<String> QUAN_LY = List.of("ADMIN", "BCN", "GVU", "TBM");

    private final ObjectMapper json;
    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final BoMonRepo departments;
    private final DotDoAnRepo cohorts;
    private final DonBm01Repo petitions;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final NguyenVongRepo wishes;
    private final DeTaiRepo topics;
    private final LichSuTaiLieuRepo history;
    private final NopSanPhamDotRepo submissions;
    private final YeuCauDoiDeTaiRepo renames;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final HoSoBaoVeRepo dossiers;
    private final HoiDongRepo councils;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final XacNhanChinhSuaRepo corrections;
    private final DiemHocPhanRepo scores;
    private final NhatKyRepo logs;
    private final TopicRules rules;
    private final Me me;
    private final YeuCauMocRepo requirements;

    private final HoiDongService defense;
    private final vn.edu.hou.fit.doan.diem.DiemService grading;
    private final ThucHienService progress;
    private final XetBaoVeService defenseReview;
    private final ChamDiemService scoring;
    private final DonHoanBaoVeRepo postponements;
    private final KetQuaBuoiRepo sessions;

    public StateService(HoiDongService defense, vn.edu.hou.fit.doan.diem.DiemService grading, ThucHienService progress, XetBaoVeService defenseReview, ChamDiemService scoring, DonHoanBaoVeRepo postponements, KetQuaBuoiRepo sessions, ObjectMapper json, NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, BoMonRepo departments,
                        DotDoAnRepo cohorts, DonBm01Repo petitions, NhomSvRepo groups, ThanhVienNhomRepo members,
                        NguyenVongRepo wishes, DeTaiRepo topics, LichSuTaiLieuRepo history, NopSanPhamDotRepo submissions,
                        YeuCauDoiDeTaiRepo renames, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, HoSoBaoVeRepo dossiers,
                        HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                        BienBanHoiDongRepo minutes, XacNhanChinhSuaRepo corrections, DiemHocPhanRepo scores, NhatKyRepo logs,
                        TopicRules rules, Me me, YeuCauMocRepo requirements) {
        this.defense = defense;
        this.grading = grading;
        this.progress = progress;
        this.defenseReview = defenseReview;
        this.scoring = scoring;
        this.postponements = postponements;
        this.sessions = sessions;
        this.requirements = requirements;
        this.json = json;
        this.users = users;
        this.userRoles = userRoles;
        this.departments = departments;
        this.cohorts = cohorts;
        this.petitions = petitions;
        this.groups = groups;
        this.members = members;
        this.wishes = wishes;
        this.topics = topics;
        this.history = history;
        this.submissions = submissions;
        this.renames = renames;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.dossiers = dossiers;
        this.councils = councils;
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.corrections = corrections;
        this.scores = scores;
        this.logs = logs;
        this.rules = rules;
        this.me = me;
    }

    private Map<String, Object> asMap(Object o) { return json.convertValue(o, new TypeReference<LinkedHashMap<String, Object>>() {}); }



    private static <T, K> List<T> keep(List<T> list, Function<T, K> key, Set<K> allowed) {
        return list.stream().filter(x -> allowed.contains(key.apply(x))).toList();
    }

    /** Điểm trung bình hội đồng của từng lần chấm đã được Chủ tịch ký, để tách bảo vệ lần 1 và lần 2. */
    private List<Map<String, Object>> councilScores(Set<Long> ids, String onlySv) {
        Set<String> signed = new HashSet<>();
        minutes.findAll().stream().filter(b -> b.kyChuTich && ids.contains(b.maDeTai)).forEach(b -> signed.add(b.maHd + ":" + b.maDeTai));
        Map<List<Object>, List<java.math.BigDecimal>> marks = new LinkedHashMap<>();
        sheets.findAll().stream()
                .filter(p -> signed.contains(p.maHd + ":" + p.maDeTai) && (onlySv == null || p.maSv.equals(onlySv)))
                .forEach(p -> marks.computeIfAbsent(List.of(p.maHd, p.maDeTai, p.maSv), k -> new ArrayList<>()).add(p.diemCaNhan));
        return marks.entrySet().stream().<Map<String, Object>>map(e -> Map.of(
                "ma_hd", e.getKey().get(0), "ma_de_tai", e.getKey().get(1), "ma_sv", e.getKey().get(2),
                "diem", vn.edu.hou.fit.doan.common.TopicRules.round1(e.getValue().stream().reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)
                        .divide(java.math.BigDecimal.valueOf(e.getValue().size()), 4, java.math.RoundingMode.HALF_UP)))).toList();
    }

    /** Hoãn bảo vệ gỡ đề tài khỏi hội đồng, nên lịch sử chỉ còn trong nhật ký. */
    private List<Map<String, Object>> postponed(Set<Long> ids) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (var log : logs.findTop400ByHanhDongOrderByMaLogDesc("HOAN_BAO_VE")) {
            String[] key = log.maBanGhi.split(":"); // "hội đồng:đề tài"
            if (key.length != 2 || !ids.contains(Long.valueOf(key[1]))) continue;
            out.add(Map.of("ma_de_tai", Long.valueOf(key[1]), "thoi_gian", log.thoiGian,
                    "ten_hd", councils.findById(Long.valueOf(key[0])).map(h -> h.tenHd).orElse(key[0]),
                    "ly_do", String.valueOf(log.duLieuMoiJson.get("ly_do"))));
        }
        return out;
    }

    /** Đơn xin hoãn: sinh viên chỉ thấy đơn của mình; lý do riêng tư nên chỉ người nộp, Khoa và Giáo vụ thấy. */
    private List<Map<String, Object>> postponementRows(Set<Long> ids, String role, String uid) {
        return postponements.findAll().stream().filter(x -> ids.contains(x.maDeTai) && (!role.equals("SV") || x.maSv.equals(uid)))
                .sorted(Comparator.comparing((DonHoanBaoVe x) -> x.maDon).reversed()).map(x -> {
                    Map<String, Object> m = asMap(x);
                    if (!List.of("SV", "BCN", "GVU").contains(role)) { m.remove("ly_do"); m.remove("ly_do_tu_choi"); }
                    m.put("ten_hd", councils.findById(x.maHd).map(h -> h.tenHd).orElse(null)); // đề tài đã rút khỏi hội đồng thì sinh viên không còn được gửi hội đồng đó
                    return m;
                }).toList();
    }

    private Map<String, List<String>> roleMap() {
        Map<String, List<String>> m = new HashMap<>();
        userRoles.findAll().forEach(r -> m.computeIfAbsent(r.maNd, k -> new ArrayList<>()).add(r.maVaiTro));
        return m;
    }

    public Map<String, Object> state() {
        DotDoAn dot = rules.currentCohort();
        String maDot = dot.maDot, role = me.role(), uid = me.id();
        boolean manager = QUAN_LY.contains(role);

        List<NhomSv> nhom = groups.findByMaDotOrderByMaNhomDesc(maDot);
        List<ThanhVienNhom> tv = new ArrayList<>(members.findByMaDot(maDot));
        // Đề tài của đợt trước chưa xong vẫn hiện, xếp sau đợt hiện tại; đề tài đã xong thì chỉ còn trong kho lưu trữ.
        List<DeTai> carried = new ArrayList<>(rules.carriedOver());
        Set<Long> daXong = new HashSet<>(); // nhóm ở đợt trước đã xong, chỉ để sinh viên xem lại
        if (role.equals("SV")) { // sinh viên luôn xem lại được đề tài và điểm của mình, kể cả khi đợt đó đã khóa sổ
            Set<Long> cua = daXong;
            members.findByMaSv(uid).stream().filter(m -> !m.maDot.equals(maDot)).forEach(m -> cua.add(m.maNhom));
            carried.forEach(t -> cua.remove(t.maNhom));
            if (!cua.isEmpty()) carried.addAll(topics.findByMaNhomIn(cua));
        }
        Set<Long> carriedGroups = new HashSet<>(), carriedIds = new HashSet<>();
        carried.forEach(t -> { carriedGroups.add(t.maNhom); carriedIds.add(t.maDeTai); });
        List<DotDoAn> dotCu = List.of();
        if (!carried.isEmpty()) {
            nhom = new ArrayList<>(nhom);
            nhom.addAll(groups.findAllById(carriedGroups));
            tv.addAll(members.findByMaNhomIn(carriedGroups));
        }
        Set<Long> groupIds = new HashSet<>();
        nhom.forEach(g -> groupIds.add(g.maNhom));
        List<DeTai> deTai = new ArrayList<>(topics.findAll().stream().filter(t -> groupIds.contains(t.maNhom)).toList());
        deTai.sort(Comparator.comparing((DeTai t) -> t.maDeTai).reversed());
        List<HoiDong> hoiDong = new ArrayList<>(councils.findByMaDotOrderByMaHdDesc(maDot));
        List<ThanhVienHoiDong> ghe = seats.findAll();
        List<PhanBoDeTai> phanBo = slots.findAll();
        if (!carried.isEmpty()) {
            Set<Long> have = new HashSet<>(), old = new HashSet<>();
            hoiDong.forEach(h -> have.add(h.maHd));
            phanBo.stream().filter(p -> carriedIds.contains(p.maDeTai) && !have.contains(p.maHd)).forEach(p -> old.add(p.maHd));
            hoiDong.addAll(councils.findAllById(old));
        }
        List<DonBm01> don = petitions.findByMaDotOrderByMaBm01Desc(maDot);

        // Phạm vi: SV thấy nhóm của mình; GV thấy đề tài mình hướng dẫn, phản biện hoặc chấm trong hội đồng.
        Set<Long> myGroups = new HashSet<>(groupIds);
        Set<Long> myCouncils = new HashSet<>();
        if (role.equals("SV")) {
            myGroups.clear();
            tv.stream().filter(m -> m.maSv.equals(uid)).forEach(m -> myGroups.add(m.maNhom));
            don = don.stream().filter(d -> d.maSv.equals(uid)).toList();
        } else if (role.equals("GV")) {
            ghe.stream().filter(s -> s.maGv.equals(uid)).forEach(s -> myCouncils.add(s.maHd));
            Set<Long> councilTopics = new HashSet<>();
            phanBo.stream().filter(p -> myCouncils.contains(p.maHd)).forEach(p -> councilTopics.add(p.maDeTai));
            myGroups.clear();
            nhom.stream().filter(g -> uid.equals(g.maGvhd)).forEach(g -> myGroups.add(g.maNhom));
            deTai.stream().filter(t -> uid.equals(t.maGvpb) || councilTopics.contains(t.maDeTai)).forEach(t -> myGroups.add(t.maNhom));
            don = don.stream().filter(d -> uid.equals(d.maGvhdDuKien)).toList();
        }
        nhom = keep(nhom, g -> g.maNhom, myGroups);
        if (!carried.isEmpty()) {
            Set<String> ma = new TreeSet<>();
            nhom.stream().filter(g -> !g.maDot.equals(maDot)).forEach(g -> ma.add(g.maDot));
            dotCu = cohorts.findAllById(ma);
        }
        List<DeTai> visible = keep(deTai, t -> t.maNhom, myGroups);
        Set<Long> ids = new HashSet<>();
        visible.forEach(t -> ids.add(t.maDeTai));

        List<PhanBoDeTai> myPhanBo = keep(phanBo, p -> p.maDeTai, ids);
        Set<Long> hdIds = new HashSet<>(myCouncils);
        if (manager) hoiDong.forEach(h -> hdIds.add(h.maHd));
        myPhanBo.forEach(p -> hdIds.add(p.maHd));
        hoiDong = keep(hoiDong, h -> h.maHd, hdIds);
        // Sinh viên chỉ thấy hội đồng và lịch sau khi Giáo vụ Khoa công bố.
        if (role.equals("SV")) {
            hoiDong = hoiDong.stream().filter(h -> DA_CONG_BO.contains(h.trangThai)).toList();
            Set<Long> published = new HashSet<>();
            hoiDong.forEach(h -> published.add(h.maHd));
            myPhanBo = keep(myPhanBo, p -> p.maHd, published);
        }

        Map<String, List<String>> roles = roleMap();
        Set<String> tungLam = new HashSet<>(); // từng có nhóm ở đợt khác, chỉ những người này mới phải xem lại
        if (List.of("GVU", "BCN").contains(role)) members.findByMaDotNot(maDot).forEach(m -> tungLam.add(m.maSv));
        List<Map<String, Object>> people = new ArrayList<>();
        for (NguoiDung u : users.findAllByOrderByMaNdAsc()) {
            Map<String, Object> m = asMap(u);
            m.remove("phai_doi_mat_khau");
            if (role.equals("GVU")) m.put("da_cap_tai_khoan", !vn.edu.hou.fit.doan.dangky.NhapDangKyService.CHUA_CAP_MAT_KHAU.equals(u.matKhauHash));
            m.remove("ngay_xac_nhan_nd13");
            if (tungLam.contains(u.maNd) && maDot.equals(u.dkMaDot)) {
                m.put("dot_khac", defense.dotKhac(u.maNd, maDot));
                m.put("cho_lan_2", defense.dotChoLan2(u.maNd, maDot) != null);
            }
            m.put("roles", roles.getOrDefault(u.maNd, List.of()));
            // Tối thiểu hóa dữ liệu: chỉ cán bộ quản lý hoặc chính chủ thấy hồ sơ điều kiện, thông tin riêng.
            if (!manager && !u.maNd.equals(uid)) {
                List.of("hoc_phi_ok", "ky_luat_ok", "suc_khoe_ok", "consent_nd13", "trang_thai_khoa", "so_tc_tich_luy", "mon_bat_buoc_ok", "email",
                        "dk_ma_dot", "dk_loai_hoc_phan", "dk_trang_thai", "dk_ghi_chu",
                        "ngay_sinh", "so_dien_thoai", "chuyen_nganh",
                        "dk_mon_chua_hoc", "dk_mon_dang_ky", "dk_so_truong", "dk_ma_nhom", "dk_gvhd_nguyen_vong", "dk_ten_de_tai")
                        .forEach(m::remove);
            }
            people.add(m);
        }

        Map<Long, List<ThanhVienNhom>> tvMap = new HashMap<>();
        tv.forEach(m -> tvMap.computeIfAbsent(m.maNhom, k -> new ArrayList<>()).add(m));
        Map<Long, List<NguyenVong>> nvMap = new HashMap<>();
        wishes.findAllByOrderByThuTuUuTienAsc().forEach(w -> nvMap.computeIfAbsent(w.maNhom, k -> new ArrayList<>()).add(w));
        List<Map<String, Object>> groupRows = new ArrayList<>();
        for (NhomSv g : nhom) {
            Map<String, Object> m = asMap(g);
            if (!manager) m.remove("ma_gvhd_de_xuat");
            else if (g.maGvhdDeXuat != null) m.put("ly_do_doi_gvhd", logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc("TBM_PHAN_CONG_GVHD", String.valueOf(g.maNhom))
                    .map(l -> l.duLieuMoiJson.get("ly_do")).orElse(null));
            m.put("thanh_vien", tvMap.getOrDefault(g.maNhom, List.of()));
            m.put("nguyen_vong", nvMap.getOrDefault(g.maNhom, List.of()));
            groupRows.add(m);
        }

        // đề tài có người được đồng ý hoãn; phần lớn đề tài không có nên khỏi phải tra từng sinh viên
        Set<Long> hoan = new HashSet<>();
        postponements.findAll().stream().filter(x -> x.trangThai.equals("DA_DUYET")).forEach(x -> hoan.add(x.maDeTai));
        List<BienBanHoiDong> bienBan = keep(minutes.findAll(), x -> x.maDeTai, ids);
        // Chủ tịch chưa ký thì điểm còn có thể sửa, nên sinh viên chưa thấy điểm và nội dung biên bản.
        Set<String> chuaKy = new HashSet<>();
        if (role.equals("SV")) bienBan.stream().filter(b -> !b.kyChuTich).forEach(b -> chuaKy.add(b.maHd + ":" + b.maDeTai));
        List<Map<String, Object>> topicRows = new ArrayList<>();
        for (DeTai t : visible) {
            Map<String, Object> m = asMap(t);
            m.put("yeu_cau_sua_de_cuong", !t.trangThaiDeTai.equals("CHO_SUA_DE_CUONG") ? null
                    : logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc("TU_CHOI_YEU_CAU_SUA_BM03", String.valueOf(t.maDeTai))
                    .map(l -> l.duLieuMoiJson.get("ly_do")).orElse(null));
            m.put("nhom_trung_ten", manager && t.trangThaiDeTai.equals("CHO_KHOA_DUYET") ? rules.nhomTrungTen(t.maDeTai, t.tenDeTai) : null); // để Khoa biết trước khi duyệt
            m.put("da_xong", daXong.contains(t.maNhom));
            m.put("yeu_cau_bo_sung_bc", progress.yeuCauBoSung(t));
            m.put("cho_ky_bien_ban", role.equals("SV") && defense.chuaKyChot(t.maDeTai, uid)); // chưa ký thì chưa nộp bản chỉnh sửa được
            m.put("cho_bao_ve_lan_2", List.of("CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA").contains(t.trangThaiDeTai) && defense.waitingRetake(t.maDeTai));
            m.put("han_bao_ve_lai", Boolean.TRUE.equals(m.get("cho_bao_ve_lan_2")) ? defense.hanBaoVeLai(t.maDeTai) : null);
            // người chưa có kết quả cuối thì chưa ký điểm, chưa khóa sổ; các bạn khác không phải chờ
            m.put("sv_chua_ket_qua", manager && List.of("CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA", "KHONG_DAT").contains(t.trangThaiDeTai) ? grading.chuaKyDuoc(t.maDeTai) : List.of());
            m.put("sv_khoa_so_duoc", role.equals("GVU") ? grading.khoaDuoc(t) : List.of());
            boolean after = role.equals("TBM") && List.of("CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA").contains(t.trangThaiDeTai);
            // sinh viên còn được bảo vệ (chưa đạt lần 1 hoặc được hoãn), để Trưởng bộ môn xếp buổi sau; và những người được hoãn chưa có điểm
            m.put("sv_cho_bao_ve", after ? defense.conCho(t.maDeTai, java.time.LocalDate.now()) : List.of());
            m.put("sv_hoan_bao_ve", !hoan.contains(t.maDeTai) ? List.of() : rules.memberIds(t.maNhom).stream().filter(sv -> defense.choSauHoan(t.maDeTai, sv)).toList());
            if (role.equals("SV") && defense.chuaKyChot(t.maDeTai)) { // chưa ký thì kết quả buổi này cũng chưa hiện
                List<String> daKy = phanBo.stream().filter(p -> p.maDeTai.equals(t.maDeTai) && !chuaKy.contains(p.maHd + ":" + p.maDeTai))
                        .map(p -> p.ketLuanHd).filter(k -> "DAT_CHO_SUA".equals(k) || "KHONG_DAT".equals(k)).toList();
                m.put("trang_thai_de_tai", daKy.isEmpty() ? "DU_DK_BAO_VE" : daKy.contains("DAT_CHO_SUA") ? "DA_BAO_VE_CHO_SUA" : "CHO_BAO_VE_LAI");
            }
            if (role.equals("SV")) { // lượt và hạn bảo vệ lần 2 của riêng mình
                boolean lan2 = Boolean.TRUE.equals(m.get("cho_bao_ve_lan_2")) && !defense.chuaKyChot(t.maDeTai, uid) && defense.chuaCoKetQuaCuoi(t.maDeTai).contains(uid);
                m.put("cho_bao_ve_lan_2", lan2);
                m.put("han_bao_ve_lai", lan2 ? defense.hanBaoVeLai(t.maDeTai, List.of(uid)) : null);
            }
            topicRows.add(m);
        }

        List<Map<String, Object>> councilRows = new ArrayList<>();
        for (HoiDong h : hoiDong) {
            Map<String, Object> m = asMap(h);
            // Mọi đề tài đã được hoãn, hoặc đã chuyển sang hội đồng lập lại, thì hội đồng không họp nữa
            if (phanBo.stream().noneMatch(p -> p.maHd.equals(h.maHd))) m.put("trang_thai", "HET_DE_TAI");
            // Trưởng bộ môn cần biết phải sửa gì khi lập lại
            m.put("ly_do_yeu_cau_sua", !manager || !h.trangThai.equals("YEU_CAU_SUA") ? null
                    : logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc("YEU_CAU_SUA_HOI_DONG", String.valueOf(h.maHd)).map(l -> l.duLieuMoiJson.get("ly_do")).orElse(null));
            m.put("thanh_vien", ghe.stream().filter(s -> s.maHd.equals(h.maHd)).sorted(Comparator.comparingInt(s -> List.of("CHU_TICH", "THU_KY", "UY_VIEN").indexOf(s.vaiTroHd))).toList());
            councilRows.add(m);
        }

        List<Map<String, Object>> slotRows = new ArrayList<>();
        for (PhanBoDeTai p : myPhanBo) {
            Map<String, Object> m = asMap(p);
            // danh sách chấm dùng cho giảng viên trong hội đồng, sinh viên, và Giáo vụ khi còn phải đối chiếu biên bản
            if (!manager || role.equals("GVU") && bienBan.stream().anyMatch(b -> b.maHd.equals(p.maHd) && b.maDeTai.equals(p.maDeTai) && !b.giaoVuDoiChieuBanCung)) councils.findById(p.maHd).ifPresent(h -> m.put("sv_du_cham", defense.examinees(h, p.maDeTai)));
            // người chưa đủ điều kiện bảo vệ nhận 0 điểm, hội đồng không phải nhập; không nêu lý do riêng
            if (role.equals("GV")) councils.findById(p.maHd).filter(h -> h.loaiHd.equals("BAO_VE")).ifPresent(h -> m.put("sv_khong_du_dk", defense.examinees(h, p.maDeTai).stream()
                    .filter(sv -> !vn.edu.hou.fit.doan.common.TopicRules.eligible(users.findById(sv).orElseThrow())).toList()));
            if (chuaKy.contains(p.maHd + ":" + p.maDeTai)) m.put("ket_luan_hd", "CHO_BAO_VE");
            slotRows.add(m);
        }

        List<NhanXet> nx = keep(reviews.findAll(), n -> n.maDeTai, ids);
        Set<Long> nxIds = new HashSet<>();
        nx.forEach(n -> nxIds.add(n.maNx));
        List<DiemHocPhan> diem = keep(scores.findAll(), d -> d.maDeTai, ids);
        if (role.equals("SV")) diem = diem.stream().filter(d -> d.maSv.equals(uid)).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("currentUserId", uid);
        out.put("mustChangePassword", users.findById(uid).orElseThrow().phaiDoiMatKhau);
        out.put("activeRole", role);
        out.put("yeu_cau_moc", keep(requirements.findAll(), y -> y.maDeTai, ids));
        out.put("roles", roles.getOrDefault(uid, List.of()));
        out.put("bo_mon", departments.findAll());
        out.put("nguoi_dung", people);
        out.put("dot_do_an", dot);
        out.put("dot_cu", dotCu);
        out.put("don_bm01", don.stream().map(d -> withReason(d, d.trangThai, d.maBm01, "TU_CHOI_BM01")).toList());
        out.put("nhom_sv", groupRows);
        out.put("de_tai", topicRows);
        out.put("lich_su_tai_lieu", keep(history.findAll(), x -> x.maDeTai, ids));
        out.put("nop_san_pham_dot", keep(submissions.findAll(), x -> x.maDeTai, ids));
        out.put("yeu_cau_doi_de_tai", keep(renames.findAll(), x -> x.maDeTai, ids).stream()
                .map(y -> {
                    Map<String, Object> m = withReason(y, y.trangThai, y.maYc, "KHOA_KHONG_DUYET_DOI_TEN", "GVHD_DUYET_DOI_TEN");
                    m.put("nhom_trung_ten", y.trangThai.startsWith("CHO_") ? rules.nhomTrungTen(y.maDeTai, y.tenMoi) : null); // để người duyệt biết
                    return m;
                }).toList());
        out.put("nhan_xet_bm07_bm08", nx);
        out.put("diem_phan_bien_sv", keep(reviewScores.findAll(), x -> x.maNx, nxIds));
        out.put("ho_so_bao_ve_bm09", keep(dossiers.findAll(), x -> x.maDeTai, ids).stream().map(x -> {
            Map<String, Object> m = asMap(x);
            m.put("yeu_cau_bo_sung", x.duDieuKienHoSo ? null : defenseReview.yeuCauBoSung(x.maDeTai));
            return m;
        }).toList());
        out.put("hoi_dong", councilRows);
        out.put("phan_bo_de_tai_hoi_dong", slotRows);
        out.put("don_hoan_bao_ve", postponementRows(ids, role, uid));
        out.put("phieu_cham_hoi_dong", role.equals("SV") ? List.of() : keep(sheets.findAll(), x -> x.maDeTai, ids));
        out.put("ket_qua_tung_buoi", keep(sessions.findAll(), x -> x.maDeTai, ids).stream()
                .filter(x -> !role.equals("SV") || x.maSv.equals(uid) && !chuaKy.contains(x.maHd + ":" + x.maDeTai)).toList());
        out.put("bien_ban_hoi_dong", bienBan.stream().map(b -> minuteRow(b, role, chuaKy.contains(b.maHd + ":" + b.maDeTai))).toList());
        out.put("xac_nhan_chinh_sua_bm11", keep(corrections.findAll(), x -> x.maDeTai, ids));
        out.put("diem_hoc_phan_sv", chuaKy.isEmpty() ? diem : diem.stream().map(d -> hideUnsigned(d, bienBan)).toList());
        out.put("diem_hoi_dong_theo_lan", councilScores(ids, role.equals("SV") ? uid : null));
        out.put("hoan_bao_ve", postponed(ids));
        out.put("nhat_ky_he_thong", role.equals("ADMIN") ? logs.findTop120ByOrderByMaLogDesc() : List.of());
        return out;
    }


    private Map<String, Object> minuteRow(BienBanHoiDong b, String role, boolean hidden) {
        Map<String, Object> m = asMap(b);
        if (hidden) { m.put("noi_dung_hoi_dap", null); m.put("yeu_cau_chinh_sua", null); }
        if (!role.equals("SV") && !b.kyChuTich) {
            m.put("sai_lech", scoring.saiLech(b.maHd, b.maDeTai));
            m.put("vang_thanh_vien", logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc("NHAP_DIEM_HOI_DONG", b.maHd + "-" + b.maDeTai)
                    .map(l -> l.duLieuMoiJson.get("vang_thanh_vien")).orElse(null)); // điền lại khi Thư ký mở ra sửa
        }
        return m;
    }

    private Map<String, Object> hideUnsigned(DiemHocPhan d, List<BienBanHoiDong> bienBan) {
        Map<String, Object> m = asMap(d);
        for (BienBanHoiDong b : bienBan) {
            if (b.kyChuTich || !b.maDeTai.equals(d.maDeTai)) continue;
            HoiDong h = councils.findById(b.maHd).orElseThrow();
            List<String> hide = switch (h.loaiHd) {
                case "BC1" -> List.of("a13_15");
                case "BC2" -> List.of("a14_15");
                // người không phải chấm ở buổi này thì điểm của họ đã chốt từ buổi trước
                default -> defense.examinees(h, d.maDeTai).contains(d.maSv) ? List.of("a22_55", "diem_tbc_hd", "diem_tong_ket", "ket_qua_bao_ve", "vang_bao_ve") : List.<String>of();
            };
            hide.forEach(k -> m.put(k, null));
        }
        return m;
    }

    /** Nhật ký cũ hơn các dòng đang xem, mỗi lần 120 dòng. */
    public List<NhatKy> olderLogs(long truoc) {
        me.require("ADMIN");
        return logs.findTop120ByMaLogLessThanOrderByMaLogDesc(truoc);
    }

    /** Bảng điểm đã khóa sổ của một đợt bất kỳ, để Giáo vụ xuất sau khi sang đợt mới (6.12). */
    public List<Map<String, Object>> lockedGrades(String maDot) {
        me.require("GVU");
        Set<Long> nhom = new HashSet<>();
        groups.findByMaDotOrderByMaNhomDesc(maDot).forEach(g -> nhom.add(g.maNhom));
        List<Map<String, Object>> out = new ArrayList<>();
        if (nhom.isEmpty()) return out;
        for (DeTai t : topics.findByMaNhomIn(nhom)) {
            for (DiemHocPhan d : scores.findByMaDeTai(t.maDeTai)) {
                if (!Boolean.TRUE.equals(d.daKhoaSoHocPhan)) continue;
                Map<String, Object> m = asMap(d);
                m.put("ho_ten", users.findById(d.maSv).map(u -> u.hoTen).orElse(d.maSv));
                m.put("ten_de_tai", t.tenDeTai);
                m.put("trang_thai_de_tai", t.trangThaiDeTai);
                out.add(m);
            }
        }
        return out;
    }

    /** Kèm lý do từ chối (lấy từ nhật ký) để người gửi biết vì sao. */
    private Map<String, Object> withReason(Object row, String status, Long id, String... actions) {
        Map<String, Object> m = asMap(row);
        Object reason = null;
        if ("TU_CHOI".equals(status)) {
            for (String a : actions) {
                if (reason == null) reason = logs.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc(a, String.valueOf(id))
                        .map(l -> l.duLieuMoiJson.get("ly_do")).orElse(null);
            }
        }
        m.put("ly_do_tu_choi", reason);
        return m;
    }

    private Map<String, Object> stats(DotDoAn dot) {
        List<NhomSv> g = groups.findByMaDotOrderByMaNhomDesc(dot.maDot);
        Set<Long> groupIds = new HashSet<>();
        g.forEach(x -> groupIds.add(x.maNhom));
        List<DeTai> t = topics.findAll().stream().filter(x -> groupIds.contains(x.maNhom)).toList();
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        t.forEach(x -> byStatus.merge(x.trangThaiDeTai, 1, Integer::sum));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("so_nhom", g.size());
        m.put("so_sinh_vien", members.findByMaDot(dot.maDot).size());
        m.put("so_de_tai", t.size());
        m.put("theo_trang_thai", byStatus);
        m.put("so_hoi_dong", councils.findByMaDotOrderByMaHdDesc(dot.maDot).size());
        m.put("so_don_bm01", petitions.findByMaDotOrderByMaBm01Desc(dot.maDot).size());
        return m;
    }

    /** Kho đề tài đã hoàn thành lưu chiểu của mọi đợt (FR-09.3). Chỉ thông tin học thuật, không kèm điểm. */
    public List<Map<String, Object>> archive() {
        Map<String, String> names = new HashMap<>();
        users.findAll().forEach(u -> names.put(u.maNd, u.hoTen));
        Map<Long, NhomSv> byId = new HashMap<>();
        Map<String, String> years = new HashMap<>();
        for (DotDoAn d : cohorts.findAllByOrderByNgayBatDauDesc()) {
            years.put(d.maDot, d.namHoc);
            groups.findByMaDotOrderByMaNhomDesc(d.maDot).forEach(g -> byId.put(g.maNhom, g));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (DeTai t : topics.findAll()) {
            NhomSv g = byId.get(t.maNhom);
            if (g == null || !t.trangThaiDeTai.equals("HOAN_THANH_LUU_CHIEU")) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ten_de_tai", t.tenDeTai);
            m.put("nam_hoc", years.get(g.maDot));
            m.put("loai_hoc_phan", t.loaiHocPhan);
            m.put("gvhd", names.get(g.maGvhd));
            out.add(m);
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> String.valueOf(m.get("nam_hoc"))).reversed());
        return out;
    }

    public List<Map<String, Object>> cohortList() {
        me.require("ADMIN", "BCN", "GVU", "TBM");
        List<Map<String, Object>> out = new ArrayList<>();
        String now = cohorts.hienTai().map(d -> d.maDot).orElse("");
        for (DotDoAn d : cohorts.findAllByOrderByNgayBatDauDesc()) {
            Map<String, Object> m = asMap(d);
            m.remove("cau_hinh_trong_so_json");
            m.put("la_dot_hien_tai", d.maDot.equals(now));
            m.put("thong_ke", stats(d));
            out.add(m);
        }
        return out;
    }
}
