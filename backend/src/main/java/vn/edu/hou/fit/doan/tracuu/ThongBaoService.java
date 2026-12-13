package vn.edu.hou.fit.doan.tracuu;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.Me;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Thông báo sự kiện cho người liên quan, suy ra từ nhật ký hệ thống nên không cần bảng riêng
 * và không thể lệch với việc đã thực sự diễn ra. Người làm không tự nhận thông báo của mình.
 */
@Service
@Transactional(readOnly = true)
public class ThongBaoService {
    /** nhận: SV thành viên nhóm, HD giảng viên hướng dẫn, PB phản biện, TV thành viên hội đồng. */
    private record Mau(String noiDung, String nhan) {}

    private static final Map<String, Mau> MAU = Map.ofEntries(
            m("TBM_PHAN_CONG_GVHD", "Đã đề xuất giảng viên hướng dẫn", "SV HD"),
            m("BCN_KHONG_DUYET_GVHD", "Khoa trả lại đề xuất giảng viên hướng dẫn", "SV"),
            m("PHAN_CONG_GVHD_UC09A", "Khoa đã duyệt giảng viên hướng dẫn", "SV HD"),
            m("DANG_KY_BM03", "Nhóm đã đăng ký đề tài và nộp đề cương", "SV HD"),
            m("NOP_LAI_DE_CUONG_BM03", "Nhóm đã nộp lại đề cương", "HD"),
            m("DUYET_BM03_CHAM_A12", "Giảng viên hướng dẫn đã xử lý đề cương", "SV"),
            m("TU_CHOI_YEU_CAU_SUA_BM03", "Đề cương bị yêu cầu sửa", "SV HD"),
            m("PHE_DUYET_DE_TAI", "Khoa đã xét duyệt đề tài", "SV HD"),
            m("XIN_DOI_TEN_DE_TAI", "Có yêu cầu đổi tên đề tài", "HD"),
            m("KHOA_DUYET_DOI_TEN", "Khoa đã duyệt đổi tên đề tài", "SV HD"),
            m("NOP_SAN_PHAM_DOT", "Sinh viên vừa nộp bài tiến độ", "HD"),
            m("XAC_NHAN_TIEN_DO_TUAN", "Giảng viên hướng dẫn đã xác nhận tiến độ", "SV"),
            m("GHI_YEU_CAU_MOC", "Giảng viên hướng dẫn ghi yêu cầu cho một mốc", "SV"),
            m("GVHD_CHO_DANG_KY_BV", "Giảng viên hướng dẫn đã cho phép bảo vệ", "SV"),
            m("XAC_NHAN_BM09_CHUYEN_QT07", "Giáo vụ đã xác nhận hồ sơ bảo vệ", "SV HD"),
            m("BCN_PHE_DUYET_GVPB_UC09B", "Đã phân công giảng viên phản biện", "SV HD PB"),
            m("GVPB_YEU_CAU_SUA", "Giảng viên phản biện gửi góp ý yêu cầu chỉnh sửa", "SV HD"),
            m("SV_NOP_BAN_SUA_PHAN_BIEN", "Sinh viên đã nộp bản sửa theo góp ý", "PB HD"),
            m("CONG_BO_LICH_HOI_DONG", "Giáo vụ đã công bố lịch hội đồng", "SV HD PB TV"),
            m("XEP_PHONG_UC12", "Hội đồng đã được xếp phòng", "TV"),
            m("THAY_DOI_THANH_VIEN_HOI_DONG", "Thành viên hội đồng thay đổi", "TV"),
            m("HOAN_BAO_VE", "Đề tài bị hoãn bảo vệ", "SV HD PB"),
            m("CHU_TICH_KY_BIEN_BAN", "Chủ tịch hội đồng đã ký chốt biên bản", "SV HD"),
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

    public ThongBaoService(Me me, NhatKyRepo logs, DeTaiRepo topics, NhomSvRepo groups, ThanhVienNhomRepo members,
                           ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, HoiDongRepo councils,
                           NopSanPhamDotRepo submissions, YeuCauDoiDeTaiRepo renames) {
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
    }

    public List<Map<String, Object>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (NhatKy log : logs.findTop400ByHanhDongInOrderByMaLogDesc(MAU.keySet())) {
            if (me.id().equals(log.maNd)) continue;
            Mau mau = MAU.get(log.hanhDong);
            String about = about(log, mau.nhan());
            if (about == null) continue;
            out.add(Map.of("ma", log.maLog, "noi_dung", mau.noiDung(), "doi_tuong", about, "thoi_gian", log.thoiGian));
            if (out.size() == 30) break;
        }
        return out;
    }

    /** Tên đề tài, nhóm hoặc hội đồng nếu người đang đăng nhập được nhận sự kiện này; không thì null. */
    private String about(NhatKy log, String to) {
        String table = log.bangTacDong, id = log.maBanGhi;
        if (table.equals("hoi_dong")) {
            Long hd = number(id);
            HoiDong h = hd == null ? null : councils.findById(hd).orElse(null);
            if (h == null) return null;
            boolean mine = to.contains("TV") && seated(hd)
                    || slots.findByMaHd(hd).stream().anyMatch(p -> involved(p.maDeTai, to));
            return mine ? h.tenHd : null;
        }
        if (table.equals("nhom_sv")) {
            Long g = number(id);
            NhomSv nhom = g == null ? null : groups.findById(g).orElse(null);
            if (nhom == null) return null;
            boolean mine = to.contains("SV") && members.findByMaNhomAndMaSv(g, me.id()).isPresent()
                    || to.contains("HD") && me.id().equals(nhom.maGvhd);
            return mine ? nhom.tenNhom : null;
        }
        Long topic = switch (table) {
            case "nop_san_pham_dot" -> submissions.findById(number(id)).map(x -> x.maDeTai).orElse(null);
            case "yeu_cau_doi_de_tai" -> {
                Long n = number(id);
                yield n == null ? null : renames.findById(n).map(x -> x.maDeTai).orElse(null);
            }
            // mã dạng "hội đồng-đề tài" hoặc "hội đồng:đề tài"
            default -> number(id.substring(Math.max(id.lastIndexOf('-'), id.lastIndexOf(':')) + 1));
        };
        if (topic == null || !involved(topic, to)) return null;
        return topics.findById(topic).map(t -> t.tenDeTai).orElse(null);
    }

    private boolean involved(Long topic, String to) {
        DeTai t = topics.findById(topic).orElse(null);
        if (t == null) return false;
        if (to.contains("PB") && me.id().equals(t.maGvpb)) return true;
        if (to.contains("SV") && members.findByMaNhomAndMaSv(t.maNhom, me.id()).isPresent()) return true;
        return to.contains("HD") && groups.findById(t.maNhom).map(g -> me.id().equals(g.maGvhd)).orElse(false);
    }

    private boolean seated(Long hd) {
        return seats.findByMaHd(hd).stream().anyMatch(s -> s.maGv.equals(me.id()));
    }

    private static Long number(String s) {
        try { return Long.valueOf(s); } catch (NumberFormatException e) { return null; }
    }
}
