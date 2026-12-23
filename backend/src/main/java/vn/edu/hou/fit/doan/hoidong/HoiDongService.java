package vn.edu.hou.fit.doan.hoidong;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Phân hệ 5 Quản lý hội đồng: 5.1 lập, 5.2 phân bổ đề tài, 5.3 kiểm tra trùng, 5.4 duyệt, 5.5 xếp phòng, 5.6 công bố. */
@Service
@Transactional
public class HoiDongService {
    private static final int RETAKE_DAYS = 45;
    private final HoiDongRepo councils;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final NguoiDungRepo users;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public HoiDongService(HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                          BienBanHoiDongRepo minutes, NguoiDungRepo users,
                          TopicRules rules, AuditService audit, Me me) {
        this.councils = councils;
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.users = users;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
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
        String lyDo = ok ? "" : in.lyDoTraLai("Trưởng bộ môn lập lại hội đồng");
        h.trangThai = ok ? "DA_DUYET_CHO_CONG_BO" : "YEU_CAU_SUA";
        audit.log(ok ? "PHE_DUYET_HOI_DONG_UC11" : "YEU_CAU_SUA_HOI_DONG", "hoi_dong", id, null, Map.of("trang_thai", h.trangThai, "ly_do", lyDo));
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
        if (councils.findByCaHopAndPhongHoc(h.caHop, room).stream().anyMatch(x -> x.maHd != id && !x.trangThai.equals("YEU_CAU_SUA"))) {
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

    public boolean isRetake(HoiDong h, long maDeTai) {
        return h.loaiHd.equals("BAO_VE") && defenses(maDeTai).stream().anyMatch(x -> x.caHop.isBefore(h.caHop));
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
