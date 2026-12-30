package vn.edu.hou.fit.doan.tracuu;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.Me;
import vn.edu.hou.fit.doan.domain.*;
import vn.edu.hou.fit.doan.hoidong.HoiDongService;

/**
 * Thông báo sự kiện cho người liên quan, suy ra từ nhật ký hệ thống nên không cần bảng riêng
 * và không thể lệch với việc đã thực sự diễn ra. Người làm không tự nhận thông báo của mình.
 */
@Service
@Transactional(readOnly = true)
public class ThongBaoService {
    /** nhận: SV thành viên nhóm, HD giảng viên hướng dẫn, PB phản biện, TV thành viên hội đồng, BM Trưởng bộ môn phụ trách. */
    private record Mau(String noiDung, String nhan) {}

    private static final Map<String, Mau> MAU = Map.ofEntries(
            m("TBM_PHAN_CONG_GVHD", "Đã đề xuất giảng viên hướng dẫn", "SV HD"),
            m("BCN_KHONG_DUYET_GVHD", "Khoa trả lại đề xuất giảng viên hướng dẫn", "SV BM"),
            m("PHAN_CONG_GVHD_UC09A", "Khoa đã duyệt giảng viên hướng dẫn", "SV HD BM"),
            m("GVHD_DUYET_DOI_TEN", "Giảng viên hướng dẫn đã cho ý kiến về yêu cầu đổi tên", "SV"),
            m("DANG_KY_BM03", "Nhóm đã đăng ký đề tài và nộp đề cương", "SV HD"),
            m("NOP_LAI_DE_CUONG_BM03", "Nhóm đã nộp lại đề cương", "HD"),
            m("DUYET_BM03_CHAM_A12", "Giảng viên hướng dẫn đã xử lý đề cương", "SV"),
            m("CHAM_DIEM_DE_CUONG", "Giảng viên hướng dẫn đã chấm điểm đề cương", "SV"),
            m("TU_CHOI_YEU_CAU_SUA_BM03", "Đề cương bị yêu cầu sửa", "SV HD"),
            m("PHE_DUYET_DE_TAI", "Khoa đã xét duyệt đề tài", "SV HD"),
            m("XIN_DOI_TEN_DE_TAI", "Có yêu cầu đổi tên đề tài", "HD"),
            m("KHOA_DUYET_DOI_TEN", "Khoa đã duyệt đổi tên đề tài", "SV HD"),
            m("KHOA_KHONG_DUYET_DOI_TEN", "Khoa không duyệt đổi tên đề tài", "SV HD"),
            m("NOP_SAN_PHAM_DOT", "Sinh viên vừa nộp bài tiến độ", "HD"),
            m("XAC_NHAN_TIEN_DO_TUAN", "Giảng viên hướng dẫn đã đánh giá nhật ký tiến độ, hãy xem kết quả", "SV"),
            m("XET_DIEU_KIEN_BC1", "Giảng viên hướng dẫn đã xét điều kiện tham gia BC1", "SV"),
            m("XET_DIEU_KIEN_BC2", "Giảng viên hướng dẫn đã xét điều kiện tham gia BC2", "SV"),
            m("PHE_DUYET_HOI_DONG_UC11", "Khoa đã phê duyệt hội đồng", "BM"),
            m("YEU_CAU_SUA_HOI_DONG", "Khoa yêu cầu lập lại hội đồng", "BM"),
            m("GHI_YEU_CAU_MOC", "Giảng viên hướng dẫn ghi yêu cầu cho một mốc", "SV"),
            m("GVHD_CHO_DANG_KY_BV", "Giảng viên hướng dẫn đã duyệt đơn đăng ký bảo vệ", "SV"),
            m("GVHD_KHONG_CHO_DANG_KY_BV", "Giảng viên hướng dẫn chưa duyệt đơn đăng ký bảo vệ, hãy hoàn thiện rồi đăng ký lại", "SV"),
            m("XAC_NHAN_BM09_CHUYEN_QT07", "Giáo vụ đã xác nhận hồ sơ bảo vệ", "SV HD"),
            m("BCN_PHE_DUYET_GVPB_UC09B", "Đã phân công giảng viên phản biện", "SV HD PB BM"),
            m("BCN_KHONG_DUYET_GVPB", "Khoa trả lại đề xuất giảng viên phản biện", "BM"),
            m("DUYET_DINH_MUC", "Khoa đã duyệt định mức hướng dẫn", "BM"),
            m("KHONG_DUYET_DINH_MUC", "Khoa trả lại đề xuất định mức hướng dẫn", "BM"),
            m("GVPB_YEU_CAU_SUA", "Giảng viên phản biện gửi góp ý yêu cầu chỉnh sửa", "SV HD"),
            m("SV_NOP_BAN_SUA_PHAN_BIEN", "Sinh viên đã nộp bản sửa theo góp ý", "PB HD"),
            m("CONG_BO_LICH_HOI_DONG", "Giáo vụ đã công bố lịch hội đồng", "DU HD PB TV"),
            m("XEP_PHONG_UC12", "Hội đồng đã được xếp phòng", "TV"),
            m("DOI_PHONG_HOI_DONG", "Giáo vụ đã đổi phòng họp của hội đồng", "DU HD PB TV"),
            m("THAY_DOI_THANH_VIEN_HOI_DONG", "Thành viên hội đồng thay đổi", "TV RA"),
            m("HOAN_HOP_HOI_DONG", "Hoãn phần họp của một đề tài, chờ xếp buổi khác", "TV"),
            m("RUT_DE_TAI_DUNG", "Rút một đề tài khỏi buổi họp vì không còn ai làm", "TV"),
            m("DUYET_DON_HOAN_BAO_VE", "Khoa đồng ý đơn xin hoãn bảo vệ trong nhóm", "SV HD"),
            m("TU_CHOI_DON_HOAN_BAO_VE", "Khoa từ chối đơn xin hoãn bảo vệ trong nhóm", "SV"),
            m("HOAN_BAO_VE", "Buổi họp hội đồng của đề tài được hoãn, chờ xếp buổi khác", "SV HD PB BM"),
            m("CHU_TICH_KY_BIEN_BAN", "Chủ tịch hội đồng đã ký chốt biên bản", "SV HD"),
            m("XAC_NHAN_LAI_BAN_SUA", "Có thêm buổi bảo vệ nên bản chỉnh sửa phải được ký xác nhận lại", "SV HD"),
            m("YEU_CAU_SUA_TIEP_BM11", "Bản chỉnh sửa sau bảo vệ cần sửa tiếp", "SV"),
            m("KET_LUAN_KHONG_CHO_BAO_VE", "Giảng viên kết luận không cho nhóm bảo vệ", "SV HD"),
            m("KET_LUAN_KHONG_DU_DK", "Giáo vụ kết luận nhóm không đủ điều kiện bảo vệ", "SV HD"),
            m("YEU_CAU_BO_SUNG_HO_SO", "Giáo vụ yêu cầu bổ sung hồ sơ bảo vệ", "SV"),
            m("YEU_CAU_BO_SUNG_BC1", "Giáo vụ yêu cầu bổ sung báo cáo BC1", "SV"),
            m("YEU_CAU_BO_SUNG_BC2", "Giáo vụ yêu cầu bổ sung báo cáo BC2", "SV"),
            m("GHI_NHAN_SAI_LECH", "Giáo vụ thấy biên bản lệch với bản giấy, Thư ký sửa rồi Chủ tịch ký lại", "TV"),
            m("THEM_THANH_VIEN_NHOM", "Nhóm có thêm thành viên", "SV HD"),
            m("THOI_LAM_DO_AN", "Giáo vụ ghi nhận một thành viên thôi làm đồ án", "SV HD"),
            m("TRAO_DOI", "Có trao đổi mới trong đề tài", "SV HD PB"));

    private static Map.Entry<String, Mau> m(String action, String text, String to) {
        return Map.entry(action, new Mau(text, to));
    }

    private final Me me;
    private final NhatKyRepo logs;
    private final DeTaiRepo topics;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final HoiDongRepo councils;
    private final NopSanPhamDotRepo submissions;
    private final YeuCauDoiDeTaiRepo renames;
    private final NguoiDungRepo users;
    private final BoMonRepo departments;
    private final HoiDongService hoiDongService;

    public ThongBaoService(Me me, NhatKyRepo logs, DeTaiRepo topics, NhomSvRepo groups, ThanhVienNhomRepo members,
                           ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, HoiDongRepo councils,
                           NopSanPhamDotRepo submissions, YeuCauDoiDeTaiRepo renames, NguoiDungRepo users, BoMonRepo departments, HoiDongService hoiDongService) {
        this.hoiDongService = hoiDongService;
        this.me = me;
        this.logs = logs;
        this.topics = topics;
        this.groups = groups;
        this.members = members;
        this.seats = seats;
        this.slots = slots;
        this.councils = councils;
        this.submissions = submissions;
        this.renames = renames;
        this.users = users;
        this.departments = departments;
    }

    private static final int TOI_DA = 100;

    /** Các bản ghi liên quan đến người đang đăng nhập, kèm tư cách của họ với từng bản ghi. Tính một lần nên không phải tra lại theo từng dòng nhật ký. */
    private static class LienQuan {
        final Map<String, Set<String>> tuCach = new HashMap<>(); // "bảng:mã" → SV, HD, PB, TV, BM; DU là sinh viên phải dự buổi đó
        final Map<String, String> ten = new HashMap<>();
        final Map<String, Set<String>> ma = new HashMap<>(); // bảng → các mã

        void them(String bang, Object id, String tenGoi, Collection<String> cach) {
            String k = bang + ":" + id;
            tuCach.computeIfAbsent(k, x -> new HashSet<>()).addAll(cach);
            ten.putIfAbsent(k, tenGoi);
            ma.computeIfAbsent(bang, x -> new HashSet<>(Set.of("-"))).add(String.valueOf(id));
        }

        Set<String> cach(String bang, Object id) { return tuCach.getOrDefault(bang + ":" + id, Set.of()); }

        /** Không có mã nào thì dùng "-", vì câu IN không nhận danh sách rỗng. */
        Set<String> cacMa(String bang) { return ma.getOrDefault(bang, Set.of("-")); }
    }

    private LienQuan lienQuan() {
        String toi = me.id();
        LienQuan lq = new LienQuan();
        Map<Long, NhomSv> nhom = new HashMap<>();
        for (ThanhVienNhom m : members.findByMaSv(toi)) groups.findById(m.maNhom).ifPresent(g -> { nhom.put(g.maNhom, g); lq.them("nhom_sv", g.maNhom, g.tenNhom, Set.of("SV")); });
        for (NhomSv g : groups.findByMaGvhd(toi)) { nhom.put(g.maNhom, g); lq.them("nhom_sv", g.maNhom, g.tenNhom, Set.of("HD")); }
        if (me.is("TBM")) { // chưa ghi bộ môn thì phụ trách tất cả, như ở các bước đề xuất
            String bm = users.findById(toi).map(u -> u.maBoMon).orElse(null);
            for (BoMon b : bm == null ? departments.findAll() : departments.findAllById(List.of(bm))) lq.them("bo_mon", b.maBoMon, b.tenBoMon, Set.of("BM"));
            for (NhomSv g : bm == null ? groups.findAll() : groups.findByMaBoMon(bm)) { nhom.put(g.maNhom, g); lq.them("nhom_sv", g.maNhom, g.tenNhom, Set.of("BM")); }
            for (HoiDong h : bm == null ? councils.findAll() : councils.findByMaBoMon(bm)) lq.them("hoi_dong", h.maHd, h.tenHd, Set.of("BM"));
        }
        Set<Long> deTai = new HashSet<>(), lamViec = new HashSet<>(); // lamViec: có tư cách khác Trưởng bộ môn
        if (!nhom.isEmpty()) for (DeTai t : topics.findByMaNhomIn(nhom.keySet())) { deTai.add(t.maDeTai); lq.them("de_tai", t.maDeTai, t.tenDeTai, lq.cach("nhom_sv", t.maNhom)); }
        for (DeTai t : topics.findByMaGvpb(toi)) { deTai.add(t.maDeTai); lq.them("de_tai", t.maDeTai, t.tenDeTai, Set.of("PB")); }
        for (Long id : deTai) if (!lq.cach("de_tai", id).equals(Set.of("BM"))) lamViec.add(id);
        if (!lamViec.isEmpty()) {
            for (NopSanPhamDot n : submissions.findByMaDeTaiIn(lamViec)) lq.them("nop_san_pham_dot", n.maNop, lq.ten.get("de_tai:" + n.maDeTai), lq.cach("de_tai", n.maDeTai));
            for (YeuCauDoiDeTai y : renames.findByMaDeTaiIn(lamViec)) lq.them("yeu_cau_doi_de_tai", y.maYc, lq.ten.get("de_tai:" + y.maDeTai), lq.cach("de_tai", y.maDeTai));
        }
        Map<Long, Set<String>> hoiDong = new HashMap<>();
        for (ThanhVienHoiDong s : seats.findByMaGv(toi)) hoiDong.computeIfAbsent(s.maHd, x -> new HashSet<>()).add("TV");
        for (NhatKy log : logs.findTop400ByHanhDongOrderByMaLogDesc("THAY_DOI_THANH_VIEN_HOI_DONG")) { // đã ra khỏi hội đồng thì không còn ghế, tìm theo nhật ký
            Long hd = Long.valueOf(log.maBanGhi);
            if (!hoiDong.containsKey(hd) && log.duLieuCuJson != null && log.duLieuCuJson.get("thanh_vien") instanceof Collection<?> cu
                    && cu.stream().anyMatch(x -> String.valueOf(x).startsWith(toi + ":"))) hoiDong.computeIfAbsent(hd, x -> new HashSet<>()).add("RA");
        }
        if (!deTai.isEmpty()) for (PhanBoDeTai p : slots.findByMaDeTaiIn(deTai)) hoiDong.computeIfAbsent(p.maHd, x -> new HashSet<>()).addAll(lq.cach("de_tai", p.maDeTai));
        for (HoiDong h : councils.findAllById(hoiDong.keySet())) {
            Set<String> cach = hoiDong.get(h.maHd);
            if (cach.contains("SV") && slots.findByMaHd(h.maHd).stream().anyMatch(p -> deTai.contains(p.maDeTai) && hoiDongService.examinees(h, p.maDeTai).contains(toi))) cach.add("DU");
            lq.them("hoi_dong", h.maHd, h.tenHd, cach);
        }
        return lq;
    }

    private static final Set<String> BANG_RIENG = Set.of("bo_mon", "nhom_sv", "hoi_dong", "nop_san_pham_dot", "yeu_cau_doi_de_tai");

    public List<Map<String, Object>> list() {
        LienQuan lq = lienQuan();
        List<Map<String, Object>> out = new ArrayList<>();
        long truoc = Long.MAX_VALUE;
        while (true) {
            // Lọc theo người ngay trong cơ sở dữ liệu, nên việc của nhóm khác không đẩy tin của mình ra ngoài.
            List<NhatKy> page = lq.ma.isEmpty() ? List.of() : logs.lienQuan(MAU.keySet(), truoc, me.id(), lq.cacMa("bo_mon"), lq.cacMa("nhom_sv"),
                    lq.cacMa("hoi_dong"), lq.cacMa("nop_san_pham_dot"), lq.cacMa("yeu_cau_doi_de_tai"), lq.cacMa("de_tai"));
            for (NhatKy log : page) {
                truoc = log.maLog;
                Mau mau = MAU.get(log.hanhDong);
                String bang = BANG_RIENG.contains(log.bangTacDong) ? log.bangTacDong : "de_tai";
                String khoa = bang.equals("bo_mon") ? log.maBanGhi : log.maBanGhi.replaceFirst("^.*?([0-9]+)$", "$1");
                if (Collections.disjoint(lq.cach(bang, khoa), List.of(mau.nhan().split(" ")))) continue;
                boolean ra = log.hanhDong.equals("THAY_DOI_THANH_VIEN_HOI_DONG") && lq.cach(bang, khoa).contains("RA");
                out.add(Map.of("ma", log.maLog, "noi_dung", (ra ? "Thầy/cô không còn trong hội đồng này" : mau.noiDung()) + ketQua(log) + lyDo(log),
                        "doi_tuong", String.valueOf(lq.ten.get(bang + ":" + khoa)), "thoi_gian", log.thoiGian));
                if (out.size() == TOI_DA) return out;
            }
            if (page.size() < 200) return out;
        }
    }

    private static final Map<String, String> VAI_TRO = Map.of("CHU_TICH", "Chủ tịch", "THU_KY", "Thư ký", "UY_VIEN", "Ủy viên");

    /** Kết quả và nhận xét khi xét cho dự BC1, BC2; phòng mới khi đổi phòng. */
    private String ketQua(NhatKy log) {
        if (log.hanhDong.equals("THAY_DOI_THANH_VIEN_HOI_DONG") && log.duLieuMoiJson != null && log.duLieuMoiJson.get("thanh_vien") instanceof Collection<?> moi) {
            return moi.stream().filter(x -> x instanceof Map<?, ?> m && me.id().equals(m.get("ma_gv"))).findFirst()
                    .map(x -> ". Vai trò của thầy/cô: " + VAI_TRO.getOrDefault(String.valueOf(((Map<?, ?>) x).get("vai_tro_hd")), "")).orElse("");
        }
        if (log.hanhDong.equals("DOI_PHONG_HOI_DONG") && log.duLieuMoiJson != null) return ", phòng mới: " + log.duLieuMoiJson.get("phong_hoc");
        if (List.of("HOAN_HOP_HOI_DONG", "RUT_DE_TAI_DUNG").contains(log.hanhDong) && log.duLieuMoiJson != null) return ". Đề tài: " + log.duLieuMoiJson.get("ten_de_tai");
        if (log.hanhDong.equals("THOI_LAM_DO_AN") && log.duLieuMoiJson != null) return ": " + log.duLieuMoiJson.get("ho_ten") + (log.duLieuMoiJson.get("de_tai_dung") == null ? "" : ". Nhóm không còn ai nên đề tài đã dừng");
        if (!log.hanhDong.startsWith("XET_DIEU_KIEN_BC") || log.duLieuMoiJson == null) return "";
        var d = log.duLieuMoiJson;
        String nhanXet = Objects.toString(d.get("nhan_xet"), "");
        return (Boolean.TRUE.equals(d.get("dong_y")) ? ": đồng ý" : Boolean.TRUE.equals(d.get("khong_cho_du")) ? ": không cho tham gia, điểm 0" : ": chưa đồng ý")
                + (nhanXet.isBlank() ? "" : ". Nhận xét: " + nhanXet);
    }

    private static final Set<String> SV_XEM_LY_DO = Set.of("TU_CHOI_YEU_CAU_SUA_BM03", "GVHD_KHONG_CHO_DANG_KY_BV",
            "KET_LUAN_KHONG_CHO_BAO_VE", "KET_LUAN_KHONG_DU_DK", "YEU_CAU_BO_SUNG_HO_SO", "YEU_CAU_BO_SUNG_BC1", "YEU_CAU_BO_SUNG_BC2", "GHI_NHAN_SAI_LECH");

    /** Lý do trả lại, chỉ cho người phải làm lại: Trưởng bộ môn đã đề xuất, hoặc nhóm khi đề cương hay đăng ký bảo vệ bị trả. */
    private String lyDo(NhatKy log) {
        if (!me.is("TBM") && !SV_XEM_LY_DO.contains(log.hanhDong)) return "";
        Object v = log.duLieuMoiJson == null ? null : log.duLieuMoiJson.get("ly_do");
        if (log.hanhDong.equals("GHI_NHAN_SAI_LECH")) return ". Đề tài: " + log.duLieuMoiJson.get("ten_de_tai") + ". Lý do: " + v;
        return v == null || v.toString().isBlank() ? "" : ". Lý do: " + v;
    }
}
