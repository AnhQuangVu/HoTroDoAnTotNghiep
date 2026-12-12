package vn.edu.hou.fit.doan.hoidong;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
        int needRank = Map.of("BC1", 2, "BC2", 3, "BAO_VE", 5).get(kind);
        for (Long id : topicIds) {
            var t = rules.topic(id);
            String title = "Đề tài \"" + t.dt().tenDeTai + "\"";
            if (!boMon.equals(t.nhom().maBoMon)) throw ApiException.cam(title + " không thuộc bộ môn của bạn.");
            if (TopicRules.rank(t.dt()) != needRank) throw ApiException.xungDot(title + " chưa ở giai đoạn phù hợp để xếp vào hội đồng này.");
            if (lecturers.contains(t.nhom().maGvhd)) {
                throw ApiException.xungDot(title + " có giảng viên hướng dẫn trong hội đồng. Hãy bỏ giảng viên đó khỏi hội đồng hoặc bỏ đề tài ra.");
            }
            // Dự thảo bị yêu cầu sửa được lập lại: bỏ đề tài khỏi dự thảo cũ.
            slots.findByMaDeTai(id).stream().filter(p -> council(p.maHd).trangThai.equals("YEU_CAU_SUA")).forEach(slots::delete);
            if (slots.findByMaDeTai(id).stream().map(p -> council(p.maHd))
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
        return Res.ok(Map.of("ma_hd", h.maHd), "Đã lập danh sách hội đồng, chờ Giáo vụ Khoa xếp phòng.");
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

    /** Thư ký nhập điểm từng thành viên: {scores:{ma_sv:{ma_gv:điểm}}, vang_bao_ve:{ma_sv:true}}. */
    public Res submitScores(long maHd, long maDeTai, Body in) {
        me.require("GV");
        HoiDong h = council(maHd);
        if (!h.loaiHd.equals("BAO_VE")) throw ApiException.khongThay("Không tìm thấy hội đồng bảo vệ.");
        if (!List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN").contains(h.trangThai)) {
            throw ApiException.xungDot("Hội đồng chưa công bố lịch hoặc biên bản đã được đối chiếu nên không nhập/sửa điểm được.");
        }
        List<ThanhVienHoiDong> board = seats.findByMaHd(maHd);
        if (board.stream().noneMatch(m -> m.vaiTroHd.equals("THU_KY") && m.maGv.equals(me.id()))) {
            throw ApiException.cam("Chỉ Thư ký hội đồng mới được nhập điểm và lập biên bản.");
        }
        PhanBoDeTai slot = slots.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.khongThay("Đề tài này không thuộc hội đồng đang chọn."));
        var t = rules.topic(maDeTai);
        List<String> team = rules.memberIds(t.dt().maNhom);
        Map<String, Object> scores = in.map("scores");
        Map<String, Object> absent = in.map("vang_bao_ve");
        for (String sv : team) {
            if (Boolean.parseBoolean(Body.text(absent.get(sv)))) continue;
            for (var m : board) {
                if (!Body.isNumber(Body.asMap(scores.get(sv)).get(m.maGv))) {
                    throw ApiException.sai("Vui lòng nhập đủ điểm của từng thành viên hội đồng cho mọi sinh viên có mặt (thang 0–10).");
                }
            }
        }
        Map<String, Object> w = rules.currentCohort().cauHinhTrongSoJson;

        for (String sv : team) {
            boolean vang = Boolean.parseBoolean(Body.text(absent.get(sv)));
            DiemHocPhan d = rules.editableScore(maDeTai, sv);
            BigDecimal sum = BigDecimal.ZERO;
            if (!vang) {
                for (var m : board) {
                    BigDecimal v = Body.score(Body.asMap(scores.get(sv)).get(m.maGv));
                    sum = sum.add(v);
                    PhieuChamHoiDong p = sheets.findByMaHdAndMaGvAndMaDeTaiAndMaSv(maHd, m.maGv, maDeTai, sv).orElseGet(PhieuChamHoiDong::new);
                    p.maHd = maHd;
                    p.maGv = m.maGv;
                    p.maDeTai = maDeTai;
                    p.maSv = sv;
                    p.diemCaNhan = v;
                    sheets.save(p);
                }
            }
            BigDecimal avg = vang ? BigDecimal.ZERO : sum.divide(BigDecimal.valueOf(board.size()), 2, RoundingMode.HALF_UP);
            BigDecimal pb = reviews.findByMaDeTaiAndLoaiPhieu(maDeTai, "BM08_GVPB")
                    .flatMap(n -> reviewScores.findByMaNxAndMaSv(n.maNx, sv)).map(x -> x.diemPhanBien).orElse(avg);
            BigDecimal a22 = vang ? BigDecimal.ZERO : pb.add(avg).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            d.diemTbcHd = avg;
            d.a22_55 = a22;
            d.vangBaoVe = vang;
            d.diemTongKet = part(d.a11_5, w, "a11", "0.05").add(part(d.a12_10, w, "a12", "0.10"))
                    .add(part(d.a13_15, w, "a13", "0.15")).add(part(d.a14_15, w, "a14", "0.15"))
                    .add(part(a22, w, "a22", "0.55")).setScale(2, RoundingMode.HALF_UP);
        }

        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai).orElseGet(BienBanHoiDong::new);
        b.maHd = maHd;
        b.maDeTai = maDeTai;
        b.noiDungHoiDap = in.str("noi_dung_hoi_dap");
        b.yeuCauChinhSua = in.str("yeu_cau_chinh_sua");
        b.kyThuKy = true;
        b.kyChuTich = true;
        minutes.save(b);
        slot.ketLuanHd = "DAT_CHO_SUA";
        h.trangThai = "DA_NHAP_BIEN_BAN";
        t.dt().trangThaiDeTai = "DA_BAO_VE_CHO_SUA";
        audit.log("NHAP_DIEM_HOI_DONG", "phieu_cham_hoi_dong", maHd + "-" + maDeTai, null, Map.of("so_sv", team.size()));
        return Res.ok("Đã lưu phiếu chấm hội đồng, biên bản và cập nhật điểm A22.");
    }

    private static BigDecimal part(BigDecimal score, Map<String, Object> weights, String key, String def) {
        Object w = weights == null ? null : weights.get(key);
        return (score == null ? BigDecimal.ZERO : score).multiply(new BigDecimal(w == null ? def : String.valueOf(w)));
    }

    public Res verifyMinutes(long maHd, long maDeTai) {
        me.require("GVU");
        BienBanHoiDong b = minutes.findByMaHdAndMaDeTai(maHd, maDeTai)
                .orElseThrow(() -> ApiException.xungDot("Thư ký hội đồng chưa lập biên bản cho đề tài này."));
        HoiDong h = council(maHd);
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
