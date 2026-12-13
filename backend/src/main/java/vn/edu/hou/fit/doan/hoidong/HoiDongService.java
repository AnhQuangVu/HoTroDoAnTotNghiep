package vn.edu.hou.fit.doan.hoidong;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-07 và QT-14: lập, duyệt, xếp phòng hội đồng; nhập điểm và biên bản bảo vệ. */
@Service
@Transactional
public class HoiDongService {
    private static final int RETAKE_DAYS = 45;
    private final HoiDongRepo councils;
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

    public HoiDongService(HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                          BienBanHoiDongRepo minutes, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users,
                          TopicRules rules, AuditService audit, Me me) {
        this.councils = councils;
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
    }

    private HoiDong council(long id) {
        return councils.findById(id).orElseThrow(() -> ApiException.khongThay("Không tìm thấy hội đồng."));
    }

    /** Các hội đồng bảo vệ đề tài đã được xếp vào, theo thứ tự thời gian (bỏ dự thảo bị yêu cầu sửa). */
    private List<HoiDong> defenses(long maDeTai) {
        return slots.findByMaDeTai(maDeTai).stream().map(p -> council(p.maHd))
                .filter(h -> h.loaiHd.equals("BAO_VE") && !h.trangThai.equals("YEU_CAU_SUA"))
                .sorted(Comparator.comparing((HoiDong h) -> h.caHop)).toList();
    }

    private boolean anyFailed(long maDeTai) {
        return rules.memberIds(rules.topic(maDeTai).dt().maNhom).stream()
                .anyMatch(sv -> "KHONG_DAT".equals(rules.score(maDeTai, sv).ketQuaBaoVe));
    }

    /**
     * Còn chờ bảo vệ lần 2 (Phụ lục 20.1, mục 6d, 6e): có sinh viên chưa đạt ở lần 1, và hội đồng lần 2
     * chưa chấm xong hoặc chưa lập nhưng còn trong 45 ngày. Không có lần thứ ba.
     */
    public boolean waitingRetake(long maDeTai) {
        List<HoiDong> all = defenses(maDeTai);
        if (all.isEmpty() || !anyFailed(maDeTai)) return false;
        if (all.size() > 1) return minutes.findByMaHdAndMaDeTai(all.get(1).maHd, maDeTai).isEmpty();
        return !LocalDate.now().isAfter(all.get(0).caHop.toLocalDate().plusDays(RETAKE_DAYS));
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

    /** Thay đổi, bổ sung thành viên khi có lý do khách quan (FR-06.3, Phụ lục 20.1, mục 3b). */
    public Res changeMembers(long id, Body in) {
        me.require("BCN");
        HoiDong h = council(id);
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi lý do thay đổi.");
        List<PhanBoDeTai> assigned = slots.findByMaHd(id);
        if (sheets.existsByMaHd(id) || assigned.stream().anyMatch(x -> minutes.findByMaHdAndMaDeTai(id, x.maDeTai).isPresent())) {
            throw ApiException.xungDot("Hội đồng đã có phiếu chấm hoặc biên bản, không thay thành viên được nữa.");
        }
        List<Map<String, Object>> list = in.list("thanh_vien").stream().map(Body::asMap).toList();
        if (list.size() < 3 || list.size() % 2 == 0) throw ApiException.sai("Hội đồng phải có số thành viên lẻ và tối thiểu 3 giảng viên.");
        Set<String> lecturers = validateMembers(list);
        for (HoiDong other : councils.findByCaHop(h.caHop)) {
            if (other.maHd.equals(h.maHd) || other.trangThai.equals("YEU_CAU_SUA")) continue;
            if (seats.findByMaHd(other.maHd).stream().anyMatch(x -> lecturers.contains(x.maGv))) {
                throw ApiException.xungDot("Có giảng viên đã thuộc hội đồng \"" + other.tenHd + "\" trong cùng ca họp này.");
            }
        }
        for (PhanBoDeTai x : assigned) {
            var t = rules.topic(x.maDeTai);
            boolean uyVien = h.loaiHd.equals("BAO_VE") && list.size() > 3 && list.stream()
                    .anyMatch(m -> Body.text(m.get("ma_gv")).equals(t.nhom().maGvhd) && Body.text(m.get("vai_tro_hd")).equals("UY_VIEN"));
            if (lecturers.contains(t.nhom().maGvhd) && !uyVien) {
                throw ApiException.xungDot("Đề tài \"" + t.dt().tenDeTai + "\" có giảng viên hướng dẫn trong danh sách mới.");
            }
        }
        List<String> before = seats.findByMaHd(id).stream().map(x -> x.maGv + ":" + x.vaiTroHd).toList();
        seats.deleteAll(seats.findByMaHd(id));
        seats.flush();
        for (var m : list) {
            ThanhVienHoiDong seat = new ThanhVienHoiDong();
            seat.maHd = id;
            seat.maGv = Body.text(m.get("ma_gv"));
            seat.vaiTroHd = Body.text(m.get("vai_tro_hd"));
            seats.save(seat);
        }
        audit.log("THAY_DOI_THANH_VIEN_HOI_DONG", "hoi_dong", id, Map.of("thanh_vien", before),
                Map.of("thanh_vien", list, "ly_do", reason));
        return Res.ok("Đã thay đổi thành viên hội đồng.");
    }

    public Res create(Body in) {
        me.require("TBM");
        String name = in.str("ten_hd");
        String kind = in.strOr("loai_hd", "BAO_VE");
        LocalDateTime time;
        try {
            time = LocalDateTime.parse(in.str("ca_hop").replace(' ', 'T'));
        } catch (DateTimeParseException e) {
            throw ApiException.sai("Vui lòng chọn ngày giờ họp.");
        }
        Set<Long> topicIds = new LinkedHashSet<>();
        for (Object v : in.list("de_tai_ids")) {
            if (!Body.isNumber(v)) throw ApiException.sai("Danh sách đề tài không hợp lệ.");
            topicIds.add(Long.parseLong(Body.text(v)));
        }
        List<Map<String, Object>> list = in.list("thanh_vien").stream().map(Body::asMap).toList();
        if (name.isEmpty() || topicIds.isEmpty()) throw ApiException.sai("Vui lòng nhập tên hội đồng và chọn ít nhất 1 đề tài.");
        if (list.size() < 3 || list.size() % 2 == 0) throw ApiException.sai("Hội đồng phải có số thành viên lẻ và tối thiểu 3 giảng viên.");
        if (!List.of("BAO_VE", "BC1", "BC2").contains(kind)) throw ApiException.sai("Loại hội đồng không hợp lệ.");
        Set<String> lecturers = validateMembers(list);

        // Một giảng viên không ngồi hai hội đồng trong cùng ca họp.
        for (HoiDong other : councils.findByCaHop(time)) {
            if (other.trangThai.equals("YEU_CAU_SUA")) continue;
            if (seats.findByMaHd(other.maHd).stream().anyMatch(s -> lecturers.contains(s.maGv))) {
                throw ApiException.xungDot("Có giảng viên đã thuộc hội đồng \"" + other.tenHd + "\" trong cùng ca họp này.");
            }
        }

        // Đề tài đúng giai đoạn, chưa thuộc hội đồng cùng loại; GVHD không chấm nhóm của mình.
        String dept = users.findById(me.id()).orElseThrow().maBoMon;
        String boMon = dept != null ? dept : in.strOr("ma_bo_mon", "CNPM");
        String need = "DU_DK_" + kind;
        for (Long id : topicIds) {
            var t = rules.topic(id);
            String title = "Đề tài \"" + t.dt().tenDeTai + "\"";
            if (!boMon.equals(t.nhom().maBoMon)) throw ApiException.cam(title + " không thuộc bộ môn của bạn.");
            // Bảo vệ lần 2: cả nhóm chưa đạt, hoặc chỉ một số sinh viên chưa đạt ở lần 1.
            boolean retake = kind.equals("BAO_VE")
                    && List.of("CHO_BAO_VE_LAI", "DA_BAO_VE_CHO_SUA").contains(t.dt().trangThaiDeTai) && anyFailed(id);
            if (retake) {
                List<HoiDong> before = defenses(id);
                if (before.size() != 1) throw ApiException.xungDot(title + " đã được xếp bảo vệ lần 2; không tổ chức bảo vệ lần thứ ba.");
                HoiDong first = before.get(0);
                if (!minutes.findByMaHdAndMaDeTai(first.maHd, id).map(x -> x.kyChuTich).orElse(false)) {
                    throw ApiException.xungDot(title + " chưa được Chủ tịch ký chốt biên bản bảo vệ lần 1.");
                }
                if (!time.isAfter(first.caHop) || time.toLocalDate().isAfter(first.caHop.toLocalDate().plusDays(RETAKE_DAYS))) {
                    throw ApiException.xungDot(title + ": bảo vệ lần 2 phải diễn ra trong 45 ngày kể từ lần 1.");
                }
            }
            if (!retake && !need.equals(t.dt().trangThaiDeTai)) throw ApiException.xungDot(title + " chưa ở giai đoạn phù hợp để xếp vào hội đồng này.");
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

    public Res decide(long id, Body in) {
        me.require("BCN");
        boolean ok = in.requireBool("approve", "Thiếu quyết định phê duyệt hoặc yêu cầu sửa.");
        HoiDong h = council(id);
        if (!h.trangThai.equals("CHO_PHE_DUYET")) throw ApiException.xungDot("Hội đồng này không ở trạng thái chờ phê duyệt.");
        h.trangThai = ok ? "DA_DUYET_CHO_CONG_BO" : "YEU_CAU_SUA";
        audit.log(ok ? "PHE_DUYET_HOI_DONG_UC11" : "YEU_CAU_SUA_HOI_DONG", "hoi_dong", id, null, Map.of("trang_thai", h.trangThai));
        return Res.ok(ok ? "Đã phê duyệt hội đồng và lịch, chờ Giáo vụ công bố." : "Đã yêu cầu chỉnh sửa hội đồng.");
    }

    public Res assignRoom(long id, Body in) {
        me.require("GVU"); // Giáo vụ Khoa xếp lịch cho mọi đợt, kể cả BC2
        String room = in.str("phong_hoc");
        if (room.isEmpty()) throw ApiException.sai("Vui lòng nhập phòng học.");
        HoiDong h = council(id);
        if (h.trangThai.equals("YEU_CAU_SUA") || h.trangThai.equals("DA_NHAP_BIEN_BAN") || h.trangThai.equals("DA_DOI_CHIEU_BAN_CUNG")) {
            throw ApiException.xungDot("Hội đồng đang ở trạng thái không xếp phòng được.");
        }
        if (councils.findByCaHopAndPhongHoc(h.caHop, room).stream().anyMatch(x -> x.maHd != id)) {
            throw ApiException.xungDot("Phòng " + room + " đã được sử dụng trong ca họp này.");
        }
        audit.log("XEP_PHONG_UC12", "hoi_dong", id, Collections.singletonMap("phong_hoc", h.phongHoc), Map.of("phong_hoc", room));
        h.phongHoc = room;
        if (h.trangThai.equals("CHO_XEP_PHONG")) h.trangThai = "CHO_PHE_DUYET";
        return Res.ok(h.trangThai.equals("CHO_PHE_DUYET") ? "Đã xếp phòng, chờ Ban Chủ nhiệm Khoa phê duyệt." : "Đã cập nhật phòng.");
    }

    /** Giáo vụ công bố danh sách và lịch sau khi Ban Chủ nhiệm Khoa duyệt. */
    public Res publish(long id) {
        me.require("GVU");
        HoiDong h = council(id);
        if (!h.trangThai.equals("DA_DUYET_CHO_CONG_BO")) throw ApiException.xungDot("Chỉ công bố được hội đồng đã được phê duyệt và chưa công bố.");
        h.trangThai = "DA_CONG_BO";
        audit.log("CONG_BO_LICH_HOI_DONG", "hoi_dong", id, null, Map.of("trang_thai", h.trangThai));
        return Res.ok("Đã công bố lịch hội đồng.");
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
        if (h.loaiHd.equals("BAO_VE") && defenses(maDeTai).stream().anyMatch(x -> x.caHop.isAfter(h.caHop))) {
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

    private boolean isRetake(HoiDong h, long maDeTai) {
        return h.loaiHd.equals("BAO_VE") && defenses(maDeTai).stream().anyMatch(x -> x.caHop.isBefore(h.caHop));
    }

    /** Sinh viên được chấm ở hội đồng này: lần 2 chỉ gồm người chưa đạt ở lần 1 (hoặc đã có phiếu ở lần 2). */
    private List<String> examinees(HoiDong h, long maDeTai, List<String> team) {
        if (!isRetake(h, maDeTai)) return team;
        List<String> graded = seats.findByMaHd(h.maHd).stream().map(m -> m.maGv).toList();
        return team.stream().filter(sv -> "KHONG_DAT".equals(rules.score(maDeTai, sv).ketQuaBaoVe)
                || graded.stream().anyMatch(gv -> sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(h.maHd, gv, maDeTai, sv).isPresent())).toList();
    }

    /** Chủ tịch, Ủy viên tự ghi điểm của mình: {scores:{ma_sv:điểm}} (chức năng 6.1). */
    public Res myScores(long maHd, long maDeTai, Body in) {
        me.require("GV");
        HoiDong h = council(maHd);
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
        HoiDong h = council(maHd);
        List<ThanhVienHoiDong> board = seats.findByMaHd(maHd);
        if (board.stream().noneMatch(m -> m.vaiTroHd.equals("THU_KY") && m.maGv.equals(me.id()))) {
            throw ApiException.cam("Chỉ Thư ký hội đồng mới được nhập điểm và lập biên bản.");
        }
        PhanBoDeTai slot = openSlot(h, maDeTai);
        var t = rules.topic(maDeTai);
        boolean retake = isRetake(h, maDeTai);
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
            // Vắng không phép: A22 = 0. Không đủ điều kiện bảo vệ (mục 5): điểm 0.
            BigDecimal a22 = vang || !ok ? BigDecimal.ZERO
                    : TopicRules.round1(pb.add(avg).divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP));
            d.diemTbcHd = avg;
            d.a22_55 = a22;
            d.vangBaoVe = vang;
            d.diemTongKet = !ok ? BigDecimal.ZERO : TopicRules.round1(part(d.a11_5, w(), "a11", "0.05")
                    .add(part(d.a12_10, w(), "a12", "0.10")).add(part(d.a13_15, w(), "a13", "0.15"))
                    .add(part(d.a14_15, w(), "a14", "0.15")).add(part(a22, w(), "a22", "0.55")));
            BigDecimal passScore = new BigDecimal(Body.text(w().getOrDefault("pass_score", "4.0")));
            d.ketQuaBaoVe = !ok || Boolean.parseBoolean(Body.text(failed.get(sv))) || d.diemTongKet.compareTo(passScore) < 0 ? "KHONG_DAT" : "DAT";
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
        HoiDong h = council(maHd);
        if (!b.kyChuTich) throw ApiException.xungDot("Chủ tịch hội đồng chưa ký chốt biên bản này.");
        b.giaoVuDoiChieuBanCung = true;
        // Hội đồng chỉ khóa nhập điểm khi mọi đề tài đã có biên bản và đã đối chiếu.
        boolean all = slots.findByMaHd(maHd).stream()
                .allMatch(p -> minutes.findByMaHdAndMaDeTai(maHd, p.maDeTai).map(x -> x.giaoVuDoiChieuBanCung).orElse(false));
        if (all) h.trangThai = "DA_DOI_CHIEU_BAN_CUNG";
        audit.log("DOI_CHIEU_BAN_CUNG_UC16", "bien_ban_hoi_dong", maHd + "-" + maDeTai, null, Map.of("giao_vu_doi_chieu_ban_cung", true));
        return Res.ok("Đã đối chiếu biên bản bản cứng.");
    }

    /** Hoãn bảo vệ: rút đề tài khỏi hội đồng khi chưa có điểm, biên bản. */
    public Res postpone(long maHd, long maDeTai, Body in) {
        me.require("BCN");
        String reason = in.str("ly_do");
        if (reason.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ lý do hoãn bảo vệ.");
        PhanBoDeTai slot = slots.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.khongThay("Đề tài không thuộc hội đồng này."));
        if (minutes.findByMaHdAndMaDeTai(maHd, maDeTai).isPresent() || sheets.existsByMaHdAndMaDeTai(maHd, maDeTai)) {
            throw ApiException.xungDot("Hội đồng đã nhập điểm/biên bản cho đề tài này, không thể hoãn.");
        }
        slots.delete(slot);
        audit.log("HOAN_BAO_VE", "phan_bo_de_tai_hoi_dong", maHd + ":" + maDeTai, null, Map.of("ly_do", reason));
        return Res.ok("Đã rút đề tài khỏi hội đồng. Đề tài quay lại danh sách chờ xếp hội đồng.");
    }
}
