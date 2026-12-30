package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Các chỗ quy trình từng bị kẹt hoặc hở: quá hạn hồ sơ, bổ sung hồ sơ, sai lệch biên bản, nhóm thiếu người. Cần cơ sở dữ liệu trống riêng. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongSuaLoiTest {
    private static final String A = "22A1001D0101", B = "22A1001D0102", DOT = "DOT-2026-1", T = "/topics/940";
    private static final Map<String, Object> HO_SO = Map.of("bm02_url", "/api/files/a.pdf", "bao_cao_url", "/api/files/b.pdf", "tom_tat_url", "/api/files/c.pdf",
            "slide_url", "/api/files/d.pdf", "source_code_url", "/api/files/e.zip");

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
        r.add("app.ai.base-url", () -> "");
        r.add("app.smtp.host", () -> "");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired vn.edu.hou.fit.doan.domain.NhomSvRepo nhom;

    private String a, b, hd, tk, ct, tbm, bcn, gvu, admin;

    private String login(String id, String role) throws Exception {
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("identity", id, "password", "123456", "role", role)))).andReturn().getResponse();
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return json.readTree(res.getContentAsString()).at("/data/token").asText();
    }

    private String send(String token, int status, String path, Object body) throws Exception {
        var res = mvc.perform(post("/api" + path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andReturn().getResponse();
        String text = res.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(status, res.getStatus(), path + " " + text);
        return text;
    }

    private String read(String token, String path) throws Exception {
        return mvc.perform(get("/api" + path).header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode state(String token) throws Exception { return json.readTree(read(token, "/state")).get("data"); }

    private void trangThai(String s) { db.update("UPDATE de_tai SET trang_thai_de_tai = ? WHERE ma_de_tai = 940", s); }

    private String trangThai() { return db.queryForObject("SELECT trang_thai_de_tai FROM de_tai WHERE ma_de_tai = 940", String.class); }

    private void han(String cot, int ngay) { db.update("UPDATE dot_do_an SET " + cot + " = CURRENT_DATE + ? WHERE ma_dot = ?", ngay, DOT); }

    private String diem(String cot) { return db.queryForObject("SELECT " + cot + "::text FROM diem_hoc_phan_sv WHERE ma_de_tai = 940 AND ma_sv = ?", String.class, A); }

    private static Map<String, Object> cham(double d) {
        Map<String, Object> x = Map.of("GV_NAM", d, "GV_HA", d, "GV_TUAN", d);
        return Map.of("scores", Map.of(A, x, B, x), "noi_dung_hoi_dap", "Hoi dap mat");
    }

    private void hoiDong(String loai, int sauNgay) {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (940,?,'CNPM','HD',?,CURRENT_DATE + ?,'DA_CONG_BO')", DOT, loai, sauNgay);
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (940,'GV_NAM','CHU_TICH'), (940,'GV_HA','THU_KY'), (940,'GV_TUAN','UY_VIEN')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (940,940,1)");
    }

    private Map<String, Object> lap(String loai, int sauNgay, long... deTai) {
        return Map.of("ten_hd", "HD moi", "loai_hd", loai, "ca_hop", LocalDate.now().plusDays(sauNgay) + "T08:00", "de_tai_ids", Arrays.stream(deTai).boxed().toList(),
                "thanh_vien", List.of(Map.of("ma_gv", "GV_NAM", "vai_tro_hd", "CHU_TICH"), Map.of("ma_gv", "GV_HA", "vai_tro_hd", "THU_KY"), Map.of("ma_gv", "GV_TUAN", "vai_tro_hd", "UY_VIEN")));
    }

    @BeforeAll
    void dangNhap() throws Exception {
        a = login(A, "SV"); b = login(B, "SV"); hd = login("GV_DUNG", "GV"); tk = login("GV_HA", "GV"); ct = login("GV_NAM", "GV");
        tbm = login("GV_TBM", "TBM"); bcn = login("BCN01", "BCN"); gvu = login("GVU01", "GVU"); admin = login("ADMIN01", "ADMIN");
    }

    @BeforeEach
    void buoiDau() {
        for (String t : List.of("don_hoan_bao_ve", "ket_qua_tung_buoi", "phieu_cham_hoi_dong", "bien_ban_hoi_dong", "phan_bo_de_tai_hoi_dong", "xac_nhan_chinh_sua_bm11",
                "diem_hoc_phan_sv", "ho_so_bao_ve_bm09", "nop_san_pham_dot", "nhan_xet_bm07_bm08", "lich_su_tai_lieu")) db.update("DELETE FROM " + t);
        for (String t : List.of("thanh_vien_hoi_dong", "hoi_dong", "de_tai", "nguyen_vong_gvhd", "thanh_vien_nhom", "nhom_sv", "don_bm01")) db.update("DELETE FROM " + t);
        db.update("UPDATE nguoi_dung SET dk_ma_dot = NULL, dk_trang_thai = NULL, hoc_phi_ok = true, ky_luat_ok = true, suc_khoe_ok = true WHERE ma_nd IN (?,?)", A, B);
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (940,?,'CNPM','Nhom 940','GV_DUNG','DA_PHAN_GVHD')", DOT);
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (940,?,?,true), (940,?,?,false)", DOT, A, DOT, B);
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai, dk_bao_ve_qt10) VALUES (940,940,'DATN','De tai 940',true,'DA_CHAM_BC2',2)");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a11_5, a12_10, a13_15, a14_15) VALUES (940,?,8,8,8,8), (940,?,8,8,8,8)", A, B);
        han("han_nop_ho_so_bv", 5);
    }

    // A1, B1 (hồ sơ bảo vệ)
    @Test
    void quaHanHoSoThiKetLuanKyVaKhoaSoDuoc() throws Exception {
        Map<String, Object> lyDo = Map.of("ly_do", "Qua han nop ho so");
        send(gvu, 409, T + "/ineligible", lyDo); // còn hạn
        han("han_nop_ho_so_bv", -1);
        send(tbm, 403, T + "/ineligible", lyDo);
        send(gvu, 422, T + "/ineligible", Map.of());
        send(gvu, 200, T + "/ineligible", lyDo);
        send(gvu, 409, T + "/ineligible", lyDo);
        assertEquals("KHONG_DU_DK", trangThai());
        assertNull(diem("diem_tong_ket"), "chưa có quy định điểm nên không tự đặt");
        assertTrue(read(a, "/notifications").contains("Qua han nop ho so"));
        send(a, 409, T + "/bm09", HO_SO);
        send(bcn, 200, "/grades/sign", Map.of());
        send(gvu, 200, T + "/lock-grades", Map.of());
        assertEquals("true", diem("da_khoa_so_hoc_phan"));
    }

    @Test
    void giaoVuYeuCauBoSungHoSoBaoVe() throws Exception {
        send(a, 200, T + "/bm09", HO_SO);
        send(gvu, 422, T + "/bm09/verify", Map.of("approve", false));
        send(gvu, 200, T + "/bm09/verify", Map.of("approve", false, "ly_do", "Thieu chu ky trang bia"));
        send(gvu, 409, T + "/bm09/verify", Map.of("approve", true)); // chờ nhóm nộp lại
        assertEquals("Thieu chu ky trang bia", state(a).at("/ho_so_bao_ve_bm09/0/yeu_cau_bo_sung").asText());
        assertTrue(read(b, "/notifications").contains("Thieu chu ky trang bia"));
        han("han_nop_ho_so_bv", -1);
        send(a, 200, T + "/bm09", HO_SO); // được yêu cầu bổ sung thì nộp lại được dù quá hạn
        assertTrue(state(a).at("/ho_so_bao_ve_bm09/0/yeu_cau_bo_sung").isNull());
        send(gvu, 409, T + "/ineligible", Map.of("ly_do", "x")); // hồ sơ mới đang chờ kiểm tra
        send(gvu, 200, T + "/bm09/verify", Map.of("approve", true));
        send(a, 409, T + "/bm09", HO_SO);
    }

    @Test
    void khongAiDuDieuKienThiKetLuanDuocTruocHan() throws Exception {
        db.update("UPDATE nguoi_dung SET hoc_phi_ok = false WHERE ma_nd = ?", A);
        send(gvu, 409, T + "/ineligible", Map.of("ly_do", "No hoc phi")); // còn B đủ điều kiện
        db.update("UPDATE nguoi_dung SET ky_luat_ok = false WHERE ma_nd = ?", B);
        send(gvu, 200, T + "/ineligible", Map.of("ly_do", "No hoc phi, ky luat"));
    }

    // B1, B4 (báo cáo BC1)
    @Test
    void giaoVuYeuCauBoSungBaoCaoRoiMoiLapHoiDong() throws Exception {
        trangThai("DU_DK_BC1");
        han("han_nop_bc1", 5);
        Map<String, Object> bai = Map.of("moc_tien_do", "BC1", "tuan_thu", 6, "tep_bao_cao_url", "/api/files/a.pdf"), nhan = Map.of("bc", 1);
        assertTrue(send(tbm, 409, "/councils", lap("BC1", 3, 940)).contains("chưa được Giáo vụ tiếp nhận"));
        send(gvu, 409, T + "/gvu-bc", nhan);
        send(a, 200, T + "/progress", bai);
        send(gvu, 422, T + "/gvu-bc", Map.of("bc", 1, "approve", false));
        send(gvu, 200, T + "/gvu-bc", Map.of("bc", 1, "approve", false, "ly_do", "Thieu muc luc"));
        assertEquals("Thieu muc luc", state(a).at("/de_tai/0/yeu_cau_bo_sung_bc").asText());
        assertTrue(read(a, "/notifications").contains("Thieu muc luc"));
        send(gvu, 409, T + "/gvu-bc", nhan);
        han("han_nop_bc1", -1);
        send(a, 200, T + "/progress", bai);
        send(a, 409, T + "/progress", bai); // đã bổ sung, quá hạn thì khóa như thường
        send(gvu, 200, T + "/gvu-bc", nhan);
        assertTrue(send(a, 409, T + "/progress", bai).contains("đã tiếp nhận BC1")); // nhận rồi thì không thay tệp
        send(gvu, 409, T + "/gvu-bc", Map.of("bc", 1, "approve", false, "ly_do", "x"));
        send(tbm, 200, "/councils", lap("BC1", 3, 940));
        db.update("UPDATE de_tai SET ky_nhan_bc1 = false WHERE ma_de_tai = 940");
    }

    // A4, B5, B6, B10, B11
    @Test
    void saiLechVoiBanGiayThiSuaVaKyLai() throws Exception {
        String slot = "/councils/940/topics/940";
        trangThai("DU_DK_BC1");
        hoiDong("BC1", 1);
        assertTrue(send(tk, 409, slot + "/scores", cham(7)).contains("Chưa đến ngày họp"));
        send(ct, 409, slot + "/my-score", Map.of("scores", Map.of(A, 7)));
        db.update("UPDATE hoi_dong SET ca_hop = CURRENT_DATE WHERE ma_hd = 940");
        send(tk, 200, slot + "/scores", cham(7));
        assertTrue(state(a).at("/diem_hoc_phan_sv/0/a13_15").isNull(), "chưa ký thì sinh viên chưa thấy điểm");
        assertFalse(read(a, "/state").contains("Hoi dap mat"));
        assertEquals(7.0, state(tk).at("/diem_hoc_phan_sv/0/a13_15").asDouble());
        send(gvu, 409, slot + "/verify-hardcopy", Map.of("approve", false, "ly_do", "x")); // chưa ký
        send(ct, 200, slot + "/chair-sign", Map.of());
        assertEquals(7.0, state(a).at("/diem_hoc_phan_sv/0/a13_15").asDouble());

        trangThai("DU_DK_BC2"); // đề tài đã đi tiếp rồi mới phát hiện sai
        send(gvu, 422, slot + "/verify-hardcopy", Map.of("approve", false));
        send(gvu, 200, slot + "/verify-hardcopy", Map.of("approve", false, "ly_do", "Ban giay ghi 8"));
        assertTrue(read(tk, "/notifications").contains("Ban giay ghi 8"));
        assertEquals("Ban giay ghi 8", state(tk).at("/bien_ban_hoi_dong/0/sai_lech").asText());
        send(ct, 409, slot + "/chair-sign", Map.of()); // Thư ký chưa sửa
        send(tk, 200, slot + "/scores", cham(8));
        assertEquals("DU_DK_BC2", trangThai(), "sửa điểm BC1 không kéo đề tài lùi lại");
        send(ct, 200, slot + "/chair-sign", Map.of());
        send(gvu, 200, slot + "/verify-hardcopy", Map.of("approve", true));
        send(gvu, 409, slot + "/verify-hardcopy", Map.of("approve", false, "ly_do", "x"));
        assertEquals("8.00", diem("a13_15"));
        String log = db.queryForObject("SELECT du_lieu_cu_json::text || du_lieu_moi_json::text FROM nhat_ky_he_thong WHERE hanh_dong = 'NHAP_DIEM_HOI_DONG' ORDER BY ma_log DESC LIMIT 1", String.class);
        assertTrue(log.contains("A13: 7.0") && log.contains("A13: 8.0"), log);
    }

    @Test
    void saiLechDiemBaoVeThiKhoaPhaiKyLai() throws Exception {
        String slot = "/councils/940/topics/940";
        trangThai("DU_DK_BAO_VE");
        hoiDong("BAO_VE", 0);
        send(tk, 200, slot + "/scores", cham(6));
        JsonNode d = state(a).at("/diem_hoc_phan_sv/0");
        for (String k : List.of("a22_55", "diem_tong_ket", "ket_qua_bao_ve")) assertTrue(d.get(k).isNull(), k);
        assertFalse(state(gvu).at("/diem_hoc_phan_sv/0/a22_55").isNull());
        send(ct, 200, slot + "/chair-sign", Map.of());
        send(bcn, 409, "/grades/sign", Map.of()); // chưa đối chiếu bản giấy
        db.update("UPDATE diem_hoc_phan_sv SET bcn_ky_duyet = true WHERE ma_de_tai = 940"); // điểm đã ký từ trước khi có quy định này
        send(gvu, 200, slot + "/verify-hardcopy", Map.of("approve", false, "ly_do", "Ban giay ghi 9"));
        assertEquals("false", diem("bcn_ky_duyet"));
        send(bcn, 409, "/grades/sign", Map.of());
        send(tk, 200, slot + "/scores", cham(9));
        send(ct, 200, slot + "/chair-sign", Map.of());
        send(bcn, 409, "/grades/sign", Map.of());
        send(gvu, 200, slot + "/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        assertEquals("true|9.00", diem("bcn_ky_duyet") + "|" + diem("a22_55"));
    }

    @Test
    void tenQuaDaiBaoRoGioiHan() throws Exception {
        trangThai("DU_DK_BAO_VE");
        Map<String, Object> x = new HashMap<>(lap("BAO_VE", 3, 940));
        x.put("ten_hd", "H".repeat(121));
        assertTrue(send(tbm, 422, "/councils", x).contains("tối đa 120 ký tự"));
    }

    @Test
    void hoiDongTienDoDungBaNguoi() throws Exception {
        for (String loai : List.of("BC1", "BC2")) {
            Map<String, Object> x = new HashMap<>(lap(loai, 3, 940));
            List<Object> nam = new ArrayList<>((List<?>) x.get("thanh_vien"));
            nam.add(Map.of("ma_gv", "GV_DUNG", "vai_tro_hd", "UY_VIEN"));
            nam.add(Map.of("ma_gv", "GV_TBM", "vai_tro_hd", "UY_VIEN"));
            x.put("thanh_vien", nam);
            assertTrue(send(tbm, 422, "/councils", x).contains("đúng 3 giảng viên"));
        }
    }

    @Test
    void nguoiHuongDanLamUyVienVangHop() throws Exception {
        trangThai("DU_DK_BAO_VE");
        hoiDong("BAO_VE", 0);
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (940,'GV_DUNG','UY_VIEN'), (940,'GV_TBM','UY_VIEN')");
        Map<String, Object> x = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8, "GV_TBM", 8);
        send(tk, 200, "/councils/940/topics/940/scores", Map.of("scores", Map.of(A, x, B, x), "vang_thanh_vien", List.of("GV_DUNG")));
        assertEquals("[\"GV_DUNG\"]", state(tk).at("/bien_ban_hoi_dong/0/vang_thanh_vien").toString());
    }

    // B7
    @Test
    void hoiDongHetDeTaiKhongGiuCho() throws Exception {
        trangThai("DU_DK_BAO_VE");
        hoiDong("BAO_VE", 9);
        db.update("UPDATE hoi_dong SET ca_hop = ca_hop + interval '9 hours', phong_hoc = 'P1', trang_thai = 'CHO_PHE_DUYET' WHERE ma_hd = 940");
        send(bcn, 200, "/councils/940/topics/940/postpone", Map.of("ly_do", "Ca nhom om"));
        assertEquals("HET_DE_TAI", state(gvu).at("/hoi_dong/0/trang_thai").asText());
        send(bcn, 409, "/councils/940/decide", Map.of("approve", true));
        send(gvu, 409, "/councils/940/room", Map.of("phong_hoc", "P2"));
        send(tbm, 200, "/councils", lap("BAO_VE", 9, 940)); // cùng buổi, cùng người
    }

    // B8
    @Test
    void khongChoBaoVeThiSinhVienDuocBao() throws Exception {
        db.update("INSERT INTO ho_so_bao_ve_bm09 (ma_de_tai, du_dieu_kien_ho_so) VALUES (940,true)");
        Map<String, Object> d = Map.of("a11", 5, "a12", 0);
        send(hd, 200, T + "/reviews", Map.of("loai_phieu", "BM07_GVHD", "noi_dung_nhan_xet", "Khong lam duoc", "ket_luan_cho_bao_ve", false, "diem_hd", Map.of(A, d, B, d)));
        assertTrue(read(a, "/notifications").contains("không cho nhóm bảo vệ. Lý do: Khong lam duoc"), read(a, "/notifications"));
    }

    /** A12 là điểm người hướng dẫn cho trên phiếu nhận xét, không có điểm đề cương. */
    @Test
    void phieuHuongDanChoDiemA11VaA12() throws Exception {
        trangThai("DA_CHAM_BC2");
        db.update("INSERT INTO ho_so_bao_ve_bm09 (ma_de_tai, du_dieu_kien_ho_so) VALUES (940,true)");
        db.update("UPDATE diem_hoc_phan_sv SET a11_5 = NULL, a12_10 = NULL WHERE ma_de_tai = 940");
        Map<String, Object> du = Map.of("a11", 9, "a12", 7.5), thieu = Map.of("a11", 9);
        assertTrue(send(hd, 422, T + "/reviews", Map.of("loai_phieu", "BM07_GVHD", "noi_dung_nhan_xet", "Tot", "ket_luan_cho_bao_ve", true, "diem_hd", Map.of(A, du, B, thieu))).contains("A11 và A12"));
        send(hd, 200, T + "/reviews", Map.of("loai_phieu", "BM07_GVHD", "noi_dung_nhan_xet", "Tot", "ket_luan_cho_bao_ve", true, "diem_hd", Map.of(A, du, B, du)));
        assertEquals("9.00|7.50", diem("a11_5") + "|" + diem("a12_10"));
        send(hd, 404, T + "/score-outline", Map.of("a12_scores", Map.of(A, 8, B, 8)));
    }

    // B2
    @Test
    void nhomThieuNguoiKhongDiTiepVaGiaiTheDuoc() throws Exception {
        trangThai("CHO_KHOA_DUYET");
        assertTrue(send(bcn, 409, T + "/approve-topic", Map.of("approve", true)).contains("chưa đủ tối thiểu 3"));
        send(bcn, 200, T + "/approve-topic", Map.of("approve", false, "ly_do", "Thieu nguoi"));
        send(gvu, 200, "/groups/940/remove-member", Map.of("ma_sv", B));
        assertTrue(send(gvu, 409, "/groups/940/remove-member", Map.of("ma_sv", A)).contains("không giải thể được"));
        db.update("DELETE FROM diem_hoc_phan_sv");
        db.update("DELETE FROM de_tai");
        han("han_nop_de_cuong", 5);
        assertTrue(send(a, 409, "/topics", Map.of("ten_de_tai", "Mot minh", "loai_hoc_phan", "DATN", "muc_tieu", "x", "pham_vi", "x", "cong_nghe", "x",
                "de_cuong_bm03_url", "/api/files/a.pdf")).contains("chưa đủ tối thiểu 3"));
        send(a, 200, "/groups/940/remove-member", Map.of());
        assertEquals(0, db.queryForObject("SELECT count(*) FROM nhom_sv WHERE ma_nhom = 940", Integer.class));
    }

    // A5, A6
    @Test
    void hocPhiVaDonXetRieng() throws Exception {
        String ma = "26T" + System.currentTimeMillis();
        send(admin, 200, "/admin/users", Map.of("ma_nd", ma, "ho_ten", "Sinh vien moi", "email", ma + "@example.test", "role", "SV"));
        assertEquals(true, db.queryForObject("SELECT hoc_phi_ok FROM nguoi_dung WHERE ma_nd = ?", Boolean.class, ma));
        Map<String, Object> don = Map.of("ly_do", "Xin xet");
        han("han_nop_don_bm01", -1);
        assertTrue(send(a, 409, "/bm01", don).contains("quá hạn"));
        han("han_nop_don_bm01", 0);
        db.update("UPDATE nguoi_dung SET dk_ma_dot = ?, dk_trang_thai = 'DU_DK' WHERE ma_nd = ?", DOT, A);
        assertTrue(send(a, 409, "/bm01", don).contains("đã đủ điều kiện"));
        db.update("UPDATE nguoi_dung SET dk_trang_thai = 'KHONG_DU_DK' WHERE ma_nd = ?", A);
        send(a, 200, "/bm01", don);
    }

    // B3
    @Test
    void suaNgayCuaDot() throws Exception {
        var cu = db.queryForMap("SELECT * FROM dot_do_an WHERE ma_dot = ?", DOT);
        LocalDate from = ((java.sql.Date) cu.get("ngay_bat_dau")).toLocalDate(), to = ((java.sql.Date) cu.get("ngay_ket_thuc")).toLocalDate();
        send(gvu, 422, "/admin/cohort", Map.of("ngay_ket_thuc", from.toString()));
        send(gvu, 422, "/admin/cohort", Map.of("ngay_ket_thuc", "31/12"));
        send(gvu, 409, "/admin/cohort", Map.of("ngay_bat_dau", LocalDate.now().plusDays(1).toString()));
        db.update("UPDATE dot_do_an SET han_nop_don_bm01=NULL, han_dang_ky_nhom=NULL, han_nop_de_cuong=NULL, han_nop_bc1=NULL, han_doi_de_tai=NULL, han_nop_bc2=NULL, han_nop_ho_so_bv=NULL, han_bao_ve=NULL, han_chinh_sua_bm11=NULL WHERE ma_dot = ?", DOT);
        send(gvu, 200, "/admin/cohort", Map.of("ngay_ket_thuc", to.plusDays(3).toString()));
        assertEquals(to.plusDays(3).toString(), db.queryForObject("SELECT ngay_ket_thuc::text FROM dot_do_an WHERE ma_dot = ?", String.class, DOT));
        String sau = to.plusDays(3).toString();
        db.update("INSERT INTO dot_do_an (ma_dot, nam_hoc, ngay_bat_dau, ngay_ket_thuc, cau_hinh_trong_so_json) SELECT 'DOT-SAU', nam_hoc, ngay_ket_thuc + 1, ngay_ket_thuc + 100, cau_hinh_trong_so_json FROM dot_do_an WHERE ma_dot = ?", DOT);
        send(gvu, 422, "/admin/cohort", Map.of("ma_dot", "DOT-SAU", "ngay_bat_dau", sau)); // chồng lên đợt đang chạy
        send(gvu, 200, "/admin/cohort", Map.of("ma_dot", "DOT-SAU", "ngay_bat_dau", to.plusDays(10).toString()));
        db.update("DELETE FROM dot_do_an WHERE ma_dot = 'DOT-SAU'");
        db.update("UPDATE dot_do_an SET ngay_ket_thuc = ? WHERE ma_dot = ?", cu.get("ngay_ket_thuc"), DOT);
    }

    /** Quản trị viên đặt mức cảnh báo trùng; đổi mức thì danh sách đề tài giống đổi theo. */
    @Test
    void datMucCanhBaoTrung() throws Exception {
        String cu = db.queryForObject("SELECT cau_hinh_trong_so_json::text FROM dot_do_an WHERE ma_dot = ?", String.class, DOT);
        for (var sai : List.of(Map.of("trung_can_xem", 0), Map.of("trung_cao", 101), Map.of("trung_can_xem", 60), Map.of("trung_can_xem", 30, "trung_cao", 30))) {
            send(admin, 422, "/admin/cohort", Map.of("cau_hinh_trong_so_json", sai));
        }
        send(gvu, 403, "/admin/cohort", Map.of("cau_hinh_trong_so_json", Map.of("trung_can_xem", 20)));
        send(admin, 200, "/admin/cohort", Map.of("cau_hinh_trong_so_json", Map.of("trung_can_xem", 20, "trung_cao", 70)));
        assertEquals("20|70", db.queryForObject("SELECT (cau_hinh_trong_so_json->>'trung_can_xem')||'|'||(cau_hinh_trong_so_json->>'trung_cao') FROM dot_do_an WHERE ma_dot = ?", String.class, DOT));
        db.update("UPDATE dot_do_an SET cau_hinh_trong_so_json = ?::jsonb WHERE ma_dot = ?", cu, DOT);
    }

    /** BC1 lệch bản giấy phải sửa trước khi nhập điểm bảo vệ, vì bảo vệ xong thì không sửa BC1 được nữa. */
    @Test
    void saiLechBc1ThiChuaNhapDiemBaoVe() throws Exception {
        String bc = "/councils/941/topics/940", bv = "/councils/940/topics/940";
        trangThai("DU_DK_BAO_VE");
        hoiDong("BAO_VE", 0);
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (941,?,'CNPM','HD BC1','BC1',CURRENT_DATE - 9,'DA_NHAP_BIEN_BAN')", DOT);
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (941,'GV_NAM','CHU_TICH'), (941,'GV_HA','THU_KY'), (941,'GV_TUAN','UY_VIEN')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (941,940,1)");
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, ky_thu_ky, ky_chu_tich) VALUES (941,940,true,true)");
        send(gvu, 200, bc + "/verify-hardcopy", Map.of("approve", false, "ly_do", "Ban giay ghi 9"));
        assertTrue(send(tk, 409, bv + "/scores", cham(8)).contains("HD BC1"));
        send(tk, 200, bc + "/scores", cham(9));
        send(tk, 200, bv + "/scores", cham(8));
        assertEquals("9.00", diem("a13_15"));

        // Chủ tịch chưa ký: sinh viên chưa thấy kết quả, chưa nộp bản chỉnh sửa
        assertEquals("DA_BAO_VE_CHO_SUA", trangThai());
        assertEquals("DU_DK_BAO_VE", state(a).at("/de_tai/0/trang_thai_de_tai").asText());
        Map<String, Object> ban = Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.pdf");
        assertTrue(send(a, 409, T + "/bm11", ban).contains("chưa ký"));
        send(ct, 200, bv + "/chair-sign", Map.of());
        assertEquals("DA_BAO_VE_CHO_SUA", state(a).at("/de_tai/0/trang_thai_de_tai").asText());
        send(a, 200, T + "/bm11", ban);
    }

    /** Người không đủ điều kiện nhận 0 điểm: hội đồng được báo và lỗi nêu rõ tên. */
    @Test
    void khongDuDieuKienThiHoiDongDuocBao() throws Exception {
        trangThai("DU_DK_BAO_VE");
        hoiDong("BAO_VE", 0);
        db.update("UPDATE nguoi_dung SET hoc_phi_ok = false WHERE ma_nd = ?", B);
        assertEquals(B, state(tk).at("/phan_bo_de_tai_hoi_dong/0/sv_khong_du_dk/0").asText());
        assertTrue(state(a).at("/phan_bo_de_tai_hoi_dong/0/sv_khong_du_dk").isMissingNode(), "sinh viên không thấy bạn mình thiếu điều kiện");
        Map<String, Object> x = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8);
        assertTrue(send(tk, 422, "/councils/940/topics/940/scores", Map.of("scores", Map.of(A, x))).contains("không đủ điều kiện bảo vệ"));
        send(tk, 200, "/councils/940/topics/940/scores", Map.of("scores", Map.of(A, x), "noi_dung_hoi_dap", "B chua du dieu kien"));
    }

    /** Nộp lại hồ sơ bảo vệ thì tệp cũ vào lịch sử; tệp giữ nguyên thì không ghi lặp. */
    @Test
    void nopLaiHoSoThiGiuBanCu() throws Exception {
        send(a, 200, T + "/bm09", HO_SO);
        Map<String, Object> moi = new HashMap<>(HO_SO);
        moi.put("bao_cao_url", "/api/files/bao-cao-2.pdf");
        send(a, 200, T + "/bm09", moi);
        var ls = db.queryForList("SELECT loai_tai_lieu, phien_ban, tep_url FROM lich_su_tai_lieu WHERE ma_de_tai = 940");
        assertEquals("[{loai_tai_lieu=HSBV_BAO_CAO, phien_ban=1, tep_url=/api/files/b.pdf}]", ls.toString());
        db.update("INSERT INTO nhan_xet_bm07_bm08 (ma_de_tai, ma_gv, loai_phieu, noi_dung_nhan_xet, ket_luan_cho_bao_ve) VALUES (940,'GV_NAM','BM08_GVPB','x',true)");
        db.update("UPDATE de_tai SET pb_yeu_cau_sua = 'Sua bang 2' WHERE ma_de_tai = 940");
        assertTrue(send(a, 409, T + "/pb-response", Map.of("noi_dung", "Da sua", "tep_url", "/api/files/x.pdf")).contains("đã chốt"));
    }

    /** Đơn xét riêng do Khoa quyết định, kể cả khi sinh viên ghi giảng viên dự kiến. */
    @Test
    void donXetRiengChiKhoaQuyetDinh() throws Exception {
        han("han_nop_don_bm01", 1);
        long don = json.readTree(send(a, 200, "/bm01", Map.of("ly_do", "Thieu 2 tin", "ma_gvhd_du_kien", "GV_DUNG"))).at("/data/ma_bm01").asLong();
        send(hd, 403, "/bm01/" + don + "/decide", Map.of("approve", false, "ly_do", "x"));
        send(bcn, 200, "/bm01/" + don + "/decide", Map.of("approve", true));
    }

    /** Nhóm đang xin chuyển sang giảng viên khác vẫn tính cho giảng viên cũ, vì Khoa có thể trả lại. */
    @Test
    void nhomDangDoiVanTinhDinhMuc() {
        db.update("UPDATE nhom_sv SET ma_gvhd_de_xuat = 'GV_HA' WHERE ma_nhom = 940");
        assertEquals(1, nhom.demTrongDot(DOT, "GV_DUNG", 0L));
        assertEquals(1, nhom.demTrongDot(DOT, "GV_HA", 0L));
    }

    // B11
    @Test
    void nhatKyTaiTiepDuocDongCu() throws Exception {
        for (int i = 0; i < 130; i++) db.update("INSERT INTO nhat_ky_he_thong (ma_nd, hanh_dong, bang_tac_dong, ma_ban_ghi, du_lieu_moi_json) VALUES ('GVU01','X','x',?,'{}')", "" + i);
        JsonNode dau = state(admin).get("nhat_ky_he_thong");
        assertEquals(120, dau.size());
        String path = "/admin/logs?truoc=" + dau.get(119).get("ma_log").asLong();
        JsonNode cu = json.readTree(read(admin, path)).get("data"); // nhật ký không xóa được nên có thể còn dòng của kiểm thử trước
        assertTrue(cu.size() >= 10);
        assertTrue(cu.get(0).get("ma_log").asLong() < dau.get(119).get("ma_log").asLong());
        assertEquals(403, mvc.perform(get("/api" + path).header("Authorization", "Bearer " + gvu)).andReturn().getResponse().getStatus());
    }
}
