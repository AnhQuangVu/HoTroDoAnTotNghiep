package vn.edu.hou.fit.doan.dangky;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-01 đến QT-05: đơn xét riêng, nhóm và người hướng dẫn, đề tài, đề cương, đổi tên. */
@Service
@Transactional
public class DangKyService {
    private static final int TOI_DA_MOT_NAM = 10;

    private final DotDoAnRepo cohorts;
    private final DonBm01Repo petitions;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final NguyenVongRepo wishes;
    private final BoMonRepo departments;
    private final NguoiDungRepo users;
    private final DeTaiRepo topics;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final YeuCauDoiDeTaiRepo renames;
    private final SimilarityService similarity;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public DangKyService(DonBm01Repo petitions, NhomSvRepo groups, ThanhVienNhomRepo members, NguyenVongRepo wishes,
                         BoMonRepo departments, NguoiDungRepo users, DeTaiRepo topics, LichSuTaiLieuRepo history,
                         DiemHocPhanRepo scores, YeuCauDoiDeTaiRepo renames, SimilarityService similarity,
                         TopicRules rules, AuditService audit, Me me, DotDoAnRepo cohorts) {
        this.cohorts = cohorts;
        this.petitions = petitions;
        this.groups = groups;
        this.members = members;
        this.wishes = wishes;
        this.departments = departments;
        this.users = users;
        this.topics = topics;
        this.history = history;
        this.scores = scores;
        this.renames = renames;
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
        String maDot = rules.currentCohort().maDot;
        if (petitions.existsByMaDotAndMaSv(maDot, me.id())) throw ApiException.xungDot("Bạn đã nộp đơn BM-01 trong đợt này rồi.");
        DonBm01 d = new DonBm01();
        d.maDot = maDot;
        d.maSv = me.id();
        d.maGvhdDuKien = in.orNull("ma_gvhd_du_kien");
        d.lyDo = reason;
        d.trangThai = d.maGvhdDuKien != null ? "CHO_GV" : "CHO_DUYET";
        petitions.save(d);
        audit.log("NOP_DON_BM01", "don_bm01", d.maBm01, null, Map.of("ma_sv", me.id()));
        return Res.ok(Map.of("ma_bm01", d.maBm01), "Đã nộp đơn BM-01 thành công.");
    }

    public Res decideBm01(long id, Body in) {
        me.require("GV", "BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc từ chối.");
        DonBm01 d = petitions.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đơn BM-01."));
        boolean lecturer = me.is("GV");
        if (lecturer) {
            if (!me.id().equals(d.maGvhdDuKien) || !d.trangThai.equals("CHO_GV")) throw ApiException.cam("Đơn này không chờ ý kiến của bạn.");
        } else if (!d.trangThai.equals("CHO_DUYET") && !d.trangThai.equals("CHO_GV")) {
            throw ApiException.xungDot("Đơn này đã được xử lý.");
        }
        String old = d.trangThai;
        d.trangThai = !ok ? "TU_CHOI" : lecturer ? "CHO_DUYET" : "DA_DUYET";
        audit.log(lecturer ? "GV_Y_KIEN_BM01" : ok ? "DUYET_BM01" : "TU_CHOI_BM01", "don_bm01", id,
                Map.of("trang_thai", old), Map.of("trang_thai", d.trangThai));
        return Res.ok(Map.of("trang_thai", d.trangThai), "Đã cập nhật trạng thái đơn BM-01.");
    }

    // ---------- QT-02 ----------
    public Res createGroup(Body in) {
        me.require("SV");
        DotDoAn dot = rules.currentCohort();
        String maDot = dot.maDot;
        List<NhomSv> existing = groups.findByMaDotOrderByMaNhomDesc(maDot);
        String name = in.str("ten_nhom");
        if (name.isEmpty()) name = "Nhóm " + (existing.size() + 1);
        Set<String> ids = new LinkedHashSet<>();
        ids.add(me.id());
        in.list("members").stream().map(Body::text).filter(s -> !s.isEmpty()).forEach(ids::add);
        Object rawMin = dot.cauHinhTrongSoJson != null ? dot.cauHinhTrongSoJson.get("min_group_members") : null;
        Object rawMax = dot.cauHinhTrongSoJson != null ? dot.cauHinhTrongSoJson.get("max_group_members") : null;
        int minMembers = rawMin instanceof Number n ? n.intValue() : 1;
        int maxMembers = rawMax instanceof Number n ? n.intValue() : 5;
        if (ids.size() < minMembers || ids.size() > maxMembers) {
            throw ApiException.sai("Mỗi nhóm có từ " + minMembers + " đến tối đa " + maxMembers + " sinh viên.");
        }
        for (String id : ids) {
            if (!rules.hasRole(id, "SV")) throw ApiException.sai("Danh sách thành viên có tài khoản không phải sinh viên.");
            NguoiDung sv = users.findById(id).orElseThrow();
            boolean daDuyet = maDot.equals(sv.dkMaDot) && "DA_DUYET".equals(sv.dkTrangThai);
            if (!daDuyet && !petitions.existsByMaDotAndMaSvAndTrangThai(maDot, id, "DA_DUYET")) {
                throw ApiException.xungDot("Sinh viên " + sv.hoTen + " chưa có trong danh sách đủ điều kiện được Ban Chủ nhiệm Khoa duyệt.");
            }
            if (members.findByMaDotAndMaSv(maDot, id).isPresent()) {
                throw ApiException.xungDot("Sinh viên " + users.findById(id).orElseThrow().hoTen + " đã thuộc một nhóm khác trong đợt này.");
            }
        }
        NhomSv g = new NhomSv();
        g.maDot = maDot;
        g.maBoMon = in.strOr("ma_bo_mon", "CNPM");
        g.tenNhom = name;
        g.trangThaiNhom = "CHO_PHAN_CONG";
        groups.saveAndFlush(g);
        for (String id : ids) {
            ThanhVienNhom m = new ThanhVienNhom();
            m.maNhom = g.maNhom;
            m.maDot = maDot;
            m.maSv = id;
            m.laTruongNhom = id.equals(me.id());
            members.save(m);
        }
        String nv1 = in.str("nv1"), nv2 = in.str("nv2");
        if (!nv1.isEmpty()) addWish(g.maNhom, nv1, 1);
        if (!nv2.isEmpty() && !nv2.equals(nv1)) addWish(g.maNhom, nv2, 2);
        audit.log("LAP_NHOM_SV", "nhom_sv", g.maNhom, null, Map.of("ten_nhom", name, "members", ids));
        return Res.ok(Map.of("ma_nhom", g.maNhom), "Đã lập nhóm sinh viên thành công.");
    }

    private void addWish(Long group, String lecturer, int order) {
        NguyenVong w = new NguyenVong();
        w.maNhom = group;
        w.maGv = lecturer;
        w.thuTuUuTien = order;
        wishes.save(w);
    }

    public Res updateQuota(Body in) {
        me.require("TBM", "BCN");
        int value = in.intOr("value", 3);
        if (value < 2 || value > 3) throw ApiException.sai("Định mức hướng dẫn phải từ 2 đến 3 nhóm mỗi giảng viên.");
        BoMon b = departments.findById(in.str("ma_bo_mon")).orElseThrow(() -> ApiException.khongThay("Không tìm thấy bộ môn."));
        if (me.is("TBM")) {
            audit.log("DE_XUAT_DINH_MUC_UC09C", "bo_mon", b.maBoMon, Map.of("dinh_muc_de_xuat", b.dinhMucDeXuat), Map.of("dinh_muc_de_xuat", value));
            b.dinhMucDeXuat = value;
        } else {
            audit.log("DUYET_DINH_MUC", "bo_mon", b.maBoMon, Map.of("dinh_muc_duyet", b.dinhMucDuyet), Map.of("dinh_muc_duyet", value));
            b.dinhMucDuyet = value;
        }
        return Res.ok("Đã cập nhật định mức hướng dẫn.");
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
            g.maGvhdDeXuat = null;
            audit.log("BCN_KHONG_DUYET_GVHD", "nhom_sv", maNhom, Map.of("ma_gvhd_de_xuat", gv), null);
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
        return Res.ok("Đã duyệt phân công giảng viên hướng dẫn.");
    }

    private void kiemTraGvhd(NhomSv g, String gv, String lyDo) {
        DeTai dt = topics.findByMaNhom(g.maNhom).orElse(null);
        if (dt != null) {
            if (TopicRules.rank(dt) >= 5) throw ApiException.xungDot("Đề tài đã vào giai đoạn phản biện/bảo vệ, không thể đổi người hướng dẫn.");
            if (g.maGvhd != null && lyDo.isEmpty()) throw ApiException.sai("Đổi người hướng dẫn khi nhóm đã có đề tài cần ghi rõ lý do.");
            if (gv.equals(dt.maGvpb) || gv.equals(dt.maGvpbDeXuat)) {
                throw ApiException.xungDot("Giảng viên này đang được chỉ định phản biện đề tài của nhóm, không thể làm người hướng dẫn.");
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
        me.require("SV", "BCN");
        String sv = me.is("SV") ? me.id() : in.str("ma_sv");
        ThanhVienNhom m = members.findByMaNhomAndMaSv(maNhom, sv)
                .orElseThrow(() -> ApiException.khongThay("Sinh viên này không thuộc nhóm."));
        if (m.laTruongNhom) throw ApiException.xungDot("Không thể rút nhóm trưởng. Hãy nhờ Ban Chủ nhiệm xử lý.");
        DeTai dt = topics.findByMaNhom(maNhom).orElse(null);
        if (dt != null && TopicRules.rank(dt) > 1) throw ApiException.xungDot("Đề cương đã được duyệt, không thể thay đổi thành viên nhóm.");
        if (dt != null) scores.findByMaDeTaiAndMaSv(dt.maDeTai, sv).ifPresent(scores::delete);
        members.delete(m);
        audit.log("RUT_KHOI_NHOM", "thanh_vien_nhom", maNhom + ":" + sv, null, null);
        return Res.ok(me.is("SV") ? "Bạn đã rút khỏi nhóm." : "Đã gỡ thành viên khỏi nhóm.");
    }

    public Res addMember(long maNhom, Body in) {
        me.require("TBM", "BCN");
        String sv = in.str("ma_sv");
        if (sv.isEmpty()) throw ApiException.sai("Vui lòng chọn sinh viên cần thêm.");
        NhomSv g = groups.findById(maNhom).orElseThrow(() -> ApiException.khongThay("Không tìm thấy nhóm sinh viên."));
        if (topics.findByMaNhom(maNhom).filter(t -> TopicRules.rank(t) >= 2).isPresent()) {
            throw ApiException.xungDot("Đề tài của nhóm đã được phê duyệt, không thể thêm thành viên mới.");
        }
        if (!rules.hasRole(sv, "SV")) throw ApiException.sai("Tài khoản được chọn không phải sinh viên.");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        boolean daDuyet = g.maDot.equals(u.dkMaDot) && "DA_DUYET".equals(u.dkTrangThai);
        if (!daDuyet && !petitions.existsByMaDotAndMaSvAndTrangThai(g.maDot, sv, "DA_DUYET")) {
            throw ApiException.xungDot("Sinh viên " + u.hoTen + " chưa được duyệt đủ điều kiện tham gia đợt này.");
        }
        if (members.findByMaDotAndMaSv(g.maDot, sv).isPresent()) {
            throw ApiException.xungDot("Sinh viên " + u.hoTen + " đã thuộc một nhóm khác trong đợt này.");
        }
        DotDoAn dot = rules.currentCohort();
        Object rawMax = dot.cauHinhTrongSoJson != null ? dot.cauHinhTrongSoJson.get("max_group_members") : null;
        int maxMembers = rawMax instanceof Number n ? n.intValue() : 5;
        if (members.findByMaNhom(maNhom).size() >= maxMembers) {
            throw ApiException.xungDot("Nhóm đã đạt số thành viên tối đa (" + maxMembers + ").");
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
    public Res checkSimilarity(Body in) {
        String title = in.str("ten_de_tai");
        if (title.isEmpty()) throw ApiException.sai("Vui lòng nhập tên đề tài để kiểm tra.");
        return Res.data(similarity.check(title, in.str("muc_tieu")));
    }

    public Res registerTopic(Body in) {
        me.require("SV");
        String title = in.str("ten_de_tai");
        String url = in.str("de_cuong_bm03_url");
        if (title.isEmpty() || url.isEmpty()) throw ApiException.sai("Vui lòng nhập tên đề tài và tải lên tệp đề cương BM-03.");
        String goal = in.str("muc_tieu"), scope = in.str("pham_vi"), tech = in.str("cong_nghe");
        if (goal.isEmpty() || scope.isEmpty() || tech.isEmpty()) throw ApiException.sai("Vui lòng nhập mục tiêu, phạm vi và công nghệ của đề tài.");
        ThanhVienNhom m = members.findByMaDotAndMaSv(rules.currentCohort().maDot, me.id())
                .orElseThrow(() -> ApiException.sai("Bạn chưa thuộc nhóm nào trong đợt này."));
        NhomSv g = groups.findById(m.maNhom).orElseThrow();
        if (g.maGvhd == null) throw ApiException.sai("Nhóm phải được phân công GVHD trước khi đăng ký đề tài (QT-02 → QT-03).");
        if (topics.findByMaNhom(g.maNhom).isPresent()) throw ApiException.xungDot("Nhóm này đã đăng ký đề tài rồi.");
        var deadline = rules.currentCohort().hanNopDeCuong; // quá hạn thì khóa nộp (FR-04.1)
        if (deadline != null && java.time.LocalDate.now().isAfter(deadline)) throw ApiException.xungDot("Đã quá hạn nộp đề cương.");

        Map<String, Object> sim = similarity.check(title, goal);
        DeTai dt = new DeTai();
        dt.maNhom = g.maNhom;
        dt.loaiHocPhan = in.str("loai_hoc_phan").equals("KLTN") ? "KLTN" : "DATN";
        dt.tenDeTai = title;
        dt.mucTieu = goal;
        dt.phamVi = scope;
        dt.congNghe = tech;
        dt.deCuongBm03Url = url;
        dt.tyLeTrungAi = BigDecimal.valueOf((double) sim.get("max_similarity"));
        topics.save(dt);
        addVersion(dt.maDeTai, "DE_CUONG_BM03", url);
        for (String sv : rules.memberIds(g.maNhom)) {
            DiemHocPhan d = new DiemHocPhan();
            d.maDeTai = dt.maDeTai;
            d.maSv = sv;
            scores.save(d);
        }
        audit.log("DANG_KY_BM03", "de_tai", dt.maDeTai, null, Map.of("ten_de_tai", title, "trung_ai", dt.tyLeTrungAi));
        return Res.ok(Map.of("ma_de_tai", dt.maDeTai, "similarity", sim), "Đã đăng ký đề tài và đề cương BM-03.");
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
            Map<String, Object> a12 = in.map("a12_scores");
            for (String sv : rules.memberIds(dt.maNhom)) {
                if (!Body.isNumber(a12.get(sv))) throw ApiException.sai("Vui lòng nhập điểm đề cương cho tất cả thành viên (thang 0–10).");
                rules.editableScore(id, sv).a12_10 = Body.score(a12.get(sv));
            }
            dt.deCuongDuyet = true;
            dt.trangThaiDeTai = "CHO_KHOA_DUYET";
            audit.log("DUYET_BM03_CHAM_A12", "de_tai", id, null, Map.of("trang_thai", dt.trangThaiDeTai, "a12", a12));
            return Res.ok("Đã duyệt đề cương, ghi điểm A12. Đề tài chờ Ban Chủ nhiệm Khoa phê duyệt.");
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
    public Res registerCourse(Body in) {
        me.require("SV");
        String kind = in.str("loai_hoc_phan");
        if (!kind.equals("DATN") && !kind.equals("KLTN")) throw ApiException.sai("Vui lòng chọn Đồ án hoặc Khóa luận.");
        String maDot = rules.currentCohort().maDot;
        NguoiDung u = users.findById(me.id()).orElseThrow();
        if (maDot.equals(u.dkMaDot) && "DA_DUYET".equals(u.dkTrangThai)) throw ApiException.xungDot("Bạn đã có trong danh sách đủ điều kiện của đợt này.");
        u.dkMaDot = maDot;
        u.dkLoaiHocPhan = kind;
        u.dkTrangThai = "CHO_RA_SOAT";
        u.dkGhiChu = null;
        audit.log("NOP_FORM_DANG_KY", "nguoi_dung", me.id(), null, Map.of("loai_hoc_phan", kind));
        return Res.ok("Đã nộp form đăng ký, chờ Giáo vụ Khoa rà soát điều kiện.");
    }

    public Res reviewCourse(String sv, Body in) {
        me.require("GVU");
        boolean ok = in.requireBool("eligible", "Vui lòng chọn đủ điều kiện hay không đủ điều kiện.");
        String note = in.str("ghi_chu");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        if (!rules.currentCohort().maDot.equals(u.dkMaDot)) throw ApiException.xungDot("Sinh viên này chưa nộp form đăng ký trong đợt hiện tại.");
        if ("DA_DUYET".equals(u.dkTrangThai)) throw ApiException.xungDot("Danh sách có sinh viên này đã được Ban Chủ nhiệm Khoa duyệt.");
        if (!ok && note.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ điều kiện còn thiếu.");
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
        u.dkTrangThai = ok ? "DA_DUYET" : "KHONG_DU_DK";
        u.dkGhiChu = note.isEmpty() ? null : note;
        audit.log("BCN_DUYET_SV", "nguoi_dung", sv, null, Map.of("trang_thai", u.dkTrangThai));
        return Res.ok(ok ? "Đã duyệt sinh viên " + u.hoTen + "." : "Đã trả lại hồ sơ sinh viên " + u.hoTen + ".");
    }

    public Res approveEligibleList() {
        me.require("BCN");
        String maDot = rules.currentCohort().maDot;
        List<NguoiDung> list = users.findByDkMaDotAndDkTrangThai(maDot, "DU_DK");
        if (list.isEmpty()) throw ApiException.xungDot("Chưa có sinh viên đủ điều kiện nào chờ duyệt.");
        list.forEach(u -> u.dkTrangThai = "DA_DUYET");
        audit.log("BCN_DUYET_DS_DU_DIEU_KIEN", "dot_do_an", maDot, null, Map.of("so_sv", list.size()));
        return Res.ok("Đã duyệt danh sách " + list.size() + " sinh viên đủ điều kiện.");
    }

    /**
     * Đối chiếu tự động 4 điều kiện (FR-02.1) cho các form đang chờ: tín chỉ, môn bắt buộc, học phí, kỷ luật.
     * Thiếu dữ liệu thì để Giáo vụ rà tay, không tự kết luận.
     */
    public Res autoCheck(Body in) {
        me.require("GVU");
        int min = in.intOr("so_tc_toi_thieu", 0);
        if (min < 1) throw ApiException.sai("Vui lòng nhập số tín chỉ tối thiểu.");
        int passed = 0, failed = 0, unknown = 0;
        for (NguoiDung u : users.findByDkMaDotAndDkTrangThai(rules.currentCohort().maDot, "CHO_RA_SOAT")) {
            List<String> missing = new ArrayList<>();
            if (u.soTcTichLuy != null && u.soTcTichLuy < min) missing.add("mới tích lũy " + u.soTcTichLuy + "/" + min + " tín chỉ");
            if (Boolean.FALSE.equals(u.monBatBuocOk)) missing.add("chưa học xong môn bắt buộc");
            if (Boolean.FALSE.equals(u.hocPhiOk)) missing.add("còn nợ học phí");
            if (Boolean.FALSE.equals(u.kyLuatOk)) missing.add("đang bị kỷ luật");
            if (!missing.isEmpty()) {
                u.dkTrangThai = "KHONG_DU_DK";
                u.dkGhiChu = String.join("; ", missing);
                failed++;
            } else if (u.soTcTichLuy == null || u.monBatBuocOk == null) {
                u.dkGhiChu = "Chưa đủ dữ liệu tín chỉ hoặc môn bắt buộc, cần rà tay.";
                unknown++;
            } else {
                u.dkTrangThai = "DU_DK";
                u.dkGhiChu = null;
                passed++;
            }
        }
        audit.log("DOI_CHIEU_TU_DONG", "nguoi_dung", "", null, Map.of("du", passed, "khong_du", failed, "thieu_du_lieu", unknown));
        return Res.ok("Đủ điều kiện: " + passed + ", không đủ: " + failed + ", thiếu dữ liệu: " + unknown + ".");
    }

    /** Giáo vụ ghi nhận sức khỏe, kỷ luật, học phí trước khi xét bảo vệ (FR-05.3). */
    public Res updateConditions(String sv, Body in) {
        me.require("GVU");
        NguoiDung u = users.findById(sv).orElseThrow(() -> ApiException.khongThay("Không tìm thấy sinh viên."));
        if (!rules.hasRole(sv, "SV")) throw ApiException.sai("Tài khoản được chọn không phải sinh viên.");
        u.hocPhiOk = in.requireBool("hoc_phi_ok", "Vui lòng chọn tình trạng học phí.");
        u.kyLuatOk = in.requireBool("ky_luat_ok", "Vui lòng chọn tình trạng kỷ luật.");
        u.sucKhoeOk = in.requireBool("suc_khoe_ok", "Vui lòng chọn tình trạng sức khỏe.");
        if (in.bool("mon_bat_buoc_ok") != null) u.monBatBuocOk = in.bool("mon_bat_buoc_ok");
        if (!in.str("so_tc_tich_luy").isEmpty()) u.soTcTichLuy = in.intOr("so_tc_tich_luy", 0);
        audit.log("GHI_NHAN_DIEU_KIEN_BAO_VE", "nguoi_dung", sv, null,
                Map.of("hoc_phi_ok", u.hocPhiOk, "ky_luat_ok", u.kyLuatOk, "suc_khoe_ok", u.sucKhoeOk));
        return Res.ok("Đã ghi nhận điều kiện bảo vệ của sinh viên.");
    }

    public Res resubmitOutline(long id, Body in) {
        var t = rules.memberTopic(id, 1, 1, "Đề cương hiện không có yêu cầu chỉnh sửa.");
        if (!t.dt().trangThaiDeTai.equals("CHO_SUA_DE_CUONG")) throw ApiException.xungDot("Đề cương hiện không có yêu cầu chỉnh sửa.");
        String url = in.str("de_cuong_bm03_url");
        if (url.isEmpty()) throw ApiException.sai("Vui lòng tải lên bản đề cương đã chỉnh sửa.");
        addVersion(id, "DE_CUONG_BM03", url);
        t.dt().deCuongBm03Url = url;
        t.dt().trangThaiDeTai = "MOI_DANG_KY";
        audit.log("NOP_LAI_DE_CUONG_BM03", "de_tai", id, null, Map.of("url", url));
        return Res.ok("Đã nộp lại đề cương, chờ giảng viên hướng dẫn duyệt.");
    }

    // ---------- QT-05: GVHD cho ý kiến rồi Khoa xác nhận, theo mẫu đơn ----------
    public Res requestRename(long id, Body in) {
        var t = rules.memberTopic(id, 2, 3, "Chỉ được xin đổi tên khi đề cương đã được duyệt và trước báo cáo chuyên môn (BC2).");
        String title = in.str("ten_moi"), reason = in.str("ly_do");
        if (title.isEmpty() || reason.isEmpty()) throw ApiException.sai("Vui lòng nhập tên mới và lý do.");
        var han = rules.currentCohort().hanDoiDeTai;
        if (han != null && java.time.LocalDate.now().isAfter(han)) throw ApiException.xungDot("Đã quá hạn xin đổi tên đề tài.");
        if (renames.existsByMaDeTaiAndTrangThaiIn(id, List.of("CHO_GVHD", "CHO_KHOA"))) {
            throw ApiException.xungDot("Đã có một yêu cầu đổi tên đang chờ duyệt.");
        }
        YeuCauDoiDeTai y = new YeuCauDoiDeTai();
        y.maDeTai = id;
        y.tenCu = t.dt().tenDeTai;
        y.tenMoi = title;
        y.lyDo = reason;
        renames.save(y);
        audit.log("XIN_DOI_TEN_DE_TAI", "yeu_cau_doi_de_tai", y.maYc, Map.of("ten_cu", y.tenCu), Map.of("ten_moi", title));
        return Res.ok(Map.of("ma_yc", y.maYc), "Đã gửi yêu cầu đổi tên đề tài (chờ GVHD).");
    }

    public Res decideRename(long id, Body in) {
        me.require("GV", "BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định đồng ý hoặc từ chối.");
        YeuCauDoiDeTai y = renames.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy yêu cầu đổi tên."));
        var t = rules.topic(y.maDeTai);
        String old = y.trangThai;
        if (me.is("GV")) {
            if (!me.id().equals(t.nhom().maGvhd) || !old.equals("CHO_GVHD")) throw ApiException.cam("Yêu cầu này không chờ ý kiến của bạn.");
            y.duyetGvhd = ok;
            y.trangThai = ok ? "CHO_KHOA" : "TU_CHOI";
            audit.log("GVHD_DUYET_DOI_TEN", "yeu_cau_doi_de_tai", id, Map.of("trang_thai", old), Map.of("trang_thai", y.trangThai));
            return Res.ok(ok ? "Đã chuyển yêu cầu lên Khoa." : "Đã từ chối yêu cầu đổi tên.");
        }
        if (!old.equals("CHO_KHOA")) throw ApiException.xungDot("Yêu cầu này chưa đến bước Khoa duyệt hoặc đã được xử lý.");
        y.duyetKhoa = ok;
        y.trangThai = ok ? "DA_DUYET" : "TU_CHOI";
        if (ok) t.dt().tenDeTai = y.tenMoi;
        audit.log("KHOA_DUYET_DOI_TEN", "yeu_cau_doi_de_tai", id, Map.of("ten_cu", y.tenCu), Map.of("ten_moi", y.tenMoi, "trang_thai", y.trangThai));
        return Res.ok(ok ? "Đã duyệt đổi tên đề tài chính thức." : "Đã từ chối yêu cầu đổi tên.");
    }
}
