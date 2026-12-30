package vn.edu.hou.fit.doan.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import vn.edu.hou.fit.doan.domain.*;

/** Quy tắc dùng chung: giai đoạn đề tài, thành viên nhóm, đợt hiện tại, khóa sổ điểm. */
@Service
public class TopicRules {
    /** Thứ hạng giai đoạn của đề tài, dùng để chặn thao tác sai thứ tự quy trình. */
    /** Người cuối cùng của nhóm đã thôi làm: đề tài dừng, chỉ còn để tra cứu. */
    public static final String DA_DUNG = "THOI_LAM";

    private static final Map<String, Integer> RANK = Map.ofEntries(
            Map.entry("CHO_SUA_DE_CUONG", 1), Map.entry("MOI_DANG_KY", 1), Map.entry("CHO_KHOA_DUYET", 1),
            Map.entry("DA_PHAN_GVHD", 2), Map.entry("DANG_THUC_HIEN", 2), Map.entry("DU_DK_BC1", 2),
            Map.entry("DA_CHAM_BC1", 3), Map.entry("DU_DK_BC2", 3),
            Map.entry("DA_CHAM_BC2", 4), Map.entry("DU_DK_BAO_VE", 5), Map.entry("KHONG_DU_DK", 5),
            Map.entry("DA_BAO_VE_CHO_SUA", 6), Map.entry("CHO_BAO_VE_LAI", 6), Map.entry("KHONG_DAT", 7), Map.entry(DA_DUNG, 7), Map.entry("HOAN_THANH_LUU_CHIEU", 7));

    public record Topic(DeTai dt, NhomSv nhom) {}

    private final DeTaiRepo topics;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final DotDoAnRepo cohorts;
    private final DiemHocPhanRepo scores;
    private final NguoiDungVaiTroRepo userRoles;
    private final AuditService audit;
    private final Me me;

    public TopicRules(DeTaiRepo topics, NhomSvRepo groups, ThanhVienNhomRepo members, DotDoAnRepo cohorts,
                      DiemHocPhanRepo scores, NguoiDungVaiTroRepo userRoles, AuditService audit, Me me) {
        this.topics = topics;
        this.groups = groups;
        this.members = members;
        this.cohorts = cohorts;
        this.scores = scores;
        this.userRoles = userRoles;
        this.audit = audit;
        this.me = me;
    }

    public static int rank(DeTai dt) { return dt == null ? 0 : RANK.getOrDefault(dt.trangThaiDeTai, 0); }

    public static boolean cungTen(String a, String b) { return chuan(a).equals(chuan(b)); }

    private static String chuan(String s) { return s == null ? "" : s.strip().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT); }

    /** Tên nhóm đang có đề tài trùng y hệt tên này; null khi không trùng ai. */
    public String nhomTrungTen(long maDeTai, String ten) {
        return topics.findAll().stream().filter(t -> t.maDeTai != maDeTai && !DA_DUNG.equals(t.trangThaiDeTai) && cungTen(t.tenDeTai, ten)).findFirst()
                .flatMap(t -> groups.findById(t.maNhom)).map(g -> g.tenNhom + " (đợt " + g.maDot + ")").orElse(null);
    }

    public Topic topic(long id) {
        DeTai dt = topics.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đề tài."));
        return new Topic(dt, groups.findById(dt.maNhom).orElseThrow(() -> ApiException.khongThay("Không tìm thấy nhóm của đề tài.")));
    }

    /** Sinh viên thao tác trên đề tài: phải là thành viên nhóm và đề tài đúng giai đoạn. */
    public Topic memberTopic(long id, int min, int max, String stageMsg) {
        me.require("SV");
        Topic t = topic(id);
        if (members.findByMaNhomAndMaSv(t.dt().maNhom, me.id()).isEmpty()) {
            throw ApiException.cam("Bạn không phải thành viên của nhóm thực hiện đề tài này.");
        }
        int r = rank(t.dt());
        if (r < min || r > max) throw ApiException.xungDot(stageMsg);
        return t;
    }

    /** Điểm làm tròn một chữ số thập phân (QT-14). */
    public static BigDecimal round1(BigDecimal v) { return v.setScale(1, RoundingMode.HALF_UP); }

    /** Sức khỏe, kỷ luật, học phí tại thời điểm xét bảo vệ (Phụ lục 20.1, mục 5b đến 5e). */
    public static boolean eligible(NguoiDung u) {
        return !Boolean.FALSE.equals(u.hocPhiOk) && !Boolean.FALSE.equals(u.kyLuatOk) && !Boolean.FALSE.equals(u.sucKhoeOk);
    }

    /** Các nhóm của sinh viên ở những đợt khác. */
    public List<NhomSv> nhomDotKhac(String sv, String maDot) {
        return members.findByMaSv(sv).stream().filter(m -> !m.maDot.equals(maDot)).map(m -> groups.findById(m.maNhom).orElseThrow()).toList();
    }

    public DeTai topicOf(long maNhom) { return topics.findByMaNhom(maNhom).orElse(null); }

    public List<String> memberIds(long maNhom) { return members.findByMaNhom(maNhom).stream().map(m -> m.maSv).toList(); }

    public boolean hasRole(String userId, String role) { return userRoles.existsByMaNdAndMaVaiTro(userId, role); }

    public DotDoAn currentCohort() {
        return cohorts.hienTai().orElseThrow(() -> ApiException.xungDot("Chưa có đợt đồ án nào."));
    }

    /** Đợt của nhóm: hạn nộp và trọng số tính theo đợt này, kể cả khi đợt mới đã bắt đầu. */
    public DotDoAn cohortOf(NhomSv nhom) { return cohorts.findById(nhom.maDot).orElseThrow(); }

    /** Đề tài của đợt trước chưa xong: vẫn phải hiện để các bên làm tiếp. */
    public List<DeTai> carriedOver() { return topics.chuaXongNgoaiDot(currentCohort().maDot); }

    /** Bản ghi điểm của sinh viên; đã khóa sổ thì không cho sửa. */
    public DiemHocPhan score(long maDeTai, String maSv) {
        return scores.findByMaDeTaiAndMaSv(maDeTai, maSv)
                .orElseThrow(() -> ApiException.sai("Sinh viên " + maSv + " không thuộc đề tài này."));
    }

    /** Thành viên vào nhóm sau khi đã đăng ký đề tài thì chưa có dòng điểm: tạo khi cần ghi. */
    public DiemHocPhan editableScore(long maDeTai, String maSv) {
        DiemHocPhan d = scores.findByMaDeTaiAndMaSv(maDeTai, maSv).orElseGet(() -> {
            if (!memberIds(topic(maDeTai).dt().maNhom).contains(maSv)) throw ApiException.sai("Sinh viên " + maSv + " không thuộc đề tài này.");
            DiemHocPhan moi = new DiemHocPhan();
            moi.maDeTai = maDeTai;
            moi.maSv = maSv;
            return scores.save(moi);
        });
        if (Boolean.TRUE.equals(d.daKhoaSoHocPhan)) {
            audit.logBlocked("CHAN_SUA_SAU_KHOA_SO", "diem_hoc_phan_sv", maDeTai + "-" + maSv);
            throw ApiException.xungDot("Điểm học phần của sinh viên này đã khóa sổ, không thể chỉnh sửa.");
        }
        d.bcnKyDuyet = false; // điểm đổi thì Ban Chủ nhiệm Khoa phải ký lại
        return d;
    }
}
