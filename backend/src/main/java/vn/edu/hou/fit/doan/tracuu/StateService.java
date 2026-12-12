package vn.edu.hou.fit.doan.tracuu;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Dữ liệu cho giao diện, thu hẹp theo vai trò, và tra cứu các đợt cũ. */
@Service
@Transactional(readOnly = true)
public class StateService {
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

    public StateService(ObjectMapper json, NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, BoMonRepo departments,
                        DotDoAnRepo cohorts, DonBm01Repo petitions, NhomSvRepo groups, ThanhVienNhomRepo members,
                        NguyenVongRepo wishes, DeTaiRepo topics, LichSuTaiLieuRepo history, NopSanPhamDotRepo submissions,
                        YeuCauDoiDeTaiRepo renames, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, HoSoBaoVeRepo dossiers,
                        HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                        BienBanHoiDongRepo minutes, XacNhanChinhSuaRepo corrections, DiemHocPhanRepo scores, NhatKyRepo logs,
                        TopicRules rules, Me me) {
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



    public Map<String, Object> state() {
        throw new UnsupportedOperationException("TODO: state");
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

    public List<Map<String, Object>> cohortList() {
        me.require("ADMIN", "BCN", "GVU", "TBM");
        List<Map<String, Object>> out = new ArrayList<>();
        for (DotDoAn d : cohorts.findAllByOrderByNgayBatDauDesc()) {
            Map<String, Object> m = asMap(d);
            m.remove("cau_hinh_trong_so_json");
            m.put("la_dot_hien_tai", out.isEmpty());
            m.put("thong_ke", stats(d));
            out.add(m);
        }
        return out;
    }
}
