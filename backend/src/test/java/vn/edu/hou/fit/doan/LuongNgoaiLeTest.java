package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hou.fit.doan.tracuu.ReminderService;
import vn.edu.hou.fit.doan.tracuu.ReminderService.Thu;

/** Các tình huống ngoại lệ: thôi làm giữa chừng, nhóm thiếu người, hội đồng vắng người, ngày họp đã qua, khóa sổ, bảo vệ lần 2. Cần cơ sở dữ liệu trống riêng. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongNgoaiLeTest {
    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
        r.add("app.ai.base-url", () -> "");
        r.add("app.smtp.host", () -> "");
    }

    private static final String A = "24N1", B = "24N2", C = "24N3", D = "24N4";
    private final List<Thu> thu = new CopyOnWriteArrayList<>();
    private volatile boolean hong;

    @MockitoBean ReminderService mail;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired vn.edu.hou.fit.doan.domain.NhomSvRepo nhomRepo;
    private String a, hd, ct, tbm, bcn, gvu;

    private String login(String id, String role) throws Exception {
        return send(null, 200, "/auth/login", Map.of("identity", id, "password", "123456", "role", role)).at("/data/token").asText();
    }

    private JsonNode send(String token, int status, String path, Object body) throws Exception {
        var req = post("/api" + path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        var res = mvc.perform(req).andReturn().getResponse();
        String text = res.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(status, res.getStatus(), path + " " + text);
        return json.readTree(text);
    }

    private String email(String ma) { return db.queryForObject("SELECT email FROM nguoi_dung WHERE ma_nd = ?", String.class, ma); }

    private void state(String s) { db.update("UPDATE de_tai SET trang_thai_de_tai = ? WHERE ma_de_tai = 930", s); }

    /** Chờ luồng gửi thư rồi kiểm tra đúng người nhận; trả về nội dung mọi thư. */
    private String nhan(String... ma) throws Exception {
        Set<String> can = new TreeSet<>();
        for (String m : ma) can.add(email(m));
        for (int i = 0; i < 100 && thu.size() < ma.length; i++) Thread.sleep(50);
        Thread.sleep(150); // có thư thừa thì cũng kịp thấy
        assertEquals(can, new TreeSet<>(thu.stream().map(Thu::to).toList()));
        assertEquals(ma.length, thu.size());
        StringBuilder b = new StringBuilder();
        thu.forEach(t -> b.append(t.subject()).append('\n').append(t.text()).append('\n'));
        thu.clear();
        return b.toString();
    }

    private void tc(String cot, Object gt, String ma) { db.update("UPDATE nguoi_dung SET " + cot + " = ? WHERE ma_nd = ?", gt, ma); }

    private String dk(String ma) { return db.queryForObject("SELECT dk_trang_thai FROM nguoi_dung WHERE ma_nd = ?", String.class, ma); }

    private String tin(JsonNode r) { return r.get("message").asText(); }

    private JsonNode deTai(String token) throws Exception {
        String t = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/state").header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        for (JsonNode x : json.readTree(t).at("/data/de_tai")) if (x.get("ma_de_tai").asInt() == 930) return x;
        return null;
    }

    private void hoiDong(String loai, String trangThai, int sauNgay) {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, phong_hoc, trang_thai) VALUES (930,'DOT-2026-1','CNPM','HD ngoai le',?,CURRENT_DATE + ? + time '00:01','P.1',?)", loai, sauNgay, trangThai);
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (930,930,1)");
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (930,'GV_TUAN','CHU_TICH'),(930,'GV_HA','THU_KY'),(930,'GV_NAM','UY_VIEN')");
    }

    private void phieu(String gv, String sv) { db.update("INSERT INTO phieu_cham_hoi_dong (ma_hd, ma_gv, ma_de_tai, ma_sv, diem_ca_nhan) VALUES (930,?,930,?,8)", gv, sv); }

    private int soPhieu() { return db.queryForObject("SELECT count(*) FROM phieu_cham_hoi_dong WHERE ma_hd = 930", Integer.class); }

    private static Map<String, Object> thanhVien(String ct, String tk, String uv) {
        return Map.of("ly_do", "Vang", "thanh_vien", List.of(Map.of("ma_gv", ct, "vai_tro_hd", "CHU_TICH"), Map.of("ma_gv", tk, "vai_tro_hd", "THU_KY"), Map.of("ma_gv", uv, "vai_tro_hd", "UY_VIEN")));
    }

    @BeforeAll
    void nguoi() throws Exception {
        for (String x : List.of(A, B, C, D)) {
            db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash) SELECT ?, ?, ?, mat_khau_hash FROM nguoi_dung WHERE ma_nd = 'GVU01'", x, "Ban " + x, x + "@example.test");
            db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES (?,'SV')", x);
        }
        db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash, ma_bo_mon) VALUES ('24NGV','Giang vien thay','24ngv@example.test','!','CNPM')");
        db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES ('24NGV','GV')");
        a = login(A, "SV");
        hd = login("GV_DUNG", "GV");
        ct = login("GV_TUAN", "GV");
        tbm = login("GV_TBM", "TBM");
        bcn = login("BCN01", "BCN");
        gvu = login("GVU01", "GVU");
    }

    @BeforeEach
    void reset() throws Exception {
        for (String t : List.of("don_hoan_bao_ve", "ket_qua_tung_buoi", "phieu_cham_hoi_dong", "bien_ban_hoi_dong", "phan_bo_de_tai_hoi_dong", "xac_nhan_chinh_sua_bm11", "nhan_xet_bm07_bm08",
                "yeu_cau_doi_de_tai", "ho_so_bao_ve_bm09", "lich_su_tai_lieu", "nop_san_pham_dot", "diem_hoc_phan_sv", "de_tai")) db.update("DELETE FROM " + t + " WHERE ma_de_tai >= 930");
        db.update("DELETE FROM hoi_dong WHERE ma_hd >= 930");
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv LIKE '24N%'");
        db.update("DELETE FROM nhom_sv WHERE ma_nhom >= 930 OR ma_nhom NOT IN (SELECT ma_nhom FROM thanh_vien_nhom)");
        db.update("UPDATE dot_do_an SET han_nop_bc1 = CURRENT_DATE + 5, han_doi_de_tai = CURRENT_DATE + 5 WHERE ma_dot = 'DOT-2026-1'");
        db.update("UPDATE nguoi_dung SET dk_ma_dot = 'DOT-2026-1', dk_trang_thai = 'DA_DUYET', dk_ghi_chu = NULL, dk_gvhd_nguyen_vong = NULL WHERE ma_nd LIKE '24N%'");
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (930,'DOT-2026-1','CNPM','Nhom ngoai le','GV_DUNG','DA_PHAN_GVHD')");
        for (String x : List.of(A, B, C)) db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (930,'DOT-2026-1',?,?)", x, x.equals(A));
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (930,930,'DATN','De tai ngoai le',true,'DANG_THUC_HIEN')");
        for (String x : List.of(A, B, C)) db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv) VALUES (930,?)", x);
        Thread.sleep(300); // thư của kiểm thử trước gửi ở luồng khác, có thể đến muộn
        thu.clear();
        when(mail.configured()).thenReturn(true);
        when(mail.sendMails(any())).thenAnswer(i -> {
            List<Thu> l = i.getArgument(0);
            thu.addAll(l);
            return Collections.nCopies(l.size(), true);
        });
    }

    private String chuong(String token) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/notifications").header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void hoanDeTaiCuoiKhiDeTaiKhacDaDoiChieu() throws Exception {
        state("DU_DK_BC1");
        hoiDong("BC1", "DA_NHAP_BIEN_BAN", 0);
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, trang_thai_nhom) VALUES (931,'DOT-2026-1','CNPM','Nhom khac','DA_PHAN_GVHD')");
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (931,931,'DATN','Da cham xong',true,'DA_CHAM_BC1')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (930,931,2)");
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, noi_dung_hoi_dap, ky_thu_ky, ky_chu_tich, giao_vu_doi_chieu_ban_cung) VALUES (930,931,'x',true,true,true)");
        send(bcn, 409, "/councils/930/topics/931/postpone", Map.of("ly_do", "x"));
        send(bcn, 200, "/councils/930/topics/930/postpone", Map.of("ly_do", "Chu tich om"));
        assertEquals("DA_DOI_CHIEU_BAN_CUNG", db.queryForObject("SELECT trang_thai FROM hoi_dong WHERE ma_hd = 930", String.class));
        assertTrue(chuong(ct).contains("Hoãn phần họp của một đề tài"));
        nhan(A, B, C, "GV_DUNG", "GV_TUAN", "GV_HA", "GV_NAM", "GV_TBM");
    }

    @Test
    void donXetRiengKhepLaiKhiKhongCanNua() throws Exception {
        String d = login(D, "SV"), tt = "SELECT trang_thai FROM don_bm01 WHERE ma_sv = '" + D + "'";
        db.update("DELETE FROM don_bm01 WHERE ma_sv = ?", D);
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = CURRENT_DATE + 5 WHERE ma_dot = 'DOT-2026-1'");
        tc("dk_trang_thai", "KHONG_DU_DK", D);
        long don = json.readTree(send(d, 200, "/bm01", Map.of("ly_do", "Xin xet")).toString()).at("/data/ma_bm01").asLong();
        send(gvu, 200, "/course-registration/" + D + "/withdraw", Map.of("ly_do", "Nghi hoc"));
        assertEquals("DA_KHEP", db.queryForObject(tt, String.class));
        send(bcn, 409, "/bm01/" + don + "/decide", Map.of("approve", true));
        tc("dk_trang_thai", "KHONG_DU_DK", D);
        send(d, 200, "/bm01", Map.of("ly_do", "Xin lai")); // ghi nhầm thì nộp lại được
        send(d, 409, "/bm01", Map.of("ly_do", "Lan nua"));
        tc("dk_trang_thai", "DU_DK", D);
        send(bcn, 200, "/course-registration/approve", Map.of("ma_sv", D, "approve", true));
        assertEquals("DA_KHEP", db.queryForObject(tt, String.class));
        assertEquals(1, db.queryForObject("SELECT count(*) FROM nhat_ky_he_thong WHERE hanh_dong = 'KHEP_DON_XET_RIENG'", Integer.class), "chỉ báo khi được duyệt, thôi làm đã có thư riêng");
        db.update("DELETE FROM don_bm01 WHERE ma_sv = ?", D);
    }

    @Test
    void banCuoiCungThoiLamThiGiaiTheNhom() throws Exception {
        for (String t : List.of("diem_hoc_phan_sv", "de_tai")) db.update("DELETE FROM " + t + " WHERE ma_de_tai = 930");
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_nhom = 930 AND ma_sv <> ?", A);
        assertTrue(tin(send(gvu, 200, "/course-registration/" + A + "/withdraw", Map.of("ly_do", "Rieng tu"))).contains("đã giải thể"));
        String t = nhan(A, "GV_DUNG");
        assertTrue(t.contains("Nhóm đã giải thể: Nhom ngoai le") && !t.contains("Rieng tu"), t);
    }

    @Test
    void banCuoiCungDaCoDeTaiThoiLamThiDungDeTai() throws Exception {
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_nhom = 930 AND ma_sv <> ?", A);
        db.update("DELETE FROM diem_hoc_phan_sv WHERE ma_de_tai = 930 AND ma_sv <> ?", A);
        state("DU_DK_BC1");
        hoiDong("BC1", "DA_CONG_BO", 3);
        db.update("UPDATE de_tai SET ma_gvpb = '24NGV' WHERE ma_de_tai = 930");
        db.update("INSERT INTO yeu_cau_doi_de_tai (ma_de_tai, ten_cu, ten_moi, ly_do, trang_thai) VALUES (930,'x','y','z','CHO_KHOA')");
        assertTrue(tin(send(gvu, 200, "/course-registration/" + A + "/withdraw", Map.of("ly_do", "Rieng tu"))).contains("đề tài đã dừng"));
        String t = nhan(A, "GV_DUNG", "24NGV", "GV_TUAN", "GV_HA", "GV_NAM");
        assertTrue(t.contains("đề tài đã dừng") && !t.contains("Rieng tu"), t);
        assertEquals("THOI_LAM|0|0|TU_CHOI", db.queryForObject("SELECT concat_ws('|', trang_thai_de_tai, (SELECT count(*) FROM phan_bo_de_tai_hoi_dong WHERE ma_de_tai = 930), "
                + "(SELECT count(*) FROM thanh_vien_nhom WHERE ma_nhom = 930), (SELECT trang_thai FROM yeu_cau_doi_de_tai WHERE ma_de_tai = 930)) FROM de_tai WHERE ma_de_tai = 930", String.class));
        assertTrue(chuong(ct).contains("vì không còn ai làm"));
        assertEquals("THOI_LAM", deTai(gvu).get("trang_thai_de_tai").asText());
        send(gvu, 409, "/groups/930/add-member", Map.of("ma_sv", D));
        assertEquals(0L, nhomRepo.demTrongDot("DOT-2026-1", "GV_DUNG", 0L), "không tính vào định mức");
        // ghi nhầm thì vẫn rà soát lại được để xếp nhóm khác
        send(gvu, 200, "/course-registration/" + A + "/review", Map.of("eligible", true));
    }

    @Test
    void khaiKhacGiangVienVanLapTayDuoc() throws Exception {
        for (String t : List.of("diem_hoc_phan_sv", "de_tai")) db.update("DELETE FROM " + t + " WHERE ma_de_tai = 930");
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_nhom = 930");
        tc("dk_gvhd_nguyen_vong", "Trần Tiến Dũng", A);
        tc("dk_gvhd_nguyen_vong", "Phan Hải Nam", B);
        send(gvu, 200, "/groups", Map.of("members", List.of(A, B, C), "ma_truong_nhom", A, "ma_bo_mon", "CNPM", "nv1", "GV_DUNG"));
    }

    @Test
    void ghiNhanThoiLam() throws Exception {
        String W = "/course-registration/" + B + "/withdraw";
        db.update("UPDATE diem_hoc_phan_sv SET a13_15 = 7 WHERE ma_sv = ?", B);
        send(bcn, 403, W, Map.of("ly_do", "x"));
        send(gvu, 422, W, Map.of());
        send(gvu, 409, "/course-registration/" + A + "/withdraw", Map.of("ly_do", "Nghi hoc")); // nhóm trưởng: đổi trước
        assertTrue(tin(send(gvu, 200, W, Map.of("ly_do", "Chuyen rieng"))).contains("còn 2 thành viên"));
        assertFalse(nhan(A, B, C, "GV_DUNG").contains("Chuyen rieng"), "lý do riêng không gửi cho cả nhóm");
        assertEquals("THOI_LAM", dk(B));
        assertEquals(0, db.queryForObject("SELECT (SELECT count(*) FROM thanh_vien_nhom WHERE ma_sv = ?) + (SELECT count(*) FROM diem_hoc_phan_sv WHERE ma_sv = ?)", Integer.class, B, B));
        assertTrue(db.queryForObject("SELECT du_lieu_cu_json::text FROM nhat_ky_he_thong WHERE hanh_dong = 'THOI_LAM_DO_AN' ORDER BY ma_log DESC LIMIT 1", String.class).contains("7"), "điểm cũ còn trong nhật ký");
        send(gvu, 409, W, Map.of("ly_do", "x"));
        // ghi nhầm thì rà soát lại được
        send(gvu, 200, "/course-registration/" + B + "/review", Map.of("eligible", true));
        assertEquals("DU_DK", dk(B));
        // đang chấm dở thì chưa ghi nhận được; đã bảo vệ thì thôi
        hoiDong("BC1", "DA_CONG_BO", 0);
        phieu("GV_NAM", C);
        send(gvu, 409, "/course-registration/" + C + "/withdraw", Map.of("ly_do", "x"));
        state("DA_BAO_VE_CHO_SUA");
        send(gvu, 409, "/course-registration/" + C + "/withdraw", Map.of("ly_do", "x"));
    }

    @Test
    void nhomThieuNguoiBiChanTuBuocDuyetDeCuong() throws Exception {
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv = ?", C);
        state("CHO_SUA_DE_CUONG");
        assertTrue(tin(send(a, 409, "/topics/930/resubmit-outline", Map.of("de_cuong_bm03_url", "/api/files/a.pdf"))).contains("chưa đủ tối thiểu 3"));
        state("MOI_DANG_KY");
        send(hd, 409, "/topics/930/approve-outline", Map.of("approve", true));
        send(gvu, 200, "/groups/930/add-member", Map.of("ma_sv", C));
        nhan(A, B, C, "GV_DUNG");
        send(hd, 200, "/topics/930/approve-outline", Map.of("approve", true));
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv = ?", C);
        assertTrue(tin(send(bcn, 409, "/topics/930/approve-topic", Map.of("approve", true))).contains("trả lại đề tài"));
    }

    @Test
    void khoaTraLaiThiVeBuocRaSoat() throws Exception {
        tc("dk_trang_thai", "DU_DK", D);
        send(bcn, 200, "/course-registration/approve", Map.of("ma_sv", D, "approve", false, "ghi_chu", "Con no mon"));
        assertEquals("CHO_RA_SOAT", dk(D));
        tc("so_tc_tich_luy", 200, D);
        tc("mon_bat_buoc_ok", true, D);
        assertTrue(send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 100, "so_tc_cu_nhan", 100)).toString().contains("Khoa trả lại: Con no mon"));
        assertEquals("CHO_RA_SOAT", dk(D), "máy không tự xóa ý kiến của Khoa");
    }

    @Test
    void hoiDongVangNguoiKhiDaChamDo() throws Exception {
        state("DU_DK_BC1");
        hoiDong("BC1", "DA_CONG_BO", 0);
        phieu("GV_NAM", A);
        phieu("GV_TUAN", A);
        // Chủ tịch vắng: ủy viên cũ lên thay, đổi chỗ với người mới
        send(bcn, 200, "/councils/930/members", thanhVien("GV_NAM", "GV_HA", "24NGV"));
        assertEquals(1, soPhieu(), "chỉ bỏ phiếu của người ra khỏi hội đồng");
        String t = thu.stream().filter(x -> x.to().equals(email("GV_TUAN"))).map(Thu::text).findFirst().orElse("");
        for (int i = 0; i < 40 && t.isEmpty(); i++) { Thread.sleep(50); t = thu.stream().filter(x -> x.to().equals(email("GV_TUAN"))).map(Thu::text).findFirst().orElse(""); }
        assertTrue(t.contains("không phải dự họp"), t);
        assertTrue(chuong(ct).contains("không còn trong hội đồng này"), "người bị thay thấy trên chuông");
        send(bcn, 200, "/councils/930/members", thanhVien("GV_HA", "GV_NAM", "24NGV")); // đổi chỗ Chủ tịch và Thư ký
        Thread.sleep(300);
        thu.clear();
        send(bcn, 200, "/councils/930/topics/930/postpone", Map.of("ly_do", "Chu tich om"));
        t = nhan(A, B, C, "GV_DUNG", "GV_HA", "GV_NAM", "24NGV", "GV_TBM");
        assertTrue(t.contains("Hoãn báo cáo BC1") && !t.contains("Hoãn bảo vệ"), t);
        assertEquals(0, soPhieu());
        assertEquals("DU_DK_BC1", deTai(tbm).get("trang_thai_de_tai").asText());
    }

    @Test
    void khongChoDuPhaiCoLyDoVaDongYKhiHetHan() throws Exception {
        send(hd, 422, "/topics/930/gate", Map.of("moc", "BC1", "approve", false, "khong_cho_du", true));
        db.update("UPDATE dot_do_an SET han_nop_bc1 = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
        assertTrue(tin(send(hd, 200, "/topics/930/gate", Map.of("moc", "BC1", "approve", true))).contains("gia hạn"));
        assertTrue(nhan(A, B, C).contains("gia hạn"));
    }

    @Test
    void ketLuanCuaGiaoVuKhongBiPhieuXoa() throws Exception {
        state("KHONG_DU_DK");
        db.update("UPDATE de_tai SET dk_bao_ve_qt10 = 2 WHERE ma_de_tai = 930");
        Map<String, Object> diem = Map.of("a11", 8, "a12", 8);
        send(hd, 409, "/topics/930/reviews", Map.of("loai_phieu", "BM07_GVHD", "noi_dung_nhan_xet", "Tot", "ket_luan_cho_bao_ve", true, "diem_hd", Map.of(A, diem, B, diem, C, diem)));
        assertEquals("KHONG_DU_DK", deTai(gvu).get("trang_thai_de_tai").asText());
    }

    @Test
    void ngayHopDaQuaThiKhongDuyetKhongCongBo() throws Exception {
        state("DU_DK_BC1");
        hoiDong("BC1", "CHO_PHE_DUYET", -1);
        send(bcn, 409, "/councils/930/decide", Map.of("approve", true));
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_DUYET_CHO_CONG_BO' WHERE ma_hd = 930");
        send(gvu, 409, "/councils/930/publish", Map.of());
        send(bcn, 409, "/councils/930/decide", Map.of("approve", true));
        send(bcn, 200, "/councils/930/decide", Map.of("approve", false, "ly_do", "Chon ngay khac"));
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_DUYET_CHO_CONG_BO', ca_hop = CURRENT_DATE + 3 WHERE ma_hd = 930");
        send(bcn, 409, "/councils/930/decide", Map.of("approve", false, "ly_do", "x")); // còn kịp thì đã duyệt là xong
        send(gvu, 200, "/councils/930/publish", Map.of());
    }

    @Test
    void doiTenTrung() throws Exception {
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, trang_thai_nhom) VALUES (931,'DOT-2026-1','CNPM','Nhom khac','DA_PHAN_GVHD')");
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (931,931,'DATN','Quan ly thu vien',true,'DANG_THUC_HIEN')");
        send(a, 422, "/topics/930/rename", Map.of("ten_moi", " de tai  NGOAI le", "ly_do", "x"));
        assertTrue(tin(send(a, 200, "/topics/930/rename", Map.of("ten_moi", "QUAN  ly thu vien ", "ly_do", "x"))).contains("Nhom khac"));
        String t = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/state").header("Authorization", "Bearer " + hd)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(json.readTree(t).at("/data/yeu_cau_doi_de_tai").findValuesAsText("nhom_trung_ten").stream().anyMatch(x -> x.contains("Nhom khac")));
    }

    @Test
    void hoiDongHoanKhongMatLuotCuaSinhVien() throws Exception {
        state("DU_DK_BAO_VE");
        hoiDong("BAO_VE", "DA_CONG_BO", 1);
        send(a, 200, "/councils/930/topics/930/postpone-request", Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/930/topics/930/postpone", Map.of("ly_do", "Chu tich om"));
        nhan(A, B, C, "GV_DUNG", "GV_TUAN", "GV_HA", "GV_NAM", "GV_TBM");
        assertEquals("HOI_DONG_HOAN", db.queryForObject("SELECT trang_thai FROM don_hoan_bao_ve WHERE ma_sv = ?", String.class, A));
        assertEquals("[]", deTai(gvu).get("sv_hoan_bao_ve").toString());
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, phong_hoc, trang_thai) VALUES (931,'DOT-2026-1','CNPM','HD buoi sau','BAO_VE',CURRENT_DATE + 3,'P.1','DA_CONG_BO')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (931,930,1)");
        send(a, 200, "/councils/931/topics/930/postpone-request", Map.of("ly_do", "Om that"));
    }

    @Test
    void hanBaoVeLan2() throws Exception {
        state("CHO_BAO_VE_LAI");
        hoiDong("BAO_VE", "DA_NHAP_BIEN_BAN", -10);
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, noi_dung_hoi_dap, ky_thu_ky, ky_chu_tich) VALUES (930,930,'x',true,true)");
        db.update("UPDATE diem_hoc_phan_sv SET ket_qua_bao_ve = CASE WHEN ma_sv = ? THEN 'KHONG_DAT' ELSE 'DAT' END, diem_tong_ket = 3 WHERE ma_de_tai = 930", A);
        String han = java.time.LocalDate.now().plusDays(35).toString();
        assertEquals(han, deTai(tbm).get("han_bao_ve_lai").asText());
        assertEquals(han, deTai(a).get("han_bao_ve_lai").asText());
        db.update("UPDATE hoi_dong SET ca_hop = CURRENT_DATE - 46 WHERE ma_hd = 930");
        assertTrue(deTai(tbm).get("han_bao_ve_lai").isNull());
    }

    @Test
    void doiPhanBienBaoNguoiCu() throws Exception {
        state("DA_CHAM_BC2");
        db.update("INSERT INTO ho_so_bao_ve_bm09 (ma_de_tai, du_dieu_kien_ho_so) VALUES (930,true)");
        db.update("UPDATE de_tai SET ma_gvpb = 'GV_NAM', ma_gvpb_de_xuat = 'GV_HA' WHERE ma_de_tai = 930");
        send(bcn, 200, "/topics/930/gvpb", Map.of("approve", true));
        assertTrue(nhan(A, B, C, "GV_HA", "GV_NAM").contains("Thôi phản biện đề tài"));
    }
}
