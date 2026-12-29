package vn.edu.hou.fit.doan.dangky;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/** Nhập form → duyệt danh sách → lập nhóm. Cần cơ sở dữ liệu trống riêng, xem LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongDangKyTuFormTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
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

    private String login(String id, String role) throws Exception {
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("identity", id, "password", "123456", "role", role)))).andReturn().getResponse();
        return json.readTree(res.getContentAsString()).at("/data/token").asText();
    }

    private JsonNode send(String token, int status, String path, Object body) throws Exception {
        var res = mvc.perform(post("/api" + path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andReturn().getResponse();
        String text = res.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(status, res.getStatus(), text);
        return json.readTree(text);
    }

    @BeforeEach
    @AfterEach
    void clean() {
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv LIKE '23T%'");
        db.update("DELETE FROM nhom_sv g WHERE ma_nhom <> 900 AND NOT EXISTS (SELECT 1 FROM thanh_vien_nhom t WHERE t.ma_nhom = g.ma_nhom)");
        db.update("DELETE FROM nguoi_dung_vai_tro WHERE ma_nd LIKE '23T%'");
        db.update("DELETE FROM nguoi_dung WHERE ma_nd LIKE '23T%'");
    }

    @Test
    void nhapLaiTinChiGiamThiRaSoatLai() throws Exception {
        String gvu = login("GVU01", "GVU");
        List<String> d = new ArrayList<>(FormDangKyTest.dong("23T0000001", "Sinh Viên 1", "2310A01KS", "0", "0"));
        d.set(7, "145");
        List<List<String>> tep = List.of(FormDangKyTest.TIEU_DE, d);
        send(gvu, 200, "/course-registration/import", Map.of("rows", tep));
        send(gvu, 200, "/course-registration/23T0000001/review", Map.of("eligible", true));
        String tt = "SELECT dk_trang_thai FROM nguoi_dung WHERE ma_nd = '23T0000001'";
        send(gvu, 200, "/course-registration/import", Map.of("rows", tep));
        assertEquals("DU_DK", db.queryForObject(tt, String.class), "nhập lại y hệt thì giữ kết quả");
        d.set(7, "90");
        assertTrue(send(gvu, 200, "/course-registration/import", Map.of("rows", tep)).at("/data/warnings").toString().contains("145 → 90"));
        assertEquals("CHO_RA_SOAT", db.queryForObject(tt, String.class));
        send(gvu, 200, "/course-registration/23T0000001/withdraw", Map.of("ly_do", "Nghi hoc"));
        send(gvu, 200, "/course-registration/import", Map.of("rows", tep));
        assertEquals("THOI_LAM", db.queryForObject(tt, String.class), "nhập lại không đưa người đã thôi làm vào lại");
    }

    @Test
    void nhapFormRoiLapNhom() throws Exception {
        String gvu = login("GVU01", "GVU"), bcn = login("BCN01", "BCN"), sv = login("22A1001D0101", "SV");
        List<List<String>> rows = new ArrayList<>(List.of(FormDangKyTest.TIEU_DE));
        for (int i = 1; i <= 3; i++) rows.add(FormDangKyTest.dong("23T000000" + i, List.of("Văn An", "Thị Bình", "Minh Châu").get(i - 1), "2310A01KS", i == 1 ? "ĐA_ABC" : "DA-abc", "Trần Tiến Dũng"));
        for (int i = 4; i <= 5; i++) rows.add(FormDangKyTest.dong("23T000000" + i, "Nhóm Thiếu " + i, "2310A01KS", "ĐA_XY", "0"));
        rows.add(FormDangKyTest.dong("23T0000006", "Chưa Có Nhóm", "2310A01KS", "0", "0"));
        rows.add(FormDangKyTest.dong("GV_HA", "Không Phải Sinh Viên", "2310A01KS", "0", "0"));
        Map<String, Object> file = Map.of("rows", rows);

        send(sv, 403, "/course-registration/import", file);
        JsonNode r = send(gvu, 200, "/course-registration/import", file).get("data");
        assertEquals(6, r.get("created").asInt());
        assertEquals(1, r.get("errors").size());
        r = send(gvu, 200, "/course-registration/import", file).get("data");
        assertEquals(0, r.get("created").asInt(), "nhập lại không tạo trùng");
        assertEquals(6, r.get("updated").asInt());

        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"identity\":\"23T0000001\",\"password\":\"!\"}")).andReturn().getResponse();
        assertEquals(401, login.getStatus(), "chưa được cấp mật khẩu thì chưa đăng nhập được");
        send(gvu, 409, "/course-registration/send-accounts", Map.of()); // chưa cấu hình máy chủ thư

        List<String> thieu = List.of("23T0000004", "23T0000005", "23T0000006");
        Map<String, Object> ghep = Map.of("members", thieu, "ma_truong_nhom", "23T0000005", "ma_bo_mon", "CNPM");
        send(gvu, 409, "/groups", ghep); // Khoa chưa duyệt danh sách
        send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 130, "so_tc_cu_nhan", 110));
        String choDuyet = "Ban Chủ nhiệm Khoa";
        assertTrue(send(gvu, 409, "/course-registration/send-accounts", Map.of("ma_sv", "23T0000001")).at("/message").asText().contains(choDuyet), "đủ điều kiện nhưng Khoa chưa duyệt thì chưa gửi");
        send(bcn, 200, "/course-registration/approve", Map.of());
        assertTrue(send(gvu, 409, "/course-registration/send-accounts", Map.of("ma_sv", "23T0000001")).at("/message").asText().contains("SMTP"), "Khoa duyệt rồi thì chỉ còn thiếu máy chủ thư");

        send(sv, 403, "/groups", ghep);
        send(sv, 403, "/groups/from-form", Map.of("ma_bo_mon", "DPT"));
        r = send(gvu, 200, "/groups/from-form", Map.of("ma_bo_mon", "DPT")).get("data");
        assertEquals(1, r.get("created").asInt());
        assertEquals(0, db.queryForObject("SELECT count(*) FROM thanh_vien_nhom WHERE ma_sv = '23T0000006'", Integer.class), "khai 0 thì chờ Giáo vụ ghép");
        assertTrue(r.get("errors").get(0).asText().contains("ĐA_XY"), "mã nhóm có 2 bạn thì báo lại");
        var g = db.queryForMap("SELECT g.ma_nhom, g.ten_nhom, g.ma_bo_mon, n.ma_gv FROM nhom_sv g JOIN thanh_vien_nhom t USING (ma_nhom) "
                + "JOIN nguyen_vong_gvhd n USING (ma_nhom) WHERE t.ma_sv = '23T0000002'");
        assertEquals("ĐA_ABC", g.get("ten_nhom"));
        assertEquals("CNPM", g.get("ma_bo_mon"), "bộ môn của giảng viên mong muốn");
        assertEquals("GV_DUNG", g.get("ma_gv"));

        send(gvu, 422, "/groups", Map.of("members", thieu.subList(0, 2), "ma_truong_nhom", "23T0000005", "ma_bo_mon", "CNPM"));
        send(gvu, 200, "/groups", ghep);
        send(gvu, 200, "/groups/" + g.get("ma_nhom") + "/leader", Map.of("ma_sv", "23T0000003"));
        assertEquals(List.of("23T0000003"), db.queryForList("SELECT ma_sv FROM thanh_vien_nhom WHERE la_truong_nhom AND ma_nhom = ?", String.class, g.get("ma_nhom")));
        send(gvu, 422, "/groups/" + g.get("ma_nhom") + "/leader", Map.of("ma_sv", "23T0000006"));
    }

    @Test
    void xemTruocRoiMoiLapNhom() throws Exception {
        String gvu = login("GVU01", "GVU"), bcn = login("BCN01", "BCN");
        List<List<String>> rows = new ArrayList<>(List.of(FormDangKyTest.TIEU_DE));
        String[][] khai = {{"Văn An", "ĐA_ABC", "ThS. Trần Tiến Dũng"}, {"Thị Bình", "ĐA_ABC", "Trần Tiến Dũng (đã làm việc)"}, {"Minh Châu", "DA_ABC", "Th.S Trần Tiến Dũng"},
                {"Văn Khang", "ĐA_KLN", "0"}, {"Thị Linh", "ĐA_KLN", "0"}, {"Văn Minh", "ĐA_KLN", "0"}, {"Văn Tú", "ĐA_TUV", "0"}};
        for (int i = 0; i < khai.length; i++) rows.add(FormDangKyTest.dong("23T000000" + (i + 1), khai[i][0], "2310A01KS", khai[i][1], khai[i][2]));
        assertEquals(7, send(gvu, 200, "/course-registration/import", Map.of("rows", rows)).at("/data/created").asInt());
        send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 130, "so_tc_cu_nhan", 110));
        send(bcn, 200, "/course-registration/approve", Map.of());
        send(bcn, 403, "/groups/from-form", Map.of("xem_truoc", true));

        JsonNode nhom = send(gvu, 200, "/groups/from-form", Map.of("xem_truoc", true)).at("/data/nhom");
        assertEquals(List.of("KHOP", "CAN_XEM", "CHUA_DUOC"), nhom.findValuesAsText("ket_qua"));
        assertEquals(0, db.queryForObject("SELECT count(*) FROM thanh_vien_nhom WHERE ma_sv LIKE '23T%'", Integer.class), "xem trước không ghi gì");
        String khop = nhom.get(0).get("khoa").asText(), canXem = nhom.get(1).get("khoa").asText(), chuaDuoc = nhom.get(2).get("khoa").asText();

        send(gvu, 422, "/groups/from-form", Map.of("ma_bo_mon", "CNPM", "chon", List.of()));
        send(gvu, 409, "/groups/from-form", Map.of("ma_bo_mon", "CNPM", "chon", List.of(khop, chuaDuoc)));
        send(gvu, 409, "/groups/from-form", Map.of("ma_bo_mon", "CNPM", "chon", List.of("23T0000001|23T0000002")));
        JsonNode lap = send(gvu, 200, "/groups/from-form", Map.of("ma_bo_mon", "CNPM", "chon", List.of(canXem)));
        assertEquals(1, lap.at("/data/created").asInt());
        // còn nhóm khớp bị bỏ chọn (3 bạn) và mã chỉ có 1 bạn
        int chuaKhai = send(gvu, 200, "/groups/from-form", Map.of("xem_truoc", true)).at("/data/chua_co_nhom").asInt(); // sinh viên mẫu không khai nhóm
        assertTrue(lap.get("message").asText().contains("2 mã nhóm chưa lập. Còn " + (chuaKhai + 4) + " sinh viên chưa có nhóm."), lap.toString());
        assertEquals(0, db.queryForObject("SELECT count(*) FROM thanh_vien_nhom WHERE ma_sv = '23T0000001'", Integer.class), "nhóm khớp nhưng Giáo vụ bỏ chọn");
        assertEquals(1, send(gvu, 200, "/groups/from-form", Map.of("ma_bo_mon", "CNPM")).at("/data/created").asInt(), "không gửi chọn thì chỉ lập nhóm khớp");
        assertEquals("GV_DUNG", db.queryForObject("SELECT ma_gv FROM nguyen_vong_gvhd JOIN thanh_vien_nhom USING (ma_nhom) WHERE ma_sv = '23T0000003'", String.class));

        // đặt trùng tên trong đợt thì nhóm sau được thêm số
        db.update("UPDATE nhom_sv SET ten_nhom = 'DA_ABC' WHERE ma_nhom = (SELECT ma_nhom FROM thanh_vien_nhom WHERE ma_sv = '23T0000004')");
        db.update("DELETE FROM nhom_sv WHERE ma_nhom = (SELECT ma_nhom FROM thanh_vien_nhom WHERE ma_sv = '23T0000001')");
        send(gvu, 200, "/groups/from-form", Map.of("ma_bo_mon", "CNPM", "chon", List.of(khop)));
        assertEquals("ĐA_ABC (2)", db.queryForObject("SELECT ten_nhom FROM nhom_sv JOIN thanh_vien_nhom USING (ma_nhom) WHERE ma_sv = '23T0000001'", String.class));
    }

    /** Mỗi hệ một mức tín chỉ, hệ theo đuôi KS của lớp; lớp không khớp loại đăng ký hoặc thiếu lớp thì để rà tay. */
    @Test
    void lapNhomTheoMaGhepTuMaSinhVien() throws Exception {
        String gvu = login("GVU01", "GVU"), bcn = login("BCN01", "BCN");
        String a = "23T0000001", b = "23T0000002", c = "23T0000003", d = "23T0000004", e = "23T0000005", f = "23T0000006";
        List<List<String>> rows = new ArrayList<>(List.of(FormDangKyTest.TIEU_DE));
        String[][] khai = {{a, a + "-" + b + "-" + c}, {b, c + " " + b + " " + a}, {c, a + "," + b}, {d, d + "-" + e + "-" + f}, {e, d + "-" + e + "-" + f}, {f, "0"}};
        for (String[] x : khai) rows.add(FormDangKyTest.dong(x[0], "Sinh Viên " + x[0], "2310A01KS", x[1], "0"));
        assertEquals(6, send(gvu, 200, "/course-registration/import", Map.of("rows", rows)).at("/data/created").asInt());
        send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 130, "so_tc_cu_nhan", 110));
        send(bcn, 200, "/course-registration/approve", Map.of());
        JsonNode r = send(gvu, 200, "/groups/from-form", Map.of("ma_bo_mon", "CNPM")).get("data");
        assertEquals(1, r.get("created").asInt());
        assertEquals(1, r.get("errors").size());
        assertTrue(r.get("errors").get(0).asText().contains(": " + f + " chưa khai cùng nhóm"), r.toString());
        assertEquals(3, db.queryForObject("SELECT count(*) FROM thanh_vien_nhom WHERE ma_nhom = (SELECT ma_nhom FROM thanh_vien_nhom WHERE ma_sv = '23T0000001')", Integer.class));
        assertTrue(db.queryForObject("SELECT ten_nhom FROM nhom_sv JOIN thanh_vien_nhom USING (ma_nhom) WHERE ma_sv = '23T0000001'", String.class).startsWith("Nhóm "));
    }

    @Test
    void doiChieuTinChiTheoHe() throws Exception {
        String gvu = login("GVU01", "GVU");
        String[][] sv = {{"1", "2310A01KS", "140", "1"}, {"2", "2310A01KS", "139", "1"}, {"3", "2310A01", "115", "2"}, {"4", "2310A01", "114", "2"},
                {"5", "2310A01", "148", "1"}, {"6", "2310A01KS", "148", "2"}, {"7", "", "148", "1"}};
        List<List<String>> rows = new ArrayList<>(List.of(FormDangKyTest.TIEU_DE));
        for (String[] x : sv) {
            List<String> d = new ArrayList<>(FormDangKyTest.dong("23T000000" + x[0], "Sinh Viên " + x[0], x[1], "0", "0"));
            d.set(7, x[2]);
            d.set(12, x[3]);
            rows.add(d);
        }
        assertEquals(3, send(gvu, 200, "/course-registration/import", Map.of("rows", rows)).at("/data/warnings").size());
        send(gvu, 422, "/course-registration/auto-check", Map.of("so_tc_ky_su", 140));
        assertEquals(3, send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 140, "so_tc_cu_nhan", 115)).at("/data/warnings").size());
        assertEquals(List.of("DU_DK", "KHONG_DU_DK", "DU_DK", "KHONG_DU_DK", "CHO_RA_SOAT", "CHO_RA_SOAT", "CHO_RA_SOAT"),
                db.queryForList("SELECT dk_trang_thai FROM nguoi_dung WHERE ma_nd LIKE '23T%' ORDER BY ma_nd", String.class));
        assertEquals("mới tích lũy 139/140 tín chỉ", db.queryForObject("SELECT dk_ghi_chu FROM nguoi_dung WHERE ma_nd = '23T0000002'", String.class));
        send(gvu, 200, "/course-registration/23T0000005/review", Map.of("eligible", true));

        // nhập nhầm mức tín chỉ thì sửa rồi đối chiếu lại được; kết luận Giáo vụ tự ghi thì giữ nguyên
        send(gvu, 200, "/course-registration/23T0000004/review", Map.of("eligible", false, "ghi_chu", "còn nợ học phí"));
        send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 139, "so_tc_cu_nhan", 110));
        assertEquals(List.of("DU_DK", "DU_DK", "DU_DK", "KHONG_DU_DK", "DU_DK", "CHO_RA_SOAT", "CHO_RA_SOAT"),
                db.queryForList("SELECT dk_trang_thai FROM nguoi_dung WHERE ma_nd LIKE '23T%' ORDER BY ma_nd", String.class));
        assertTrue(send(gvu, 200, "/course-registration/auto-check", Map.of("so_tc_ky_su", 140, "so_tc_cu_nhan", 110)).at("/data/warnings").toString()
                .contains("23T0000002): đang ghi đủ điều kiện nhưng mới tích lũy 139/140"), "nâng mức thì nhắc, không tự đổi");
    }
}
