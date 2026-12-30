package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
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
import org.springframework.test.web.servlet.MockMvc;

/** Các bước đề xuất, duyệt, trả lại (2.7, 2.15, 2.17, 4.2, 4.6, 6.8, 6.10). Cần cơ sở dữ liệu trống riêng, xem LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongDuyetVaTraLaiTest {
    private static final List<String> NGUOI_NHAN = new CopyOnWriteArrayList<>();
    private static ServerSocket thu;

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) throws IOException {
        thu = new ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            while (!thu.isClosed()) {
                try (Socket s = thu.accept()) { nhanThu(s); } catch (IOException e) { /* đóng cổng khi xong */ }
            }
        });
        t.setDaemon(true);
        t.start();
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
        r.add("app.ai.base-url", () -> "");
        r.add("app.smtp.host", () -> "127.0.0.1");
        r.add("app.smtp.port", () -> thu.getLocalPort());
        r.add("app.smtp.user", () -> "");
        r.add("app.smtp.password", () -> "");
        r.add("app.smtp.from", () -> "khoa@example.test");
    }

    /** Máy chủ thư giả: chỉ ghi lại người nhận, từ chối địa chỉ có chữ "loi". */
    private static void nhanThu(Socket s) throws IOException {
        var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
        var out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII), true);
        out.print("220 ok\r\n");
        out.flush();
        boolean data = false;
        for (String l; (l = in.readLine()) != null; ) {
            if (data && !l.equals(".")) continue;
            String reply = "250 ok";
            if (data) data = false;
            else if (l.startsWith("DATA")) { data = true; reply = "354 go"; }
            else if (l.startsWith("QUIT")) reply = "221 bye";
            else if (l.startsWith("RCPT") && l.contains("loi")) reply = "550 no";
            else if (l.startsWith("RCPT")) NGUOI_NHAN.add(l.replaceAll(".*<|>.*", ""));
            out.print(reply + "\r\n");
            out.flush();
        }
    }

    // thư báo kết quả gửi ở luồng riêng, có kiểm thử riêng ở LuongBaoKetQuaTest
    @org.springframework.test.context.bean.override.mockito.MockitoBean vn.edu.hou.fit.doan.tracuu.BaoKetQuaService baoKetQua;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;

    private String sv, hd, tk, tbm, bcn, gvu;

    private String login(String id, String role) throws Exception {
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("identity", id, "password", "123456", "role", role)))).andReturn().getResponse();
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return json.readTree(res.getContentAsString()).at("/data/token").asText();
    }

    private JsonNode send(String token, int status, String path, Object body) throws Exception {
        var res = mvc.perform(post("/api" + path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andReturn().getResponse();
        String text = res.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(status, res.getStatus(), path + " " + text);
        return json.readTree(text);
    }

    private String notices(String token) throws Exception { return get("/notifications", token); }

    private String get(String path, String token) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api" + path).header("Authorization", "Bearer " + token)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private void state(String s) { db.update("UPDATE de_tai SET trang_thai_de_tai = ? WHERE ma_de_tai = 910", s); }

    private void clean() {
        for (String t : List.of("diem_hoc_phan_sv", "nop_san_pham_dot", "xac_nhan_chinh_sua_bm11", "lich_su_tai_lieu", "ho_so_bao_ve_bm09", "phan_bo_de_tai_hoi_dong", "de_tai")) {
            db.update("DELETE FROM " + t + " WHERE ma_de_tai = 910");
        }
        db.update("DELETE FROM hoi_dong WHERE ma_hd IN (910, 911, 912, 913)");
        db.update("DELETE FROM don_bm01 WHERE ma_sv = '22A1001D0102'");
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_nhom = 910");
        db.update("DELETE FROM nhom_sv WHERE ma_nhom = 910");
        db.update("DELETE FROM don_bm01 WHERE ma_sv LIKE '25T%'");
        db.update("DELETE FROM nguoi_dung_vai_tro WHERE ma_nd LIKE '24T%' OR ma_nd LIKE '25T%'");
        db.update("DELETE FROM nguoi_dung WHERE ma_nd LIKE '24T%' OR ma_nd LIKE '25T%'");
        db.update("UPDATE bo_mon SET dinh_muc_de_xuat = 3, dinh_muc_duyet = 3");
    }

    /** Mỗi kiểm thử tự dựng hội đồng của mình, không dùng lại của kiểm thử trước. */
    @BeforeEach
    void boHoiDongCu() {
        for (String t : List.of("diem_hoc_phan_sv", "phieu_cham_hoi_dong", "bien_ban_hoi_dong", "phan_bo_de_tai_hoi_dong", "nhan_xet_bm07_bm08", "yeu_cau_doi_de_tai", "nop_san_pham_dot", "xac_nhan_chinh_sua_bm11"))
            db.update("DELETE FROM " + t + " WHERE ma_de_tai = 910");
        db.update("DELETE FROM hoi_dong WHERE ma_hd IN (910, 911, 912, 913)");
        db.update("DELETE FROM don_bm01 WHERE ma_sv = '22A1001D0102'");
        db.update("UPDATE de_tai SET ma_gvpb = NULL, ma_gvpb_de_xuat = NULL WHERE ma_de_tai = 910");
        db.update("UPDATE nhom_sv SET ma_gvhd = 'GV_DUNG', ma_gvhd_de_xuat = NULL WHERE ma_nhom = 910");
    }

    @BeforeAll
    void seed() throws Exception {
        clean();
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (910,'DOT-2026-1','CNPM','Nhom tra lai','GV_DUNG','DA_PHAN_GVHD')");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (910,'DOT-2026-1','22A1001D0102',true)");
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (910,910,'DATN','De tai tra lai',true,'DA_CHAM_BC2')");
        db.update("INSERT INTO ho_so_bao_ve_bm09 (ma_de_tai, du_dieu_kien_ho_so) VALUES (910,true)");
        // nhóm thử chỉ có 1 người; luật đủ người có bài thử riêng ở LuongNgoaiLeTest
        db.update("UPDATE dot_do_an SET cau_hinh_trong_so_json = coalesce(cau_hinh_trong_so_json, '{}'::jsonb) || '{\"min_group_members\": 1}'::jsonb WHERE ma_dot = 'DOT-2026-1'");
        sv = login("22A1001D0102", "SV");
        hd = login("GV_DUNG", "GV");
        tk = login("GV_HA", "GV");
        tbm = login("GV_TBM", "TBM");
        bcn = login("BCN01", "BCN");
        gvu = login("GVU01", "GVU");
    }

    @AfterAll
    void done() throws IOException {
        boHoiDongCu();
        clean();
        thu.close();
    }

    @Test
    void dinhMucPhaiDeXuatRoiMoiDuyet() throws Exception {
        Map<String, Object> duyet = Map.of("ma_bo_mon", "CNPM", "approve", true), tra = Map.of("ma_bo_mon", "CNPM", "approve", false, "ly_do", "Bộ môn đang thiếu người");
        send(bcn, 409, "/quota", duyet);
        send(bcn, 422, "/quota", Map.of("ma_bo_mon", "CNPM", "value", 2)); // Khoa không tự đặt số
        send(tbm, 422, "/quota", Map.of("ma_bo_mon", "CNPM", "value", 4));
        send(tbm, 403, "/quota", Map.of("ma_bo_mon", "DPT", "value", 2));
        send(tbm, 200, "/quota", Map.of("ma_bo_mon", "CNPM", "value", 2));
        String dangDung = "SELECT dinh_muc_duyet FROM bo_mon WHERE ma_bo_mon = 'CNPM'";
        assertEquals(3, db.queryForObject(dangDung, Integer.class), "chưa duyệt thì chưa áp dụng");
        send(bcn, 422, "/quota", Map.of("ma_bo_mon", "CNPM", "approve", false)); // trả lại phải có lý do
        send(bcn, 200, "/quota", tra);
        assertTrue(notices(tbm).contains("định mức hướng dẫn. Lý do: Bộ môn đang thiếu người"), notices(tbm));
        assertEquals(3, db.queryForObject(dangDung, Integer.class));
        send(bcn, 409, "/quota", duyet);
        send(tbm, 200, "/quota", Map.of("ma_bo_mon", "CNPM", "value", 2));
        send(bcn, 200, "/quota", duyet);
        assertEquals(2, db.queryForObject(dangDung, Integer.class));
    }

    @Test
    void khoaChiDuyetPhanBienDaDeXuat() throws Exception {
        state("DA_CHAM_BC2");
        send(bcn, 409, "/topics/910/gvpb", Map.of("approve", true));
        send(bcn, 409, "/topics/910/gvpb", Map.of("ma_gv", "GV_HA"));
        send(tbm, 200, "/topics/910/gvpb", Map.of("ma_gv", "GV_HA"));
        send(bcn, 409, "/topics/910/gvpb", Map.of("ma_gv", "GV_TBM"));
        send(bcn, 422, "/topics/910/gvpb", Map.of("approve", false));
        send(bcn, 200, "/topics/910/gvpb", Map.of("approve", false, "ly_do", "Cô Hà đang quá tải"));
        assertTrue(notices(tbm).contains("giảng viên phản biện. Lý do: Cô Hà đang quá tải"), notices(tbm));
        assertFalse(notices(sv).contains("Cô Hà đang quá tải"), "lý do nội bộ không gửi cho sinh viên");
        NGUOI_NHAN.clear();
        send(tbm, 200, "/topics/910/gvpb", Map.of("ma_gv", "GV_HA"));
        assertTrue(NGUOI_NHAN.isEmpty(), "bộ môn mới đề xuất thì chưa báo");
        // Khoa duyệt: phản biện và sinh viên đều nhận email
        String tin = send(bcn, 200, "/topics/910/gvpb", Map.of("approve", true)).at("/message").asText();
        assertTrue(tin.contains("Đã gửi email báo") && tin.contains("1 sinh viên"), tin);
        assertEquals(java.util.Set.copyOf(db.queryForList("SELECT email FROM nguoi_dung WHERE ma_nd IN ('GV_HA','22A1001D0102')", String.class)), java.util.Set.copyOf(NGUOI_NHAN));
        assertEquals(2, NGUOI_NHAN.size());
        assertEquals("GV_HA", db.queryForObject("SELECT ma_gvpb FROM de_tai WHERE ma_de_tai = 910", String.class));
        send(bcn, 409, "/topics/910/gvpb", Map.of("approve", true));
    }

    @Test
    void traLaiNguoiHuongDanPhaiCoLyDo() throws Exception {
        state("DANG_THUC_HIEN");
        db.update("UPDATE de_tai SET ma_gvpb = NULL, ma_gvpb_de_xuat = NULL WHERE ma_de_tai = 910");
        send(tbm, 200, "/groups/910/assign-gvhd", Map.of("ma_gvhd", "GV_TUAN", "ly_do", "Thầy Dũng đi công tác"));
        assertTrue(get("/state", bcn).contains("Thầy Dũng đi công tác"), "Khoa thấy lý do đổi khi duyệt");
        send(bcn, 422, "/groups/910/decide-gvhd", Map.of("approve", false));
        send(bcn, 200, "/groups/910/decide-gvhd", Map.of("approve", false, "ly_do", "Chọn người cùng hướng"));
        assertTrue(notices(tbm).contains("giảng viên hướng dẫn. Lý do: Chọn người cùng hướng"), notices(tbm));
        String tin = notices(sv);
        assertTrue(tin.contains("Khoa trả lại đề xuất giảng viên hướng dẫn"), tin);
        assertFalse(tin.contains("Chọn người cùng hướng"), tin);

        // chỉ khi Khoa duyệt mới gửi email cho giảng viên được phân công
        String email = db.queryForObject("SELECT email FROM nguoi_dung WHERE ma_nd = 'GV_TUAN'", String.class);
        NGUOI_NHAN.clear();
        send(tbm, 200, "/groups/910/assign-gvhd", Map.of("ma_gvhd", "GV_TUAN", "ly_do", "Thầy Dũng đi công tác"));
        assertTrue(NGUOI_NHAN.isEmpty(), "bộ môn mới đề xuất thì chưa báo");
        assertTrue(send(bcn, 200, "/groups/910/decide-gvhd", Map.of("approve", true)).at("/message").asText().contains("Đã gửi email"));
        assertEquals(List.of(email), NGUOI_NHAN);
    }

    @Test
    void congBoLichThiGuiEmailChoThanhVien() throws Exception {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, phong_hoc, trang_thai) VALUES (912,'DOT-2026-1','CNPM','HD bao thu','BC1','2099-10-02 08:00','P.301','DA_DUYET_CHO_CONG_BO')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (912,910,1)");
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (912,'GV_TUAN','CHU_TICH'), (912,'GV_HA','THU_KY'), (912,'GV_NAM','UY_VIEN')");
        String cu = db.queryForObject("SELECT email FROM nguoi_dung WHERE ma_nd = 'GV_NAM'", String.class);
        db.update("UPDATE nguoi_dung SET email = 'loi@example.test' WHERE ma_nd = 'GV_NAM'");
        try {
            NGUOI_NHAN.clear();
            String tin = send(gvu, 200, "/councils/912/publish", Map.of()).at("/message").asText();
            assertEquals(java.util.Set.copyOf(db.queryForList("SELECT email FROM nguoi_dung WHERE ma_nd IN ('GV_TUAN','GV_HA')", String.class)), java.util.Set.copyOf(NGUOI_NHAN));
            assertTrue(tin.contains("Đã gửi email báo 2 thành viên") && tin.contains("Chưa gửi được email báo"), tin);
            assertEquals("DA_CONG_BO", db.queryForObject("SELECT trang_thai FROM hoi_dong WHERE ma_hd = 912", String.class), "thư lỗi vẫn công bố");
            NGUOI_NHAN.clear();
            send(gvu, 409, "/councils/912/publish", Map.of());
            assertTrue(NGUOI_NHAN.isEmpty(), "bấm lại không gửi lần nữa");
        } finally {
            db.update("UPDATE nguoi_dung SET email = ? WHERE ma_nd = 'GV_NAM'", cu);
        }
        // đổi vai trò sau khi công bố: chỉ người bị đổi nhận thư
        send(bcn, 200, "/councils/912/members", Map.of("ly_do", "Đổi việc cho nhau", "thanh_vien", List.of(
                Map.of("ma_gv", "GV_TUAN", "vai_tro_hd", "CHU_TICH"), Map.of("ma_gv", "GV_HA", "vai_tro_hd", "UY_VIEN"), Map.of("ma_gv", "GV_NAM", "vai_tro_hd", "THU_KY"))));
        assertEquals(java.util.Set.copyOf(db.queryForList("SELECT email FROM nguoi_dung WHERE ma_nd IN ('GV_HA','GV_NAM')", String.class)), java.util.Set.copyOf(NGUOI_NHAN));
    }

    @Test
    void traLaiHoiDongVaXetBc1DeuBaoLyDo() throws Exception {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (912,'DOT-2026-1','CNPM','HD tra lai','BC1','2026-10-02 08:00','CHO_PHE_DUYET')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (912,910,1)");
        send(bcn, 422, "/councils/912/decide", Map.of("approve", false));
        send(bcn, 200, "/councils/912/decide", Map.of("approve", false, "ly_do", "Đổi Chủ tịch"));
        assertTrue(notices(tbm).contains("lập lại hội đồng. Lý do: Đổi Chủ tịch"), notices(tbm));
        state("DANG_THUC_HIEN");
        send(hd, 200, "/topics/910/gate", Map.of("moc", "BC1", "approve", false, "nhan_xet", "Thiếu sơ đồ"));
        assertTrue(notices(sv).contains("tham gia BC1: chưa đồng ý. Nhận xét: Thiếu sơ đồ"), notices(sv));
    }

    @Test
    void nhanXetTienDoKhongBiMat() throws Exception {
        state("DANG_THUC_HIEN");
        db.update("DELETE FROM nop_san_pham_dot WHERE ma_de_tai = 910");
        Map<String, Object> gap = Map.of("moc", "TUAN_BM04", "approve", true, "nhan_xet", "Nhận xét một");
        send(hd, 409, "/topics/910/gate", gap); // chưa có bài nộp: báo lỗi, không báo "đã ghi"
        db.update("INSERT INTO nop_san_pham_dot (ma_de_tai, moc_tien_do, tuan_thu, tep_bao_cao_url) VALUES (910,'TUAN_BM04',2,'/api/files/a.pdf')");
        send(hd, 200, "/topics/910/gate", gap);
        send(hd, 200, "/topics/910/gate", Map.of("danh_gia", "SUA_LAI", "nhan_xet", "Nhận xét hai"));
        send(hd, 200, "/topics/910/gate", Map.of("danh_gia", "DAT"));
        String luu = db.queryForObject("SELECT nhan_xet_gvhd FROM nop_san_pham_dot WHERE ma_de_tai = 910", String.class);
        assertTrue(luu.contains("Nhận xét một") && luu.contains("Nhận xét hai"), luu);
    }

    @Test
    void nguoiVaoNhomSauVanDuyetDuocDeCuong() throws Exception {
        db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash, dk_ma_dot, dk_trang_thai) VALUES ('24T9','Vao sau','vaosau@example.test','!','DOT-2026-1','DA_DUYET')");
        db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES ('24T9','SV')");
        db.update("DELETE FROM diem_hoc_phan_sv WHERE ma_de_tai = 910");
        state("CHO_KHOA_DUYET");
        send(gvu, 409, "/groups/910/add-member", Map.of("ma_sv", "24T9")); // đề cương đã chấm: vào sau sẽ thiếu điểm
        state("MOI_DANG_KY");
        send(gvu, 200, "/groups/910/add-member", Map.of("ma_sv", "24T9"));
        send(hd, 200, "/topics/910/approve-outline", Map.of("approve", true));
        assertEquals(0, db.queryForObject("SELECT count(*) FROM diem_hoc_phan_sv WHERE ma_de_tai = 910 AND a12_10 IS NOT NULL", Integer.class));
        db.update("DELETE FROM diem_hoc_phan_sv WHERE ma_de_tai = 910");
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv = '24T9'");
    }

    @Test
    void matKhauTuSinhKhacNhauVaDuocBao() throws Exception {
        String admin = login("ADMIN01", "ADMIN");
        JsonNode mot = send(admin, 200, "/admin/users", Map.of("ma_nd", "24T5", "ho_ten", "Mot", "email", "mot@example.test", "role", "SV")).at("/data/accounts/0/password");
        JsonNode hai = send(admin, 200, "/admin/users-import", Map.of("rows", List.of(
                Map.of("ma_nd", "24T6", "ho_ten", "Hai", "email", "hai@example.test", "roles", "SV"),
                Map.of("ma_nd", "24T7", "ho_ten", "Ngan", "email", "ngan@example.test", "roles", "SV", "password", "123456")))).get("data");
        assertEquals(1, hai.get("created").asInt(), "mật khẩu ngắn hơn 8 ký tự bị từ chối");
        String pw = hai.at("/accounts/0/password").asText();
        assertTrue(mot.asText().length() >= 8 && pw.length() >= 8 && !pw.equals(mot.asText()));
        assertTrue(encoder.matches(pw, db.queryForObject("SELECT mat_khau_hash FROM nguoi_dung WHERE ma_nd = '24T6'", String.class)));
        assertFalse(db.queryForObject("SELECT string_agg(coalesce(du_lieu_moi_json::text, ''), ' ') FROM (SELECT * FROM nhat_ky_he_thong ORDER BY ma_log DESC LIMIT 5) x", String.class).contains(pw));
    }

    @Test
    void tuChoiBaoVeThiKhongBaoDaChoPhep() throws Exception {
        state("DA_CHAM_BC2");
        send(sv, 200, "/topics/910/register-defense", Map.of());
        send(hd, 422, "/topics/910/defense-permit", Map.of("approve", false));
        send(hd, 200, "/topics/910/defense-permit", Map.of("approve", false, "ly_do", "Bổ sung kiểm thử"));
        assertTrue(notices(sv).contains("Lý do: Bổ sung kiểm thử"), notices(sv));
        String tin = notices(sv);
        assertTrue(tin.contains("chưa duyệt đơn đăng ký bảo vệ"), tin);
        assertFalse(tin.contains("đã duyệt đơn đăng ký bảo vệ"), tin);
        send(sv, 200, "/topics/910/register-defense", Map.of());
        send(hd, 200, "/topics/910/defense-permit", Map.of("approve", true));
        assertTrue(notices(sv).contains("đã duyệt đơn đăng ký bảo vệ"));
    }

    @Test
    void banChinhSuaKyLaiVaLuuChieu() throws Exception {
        state("DA_BAO_VE_CHO_SUA");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, ket_qua_bao_ve) VALUES (910,'22A1001D0102','DAT')");
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES "
                + "(910,'DOT-2026-1','CNPM','HD BC1','BC1','2026-10-01 08:00','DA_DOI_CHIEU_BAN_CUNG'), (911,'DOT-2026-1','CNPM','HD BV','BAO_VE','2026-12-01 08:00','DA_DOI_CHIEU_BAN_CUNG')");
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (910,'GV_TBM','THU_KY'), (911,'GV_HA','THU_KY')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (910,910,1), (911,910,1)");
        Map<String, Object> ban = Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.pdf");
        send(sv, 422, "/topics/910/bm11", Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.docx")); // sau bảo vệ chỉ nhận PDF
        send(sv, 200, "/topics/910/bm11", ban);
        String ky = "/bm11/" + db.queryForObject("SELECT ma_bm11 FROM xac_nhan_chinh_sua_bm11 WHERE ma_de_tai = 910", Long.class) + "/sign";
        Map<String, Object> gvhd = Map.of("who", "gvhd", "approve", true), thuKy = Map.of("who", "tk", "approve", true), nhan = Map.of("who", "gvu");

        send(gvu, 409, ky, nhan);
        send(hd, 200, ky, gvhd);
        send(gvu, 409, ky, nhan); // mới có một chữ ký
        send(login("GV_TBM", "GV"), 403, ky, thuKy); // Thư ký hội đồng BC1 không ký BM-11
        send(tk, 422, ky, Map.of("who", "tk", "approve", false));
        send(tk, 200, ky, Map.of("who", "tk", "approve", false, "ly_do", "Bổ sung chương 4"));
        assertTrue(notices(sv).contains("cần sửa tiếp"));
        String daKy = "SELECT xac_nhan_gvhd OR xac_nhan_thu_ky_hd OR giao_vu_nhan_luu_chieu FROM xac_nhan_chinh_sua_bm11 WHERE ma_de_tai = 910";
        assertEquals(false, db.queryForObject(daKy, Boolean.class));
        send(hd, 409, ky, gvhd); // chờ sinh viên nộp lại

        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
        send(sv, 200, "/topics/910/bm11", ban); // bị yêu cầu sửa tiếp thì được nộp dù quá hạn
        send(sv, 409, "/topics/910/bm11", ban);
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
        send(hd, 409, ky, Map.of("who", "gvhd", "approve", true, "tep", "/api/files/cu.pdf")); // đang xem bản cũ
        send(hd, 200, ky, gvhd);
        send(sv, 200, "/topics/910/bm11", ban);
        assertEquals(false, db.queryForObject(daKy, Boolean.class), "nộp bản mới thì chữ ký cũ mất hiệu lực");
        send(hd, 200, ky, gvhd);
        send(tk, 200, ky, thuKy);
        send(gvu, 200, ky, nhan);
        send(tk, 409, ky, Map.of("who", "tk", "approve", false, "ly_do", "x"));
    }

    @Test
    void quaHanBaoVeLaiThiKyVaKhoaSoDuoc() throws Exception {
        state("CHO_BAO_VE_LAI");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a22_55, diem_tong_ket, ket_qua_bao_ve) VALUES (910,'22A1001D0102',0,0,'KHONG_DAT')");
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (911,'DOT-2026-1','CNPM','HD BV','BAO_VE',CURRENT_DATE - 45,'DA_DOI_CHIEU_BAN_CUNG')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (911,910,1)");
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, noi_dung_hoi_dap, ky_thu_ky, ky_chu_tich) VALUES (911,910,'Hoi dap',true,true)");
        assertTrue(get("/state", bcn).contains("\"cho_bao_ve_lan_2\":true"), "ngày thứ 45 vẫn còn chờ");
        db.update("UPDATE hoi_dong SET ca_hop = CURRENT_DATE - 46 WHERE ma_hd = 911");
        assertFalse(get("/state", bcn).contains("\"cho_bao_ve_lan_2\":true"));
        send(gvu, 409, "/topics/910/lock-grades", Map.of());
        send(bcn, 409, "/grades/sign", Map.of()); // chưa đối chiếu bản giấy
        send(gvu, 200, "/councils/911/topics/910/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        send(gvu, 200, "/topics/910/lock-grades", Map.of());
        assertEquals("KHONG_DAT", db.queryForObject("SELECT trang_thai_de_tai FROM de_tai WHERE ma_de_tai = 910", String.class));
    }

    private void hoiDongBaoVe(int ma, int ngayTruoc) {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (?,'DOT-2026-1','CNPM','HD BV','BAO_VE',CURRENT_DATE - ?,'DA_NHAP_BIEN_BAN')", ma, ngayTruoc);
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (?,'GV_NAM','CHU_TICH'), (?,'GV_HA','THU_KY')", ma, ma);
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (?,910,1)", ma);
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, noi_dung_hoi_dap, ky_thu_ky, ky_chu_tich) VALUES (?,910,'Hoi dap',true,false)", ma);
    }

    @Test
    void chuTichChuaKyThiKhongKyDuyetDiem() throws Exception {
        state("KHONG_DAT");
        hoiDongBaoVe(913, 60);
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a11_5, a12_10, a13_15, a14_15, a22_55, diem_tong_ket, ket_qua_bao_ve) VALUES (910,'22A1001D0102',5,5,4,4,2,3,'KHONG_DAT')");
        send(bcn, 409, "/grades/sign", Map.of());
        send(gvu, 409, "/topics/910/lock-grades", Map.of());
        send(login("GV_NAM", "GV"), 200, "/councils/913/topics/910/chair-sign", Map.of());
        assertTrue(send(bcn, 409, "/grades/sign", Map.of()).toString().contains("đối chiếu với bản giấy"));
        send(gvu, 409, "/topics/910/lock-grades", Map.of());
        send(gvu, 200, "/councils/913/topics/910/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        send(gvu, 200, "/topics/910/lock-grades", Map.of());
    }

    @Test
    void nhomBaoVeLan2KhongBiKhoaTheoHanLan1() throws Exception {
        state("DA_BAO_VE_CHO_SUA");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, ket_qua_bao_ve) VALUES (910,'22A1001D0102','DAT')");
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
        Map<String, Object> ban = Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.pdf");
        hoiDongBaoVe(911, 30);
        send(sv, 409, "/topics/910/bm11", ban);
        hoiDongBaoVe(913, 2);
        send(sv, 409, "/topics/910/bm11", ban); // Chủ tịch chưa ký thì chưa có yêu cầu chỉnh sửa chính thức
        db.update("UPDATE bien_ban_hoi_dong SET ky_chu_tich = true WHERE ma_de_tai = 910");
        send(sv, 200, "/topics/910/bm11", ban);
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
    }

    @Test
    void xuatLaiDuocBienBanLan1() throws Exception {
        state("DA_BAO_VE_CHO_SUA");
        hoiDongBaoVe(911, 30);
        hoiDongBaoVe(913, 2);
        for (Object[] p : new Object[][] {{911, 3.0}, {913, 8.0}}) {
            db.update("INSERT INTO phieu_cham_hoi_dong (ma_hd, ma_gv, ma_de_tai, ma_sv, diem_ca_nhan) VALUES (?,'GV_HA',910,'22A1001D0102',?)", p);
        }
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a22_55, diem_tong_ket, ket_qua_bao_ve) VALUES (910,'22A1001D0102',8,7,'DAT')");
        String lan1 = bienBan(911), lan2 = bienBan(913);
        assertTrue(lan1.contains(">Ba<") && lan1.contains("Không đạt"), "lần 1 giữ đúng điểm lần 1");
        assertTrue(lan2.contains(">Tám<") && !lan2.contains("Không đạt"));
    }

    private String bienBan(int maHd) throws Exception {
        byte[] zip = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/councils/" + maHd + "/forms.zip")
                .header("Authorization", "Bearer " + gvu)).andReturn().getResponse().getContentAsByteArray();
        try (var z = new java.util.zip.ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                if (!e.getName().endsWith("Biên bản họp hội đồng bảo vệ.docx")) continue;
                var d = new java.util.zip.ZipInputStream(new ByteArrayInputStream(z.readAllBytes()));
                for (var x = d.getNextEntry(); x != null; x = d.getNextEntry()) {
                    if (x.getName().equals("word/document.xml")) return new String(d.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        return fail("không có BM-10c");
    }

    @Test
    void giuTungLanGopYPhanBien() throws Exception {
        state("DA_CHAM_BC2");
        db.update("DELETE FROM lich_su_tai_lieu WHERE ma_de_tai = 910");
        db.update("UPDATE de_tai SET ma_gvpb = 'GV_HA', pb_yeu_cau_sua = NULL, pb_phan_hoi = NULL, pb_tep_sua_url = NULL WHERE ma_de_tai = 910");
        String gopY = "/topics/910/pb-feedback", traLoi = "/topics/910/pb-response";
        send(tk, 200, gopY, Map.of("noi_dung", "Thieu kiem thu"));
        send(tk, 200, gopY, Map.of("noi_dung", "Thieu so do")); // chưa trả lời thì nối thêm
        send(sv, 422, traLoi, Map.of("noi_dung", "Da sua", "tep_url", "/api/files/l1.zip"));
        send(sv, 200, traLoi, Map.of("noi_dung", "Da bo sung", "tep_url", "/api/files/l1.docx"));
        send(tk, 200, gopY, Map.of("noi_dung", "Sua ket luan"));
        send(sv, 200, traLoi, Map.of("noi_dung", "Da sua ket luan", "tep_url", "/api/files/l2.pdf"));
        var lan = db.queryForList("SELECT concat_ws('|', phien_ban, gop_y, tra_loi, tep_url) FROM lich_su_tai_lieu WHERE ma_de_tai = 910 AND loai_tai_lieu = 'SUA_PHAN_BIEN' ORDER BY phien_ban", String.class);
        assertEquals(List.of("1|Thieu kiem thu\nThieu so do|Da bo sung|/api/files/l1.docx", "2|Sua ket luan|Da sua ket luan|/api/files/l2.pdf"), lan);
        assertTrue(get("/state", tk).contains("Da bo sung")); // phản biện xem lại được lần trước
        db.update("UPDATE de_tai SET pb_yeu_cau_sua = NULL, pb_phan_hoi = NULL, pb_tep_sua_url = NULL WHERE ma_de_tai = 910");
    }

    @Test
    void danhGiaDungBaiTuanDaChon() throws Exception {
        state("DANG_THUC_HIEN");
        Map<String, Object> tuan = new HashMap<>(Map.of("tuan_thu", 1, "tep_bao_cao_url", "/api/files/a.pdf"));
        send(sv, 422, "/topics/910/progress", Map.of("tuan_thu", 1, "tep_bao_cao_url", "/api/files/a.pptx")); // tài liệu chỉ nhận Word, PDF
        send(sv, 422, "/topics/910/progress", Map.of("tuan_thu", 1, "tep_bao_cao_url", "/api/files/a.pdf", "tep_source_url", "/api/files/a.pdf"));
        long bai1 = send(sv, 200, "/topics/910/progress", tuan).at("/data/ma_nop").asLong();
        tuan.put("tuan_thu", 2);
        long bai2 = send(sv, 200, "/topics/910/progress", tuan).at("/data/ma_nop").asLong();
        send(hd, 200, "/topics/910/gate", Map.of("ma_nop", bai1, "danh_gia", "DAT"));
        String muc = "SELECT danh_gia FROM nop_san_pham_dot WHERE ma_nop = ?";
        assertEquals("DAT", db.queryForObject(muc, String.class, bai1));
        assertNull(db.queryForObject(muc, String.class, bai2));
        send(hd, 200, "/topics/910/gate", Map.of("danh_gia", "SUA_LAI", "nhan_xet", "Viết rõ hơn"));
        assertEquals("SUA_LAI", db.queryForObject(muc, String.class, bai2));
        send(sv, 422, "/topics/910/comments", Collections.singletonMap("noi_dung", null));
        state("DA_CHAM_BC2");
        send(sv, 200, "/topics/910/progress", tuan); // nhật ký tuần ghi đến khoảng tuần 13, sau BC2 vẫn nộp
        state("KHONG_DU_DK");
        send(sv, 409, "/topics/910/progress", tuan);
    }

    @Test
    void nopLaiDeCuongSuaDuocNoiDung() throws Exception {
        state("CHO_SUA_DE_CUONG");
        String cu = db.queryForObject("SELECT ten_de_tai FROM de_tai WHERE ma_de_tai = 910", String.class);
        send(sv, 200, "/topics/910/resubmit-outline", Map.of("ten_de_tai", "Ten da sua", "muc_tieu", "Muc tieu moi", "de_cuong_bm03_url", "/api/files/b.pdf"));
        assertEquals("Ten da sua|Muc tieu moi", db.queryForObject("SELECT ten_de_tai || '|' || muc_tieu FROM de_tai WHERE ma_de_tai = 910", String.class));
        db.update("UPDATE de_tai SET ten_de_tai = ? WHERE ma_de_tai = 910", cu);
    }

    @Test
    void tuChoiPhaiBaoLyDoChoSinhVien() throws Exception {
        state("DANG_THUC_HIEN");
        db.update("UPDATE dot_do_an SET han_doi_de_tai = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
        db.update("UPDATE nguoi_dung SET dk_trang_thai = 'KHONG_DU_DK' WHERE ma_nd = '22A1001D0102'"); // chỉ sinh viên thiếu điều kiện mới nộp đơn
        long don = send(sv, 200, "/bm01", Map.of("ly_do", "Xin xet rieng")).at("/data/ma_bm01").asLong();
        send(bcn, 422, "/bm01/" + don + "/decide", Map.of("approve", false));
        send(bcn, 200, "/bm01/" + don + "/decide", Map.of("approve", false, "ly_do", "Con thieu mon"));
        long yc = send(sv, 200, "/topics/910/rename", Map.of("ten_moi", "Ten khac", "ly_do", "Ro hon")).at("/data/ma_yc").asLong();
        send(hd, 422, "/renames/" + yc + "/decide", Map.of("approve", false));
        send(hd, 200, "/renames/" + yc + "/decide", Map.of("approve", true));
        state("DA_CHAM_BC2");
        send(bcn, 409, "/renames/" + yc + "/decide", Map.of("approve", true)); // đã qua BC2
        send(bcn, 200, "/renames/" + yc + "/decide", Map.of("approve", false, "ly_do", "Da qua BC2"));
        String s = get("/state", sv);
        assertTrue(s.contains("Con thieu mon") && s.contains("Da qua BC2"), "sinh viên đọc được lý do");
    }

    @Test
    void daLapPhieuThiKhongDoiNguoi() throws Exception {
        state("DA_CHAM_BC2");
        db.update("UPDATE de_tai SET ma_gvpb = 'GV_HA' WHERE ma_de_tai = 910");
        db.update("INSERT INTO nhan_xet_bm07_bm08 (ma_de_tai, ma_gv, loai_phieu, noi_dung_nhan_xet, ket_luan_cho_bao_ve) VALUES (910,'GV_HA','BM08_GVPB','x',true), (910,'GV_DUNG','BM07_GVHD','x',true)");
        send(tbm, 409, "/topics/910/gvpb", Map.of("ma_gv", "GV_NAM"));
        send(tbm, 409, "/groups/910/assign-gvhd", Map.of("ma_gvhd", "GV_NAM", "ly_do", "Doi nguoi"));
        db.update("DELETE FROM nhan_xet_bm07_bm08 WHERE ma_de_tai = 910");
        send(tbm, 200, "/topics/910/gvpb", Map.of("ma_gv", "GV_NAM"));
    }

    @Test
    void taiKhoanTrungChuHoaVaPhienCu() throws Exception {
        String admin = login("ADMIN01", "ADMIN");
        String ma = "24X" + System.currentTimeMillis(); // đã có nhật ký thì không xóa được, nên mỗi lần chạy một mã
        Map<String, Object> moi = new HashMap<>(Map.of("ma_nd", ma, "ho_ten", "Nguoi moi", "email", ma + "@example.test", "role", "SV", "password", "matkhau-thu-1"));
        send(admin, 200, "/admin/users", moi);
        moi.put("ma_nd", ma.toLowerCase());
        moi.put("email", "khac@example.test");
        send(admin, 409, "/admin/users", moi);
        var dangNhap = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("identity", ma, "password", "matkhau-thu-1", "role", "SV")))).andReturn().getResponse();
        String phienCu = json.readTree(dangNhap.getContentAsString()).at("/data/token").asText();
        send(admin, 200, "/admin/users/" + ma + "/reset-password", Map.of());
        send(phienCu, 401, "/auth/change-password", Map.of("old_password", "matkhau-thu-1", "new_password", "matkhau-thu-2"));
    }

    @Test
    void dotMoiChuaBatDauThiVanDungDotDangChay() throws Exception {
        try {
            send(gvu, 422, "/admin/cohorts", Map.of("nam_hoc", "2098-2099", "ngay_bat_dau", db.queryForObject("SELECT ngay_ket_thuc::text FROM dot_do_an WHERE ma_dot = 'DOT-2026-1'", String.class), "ngay_ket_thuc", "2099-06-01"));
            send(gvu, 200, "/admin/cohorts", Map.of("nam_hoc", "2098-2099", "ngay_bat_dau", "2099-01-05", "ngay_ket_thuc", "2099-06-01"));
            assertEquals("DOT-2026-1", json.readTree(get("/state", gvu)).at("/data/dot_do_an/ma_dot").asText());
        } finally {
            db.update("DELETE FROM dot_do_an WHERE ma_dot LIKE 'DOT-2098-%'");
        }
    }

    @Test
    void vangBaoVeThiKhongDiem() throws Exception {
        state("DU_DK_BAO_VE");
        hoiDongBaoVe(913, 0);
        db.update("DELETE FROM bien_ban_hoi_dong WHERE ma_hd = 913");
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_CONG_BO' WHERE ma_hd = 913");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a11_5, a12_10, a13_15, a14_15) VALUES (910,'22A1001D0102',10,10,10,10)");
        send(tk, 200, "/councils/913/topics/910/scores", Map.of("vang_bao_ve", Map.of("22A1001D0102", true), "noi_dung_hoi_dap", "Vang bao ve"));
        assertEquals("0.00|0.00|KHONG_DAT", db.queryForObject("SELECT a22_55 || '|' || diem_tong_ket || '|' || ket_qua_bao_ve FROM diem_hoc_phan_sv WHERE ma_de_tai = 910", String.class));
        assertEquals("CHO_BAO_VE_LAI", db.queryForObject("SELECT trang_thai_de_tai FROM de_tai WHERE ma_de_tai = 910", String.class));
    }

    @Test
    void nhacSinhVienQuaEmail() throws Exception {
        String them = "INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash, trang_thai_khoa, dk_ma_dot, dk_trang_thai, dk_ghi_chu) VALUES (?,?,?,'!',?,'DOT-2026-1',?,?)";
        var hanCu = db.queryForObject("SELECT han_nop_don_bm01 FROM dot_do_an WHERE ma_dot = 'DOT-2026-1'", java.sql.Date.class);
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = CURRENT_DATE + 1 WHERE ma_dot = 'DOT-2026-1'");
        db.update(them, "25T1", "Du dieu kien", "du@example.test", false, "DU_DK", null);
        db.update(them, "25T2", "Thu bi tra", "loi@example.test", false, "KHONG_DU_DK", "Còn nợ học phí");
        db.update(them, "25T3", "Da khoa", "dakhoa@example.test", true, "KHONG_DU_DK", null);
        db.update(them, "25T4", "Thieu dieu kien", "thieu@example.test", false, "KHONG_DU_DK", "Thiếu 5 tín chỉ");
        db.update(them, "25T5", "Don duoc duyet", "donduyet@example.test", false, "KHONG_DU_DK", "Thiếu 2 tín chỉ");
        db.update(them, "25T6", "Cho ra soat", "chora@example.test", false, "CHO_RA_SOAT", null);
        db.update("INSERT INTO don_bm01 (ma_dot, ma_sv, ly_do, trang_thai) VALUES ('DOT-2026-1', '25T5', 'Xin xet rieng', 'DA_DUYET')");
        for (int i = 1; i <= 6; i++) db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES (?, 'SV')", "25T" + i);
        String capMk = "SELECT mat_khau_hash <> '!' FROM nguoi_dung WHERE ma_nd = ?";

        // gửi tài khoản: chỉ bạn Khoa đã duyệt hoặc có đơn xét riêng được duyệt
        send(gvu, 409, "/course-registration/send-accounts", Map.of("ma_sv", "25T1"));
        db.update("UPDATE nguoi_dung SET dk_trang_thai = 'DA_DUYET' WHERE ma_nd = '25T1'");
        send(gvu, 409, "/course-registration/send-accounts", Map.of("ma_sv", "25T4"));
        NGUOI_NHAN.clear();
        send(gvu, 200, "/course-registration/send-accounts", Map.of("ma_sv", ""));
        assertTrue(NGUOI_NHAN.containsAll(List.of("du@example.test", "donduyet@example.test")));
        for (String e : List.of("thieu@example.test", "chora@example.test", "loi@example.test")) assertFalse(NGUOI_NHAN.contains(e), e);
        assertFalse(db.queryForObject(capMk, Boolean.class, "25T4"));

        // nhắc: chỉ bạn chưa đủ điều kiện, còn hạn BM-01 thì được cấp mật khẩu để vào nộp đơn
        send(sv, 403, "/course-registration/remind", Map.of());
        send(gvu, 409, "/course-registration/remind", Map.of("ma_sv", "25T1"));
        NGUOI_NHAN.clear();
        JsonNode r = send(gvu, 200, "/course-registration/remind", Map.of("loi_nhan", "Hạn 30/12")).get("data");
        assertEquals(1, r.get("errors").size(), "thư lỗi thì báo, bạn khác vẫn nhận");
        assertTrue(NGUOI_NHAN.contains("thieu@example.test"));
        assertFalse(NGUOI_NHAN.contains("dakhoa@example.test"));
        assertFalse(NGUOI_NHAN.contains("du@example.test"));
        assertFalse(NGUOI_NHAN.contains("donduyet@example.test"));
        assertTrue(db.queryForObject(capMk, Boolean.class, "25T4"));
        assertFalse(db.queryForObject(capMk, Boolean.class, "25T2"), "thư lỗi thì chưa cấp mật khẩu");

        // hết hạn BM-01: vẫn nhắc nhưng không cấp tài khoản
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
        db.update("UPDATE nguoi_dung SET mat_khau_hash = '!' WHERE ma_nd = '25T4'");
        NGUOI_NHAN.clear();
        send(gvu, 200, "/course-registration/remind", Map.of("ma_sv", "25T4"));
        assertEquals(List.of("thieu@example.test"), NGUOI_NHAN);
        assertFalse(db.queryForObject(capMk, Boolean.class, "25T4"));
        db.update("DELETE FROM don_bm01 WHERE ma_sv LIKE '25T%'");
        db.update("DELETE FROM nguoi_dung_vai_tro WHERE ma_nd LIKE '25T%'");
        db.update("DELETE FROM nguoi_dung WHERE ma_nd LIKE '25T%'");
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = ? WHERE ma_dot = 'DOT-2026-1'", hanCu);
    }
}
