package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipInputStream;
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

/** Đơn xin hoãn bảo vệ của từng sinh viên (Phụ lục 20.1, mục 6c) và điểm lẻ một chữ số (6a). Cần cơ sở dữ liệu trống riêng, xem LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongHoanBaoVeTest {
    private static final String A = "22A1001D0101", B = "22A1001D0102", DON = "/councils/920/topics/920/postpone-request", DIEM = "/councils/920/topics/920/scores";

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
        r.add("app.ai.base-url", () -> "");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired vn.edu.hou.fit.doan.tracuu.ReminderService reminders;

    private String a, b, tk, ct, tbm, bcn, gvu;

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

    private JsonNode state(String token) throws Exception {
        return json.readTree(mvc.perform(get("/api/state").header("Authorization", "Bearer " + token)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).get("data");
    }

    private String topic() { return db.queryForObject("SELECT trang_thai_de_tai FROM de_tai WHERE ma_de_tai = 920", String.class); }

    private String row(String sv, String cols) {
        return db.queryForObject("SELECT concat_ws('|', " + cols + ") FROM diem_hoc_phan_sv WHERE ma_de_tai = 920 AND ma_sv = ?", String.class, sv);
    }

    private long don(String sv) { return db.queryForObject("SELECT max(ma_don) FROM don_hoan_bao_ve WHERE ma_sv = ?", Long.class, sv); }

    private static Map<String, Object> diem(String sv, double d) {
        return Map.of("scores", Map.of(sv, Map.of("GV_NAM", d, "GV_HA", d, "GV_TUAN", d)), "noi_dung_hoi_dap", "Hoi dap");
    }

    private Map<String, Object> hoiDong(int sauNgay) {
        return Map.of("ten_hd", "HD sau", "loai_hd", "BAO_VE", "ca_hop", LocalDate.now().plusDays(sauNgay) + "T08:00", "de_tai_ids", List.of(920),
                "thanh_vien", List.of(Map.of("ma_gv", "GV_NAM", "vai_tro_hd", "CHU_TICH"), Map.of("ma_gv", "GV_HA", "vai_tro_hd", "THU_KY"), Map.of("ma_gv", "GV_TUAN", "vai_tro_hd", "UY_VIEN")));
    }

    /** Chưa đến ngày họp thì chưa nhập điểm được: lùi mọi buổi để buổi này rơi vào hôm nay, khoảng cách giữa các buổi giữ nguyên. */
    private int denNgay(long hd) {
        int n = db.queryForObject("SELECT ca_hop::date - CURRENT_DATE FROM hoi_dong WHERE ma_hd = ?", Integer.class, hd);
        db.update("UPDATE hoi_dong SET ca_hop = ca_hop - make_interval(days => ?)", n);
        return n;
    }

    @BeforeAll
    void users() throws Exception {
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (920,'DOT-2026-1','CNPM','Nhom hoan','GV_DUNG','DA_PHAN_GVHD')");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (920,'DOT-2026-1',?,true), (920,'DOT-2026-1',?,false)", A, B);
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (920,920,'DATN','De tai hoan',true,'DU_DK_BAO_VE')");
        a = login(A, "SV");
        b = login(B, "SV");
        tk = login("GV_HA", "GV");
        ct = login("GV_NAM", "GV");
        tbm = login("GV_TBM", "TBM");
        bcn = login("BCN01", "BCN");
        gvu = login("GVU01", "GVU");
    }

    @BeforeEach
    void buoiDau() {
        for (String t : List.of("don_hoan_bao_ve", "ket_qua_tung_buoi", "phieu_cham_hoi_dong", "bien_ban_hoi_dong", "phan_bo_de_tai_hoi_dong", "xac_nhan_chinh_sua_bm11", "diem_hoc_phan_sv"))
            db.update("DELETE FROM " + t + " WHERE ma_de_tai = 920");
        db.update("DELETE FROM thanh_vien_hoi_dong");
        db.update("DELETE FROM hoi_dong");
        db.update("UPDATE de_tai SET trang_thai_de_tai = 'DU_DK_BAO_VE' WHERE ma_de_tai = 920");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a11_5, a12_10, a13_15, a14_15) VALUES (920,?,8,8,8,8), (920,?,8,8,8,8)", A, B);
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (920,'DOT-2026-1','CNPM','HD dau','BAO_VE',CURRENT_DATE,'DA_CONG_BO')");
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (920,'GV_NAM','CHU_TICH'), (920,'GV_HA','THU_KY'), (920,'GV_TUAN','UY_VIEN')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (920,920,1)");
    }

    @Test
    void motBanHoanCacBanKhacVanBaoVe() throws Exception {
        send(a, 422, DON, Map.of());
        send(tk, 403, DON, Map.of("ly_do", "x"));
        send(a, 200, DON, Map.of("ly_do", "Phai nhap vien"));
        send(a, 409, DON, Map.of("ly_do", "Lan nua"));
        send(tk, 409, DIEM, diem(B, 8)); // đơn chưa được trả lời
        String duyet = "/councils/postpone-requests/" + don(A) + "/decide";
        send(a, 403, duyet, Map.of("approve", true));
        send(bcn, 422, duyet, Map.of("approve", false));
        send(bcn, 200, duyet, Map.of("approve", false, "ly_do", "Thieu giay to"));
        send(bcn, 409, duyet, Map.of("approve", true));
        assertEquals("Thieu giay to", state(a).at("/don_hoan_bao_ve/0/ly_do_tu_choi").asText());
        send(a, 200, DON, Map.of("ly_do", "Phai nhap vien, co giay"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));

        // lý do chỉ người nộp, Khoa và Giáo vụ thấy
        assertTrue(state(b).get("don_hoan_bao_ve").isEmpty());
        assertFalse(state(tk).get("don_hoan_bao_ve").toString().contains("nhap vien"));
        assertEquals("[\"" + B + "\"]", state(tk).at("/phan_bo_de_tai_hoi_dong/0/sv_du_cham").toString());

        send(tk, 200, DIEM, diem(B, 8));
        assertEquals("DAT", row(B, "ket_qua_bao_ve"));
        assertEquals("", row(A, "a22_55, diem_tong_ket, ket_qua_bao_ve"), "được hoãn thì chưa có điểm, không bị 0");
        assertEquals("DA_BAO_VE_CHO_SUA", topic());
        send(b, 409, DON, Map.of("ly_do", "Muon qua"));
        send(tbm, 409, "/councils", hoiDong(60)); // biên bản lần đầu chưa ký
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        String bb = bienBan(920);
        assertTrue(bb.contains("Trần Thảo Vy") && !bb.contains("Nguyễn Minh Khôi"), "biên bản không ghi người được hoãn");

        // bạn đã đạt được ký, khóa điểm trước; đề tài vẫn mở cho người được hoãn
        send(bcn, 409, "/grades/sign", Map.of()); // chưa đối chiếu bản giấy
        daNhanLuuChieu(B);
        send(gvu, 409, "/topics/920/lock-grades", Map.of()); // chưa đối chiếu bản giấy
        assertEquals("[\"" + B + "\"]", state(gvu).at("/phan_bo_de_tai_hoi_dong/0/sv_du_cham").toString(), "Giáo vụ thấy điểm từng người để đối chiếu");
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        assertEquals("true|false", row(B, "bcn_ky_duyet::text") + "|" + row(A, "bcn_ky_duyet::text"));
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("true|false", row(B, "da_khoa_so_hoc_phan::text") + "|" + row(A, "da_khoa_so_hoc_phan::text"));
        assertEquals("DA_BAO_VE_CHO_SUA", topic());

        // buổi sau không bị giới hạn 45 ngày vì đây vẫn là lần bảo vệ đầu của bạn được hoãn
        long hd = json.readTree(send(tbm, 200, "/councils", hoiDong(60))).at("/data/ma_hd").asLong();
        send(tbm, 409, "/councils", hoiDong(61));
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_CONG_BO' WHERE ma_hd = ?", hd);
        send(tk, 409, "/councils/" + hd + "/topics/920/scores", Map.of("vang_bao_ve", Map.of(A, true), "noi_dung_hoi_dap", "Vang")); // chưa đến ngày họp
        denNgay(hd);
        send(tk, 200, "/councils/" + hd + "/topics/920/scores", Map.of("vang_bao_ve", Map.of(A, true), "noi_dung_hoi_dap", "Vang"));
        assertEquals("0.00|0.00|KHONG_DAT", row(A, "a22_55, diem_tong_ket, ket_qua_bao_ve"));
        assertEquals("DAT", row(B, "ket_qua_bao_ve"));
        send(ct, 200, "/councils/" + hd + "/topics/920/chair-sign", Map.of());
        send(gvu, 409, "/topics/920/lock-grades", Map.of()); // còn lượt bảo vệ lần 2
        String buoi1 = bienBan(920), buoi2 = bienBan(hd);
        assertTrue(buoi2.contains("Nguyễn Minh Khôi") && !buoi2.contains("Trần Thảo Vy"), "buổi sau chỉ có người được hoãn, kể cả khi vắng");
        send(tbm, 409, "/councils", hoiDong(46));
        send(gvu, 200, "/councils/" + hd + "/topics/920/verify-hardcopy", Map.of("approve", true));
        long hd3 = json.readTree(send(tbm, 200, "/councils", hoiDong(45))).at("/data/ma_hd").asLong();
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_CONG_BO' WHERE ma_hd = ?", hd3);
        int lui = denNgay(hd3);
        send(tk, 200, "/councils/" + hd3 + "/topics/920/scores", diem(A, 1));
        send(ct, 200, "/councils/" + hd3 + "/topics/920/chair-sign", Map.of());
        db.update("UPDATE hoi_dong SET ca_hop = ca_hop + make_interval(days => ?)", lui); // trả lại ngày cũ để so với biên bản đã xuất
        assertEquals(buoi1, bienBan(920), "biên bản buổi trước không đổi vì buổi sau");
        assertEquals(buoi2, bienBan(hd), "biên bản buổi trước không đổi vì buổi sau");
        send(tbm, 409, "/councils", hoiDong(46)); // không có lần ba
        send(gvu, 200, "/councils/" + hd3 + "/topics/920/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        // A đạt ở lần 2 (4,2 điểm) nên phải nộp bản chỉnh sửa của mình
        assertTrue(send(gvu, 409, "/topics/920/lock-grades", Map.of()).contains("3 xác nhận"));
        daNhanLuuChieu(A);
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("HOAN_THANH_LUU_CHIEU", topic());
    }

    @Test
    void caNhomDuocHoanThiRutKhoiHoiDong() throws Exception {
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(b, 200, DON, Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));
        send(bcn, 200, "/councils/postpone-requests/" + don(B) + "/decide", Map.of("approve", true));
        assertEquals(0, db.queryForObject("SELECT count(*) FROM phan_bo_de_tai_hoi_dong WHERE ma_de_tai = 920", Integer.class));
        assertEquals("DU_DK_BAO_VE", topic());
        long hd = json.readTree(send(tbm, 200, "/councils", hoiDong(20))).at("/data/ma_hd").asLong();
        assertEquals(2, state(tk).at("/phan_bo_de_tai_hoi_dong/0/sv_du_cham").size());
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_CONG_BO' WHERE ma_hd = ?", hd);
        assertTrue(send(a, 409, "/councils/" + hd + "/topics/920/postpone-request", Map.of("ly_do", "Lai om")).contains("một lần"));
        Map<String, Object> d = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8);
        denNgay(hd);
        send(tk, 200, "/councils/" + hd + "/topics/920/scores", Map.of("scores", Map.of(A, d, B, d)));
        assertEquals("DAT|DAT", row(A, "ket_qua_bao_ve") + "|" + row(B, "ket_qua_bao_ve"));
    }

    @Test
    void banDaDatKhoaSoTruocKhongChoBanBoBaoVe() throws Exception {
        send(tk, 200, DIEM, Map.of("scores", diem(B, 8).get("scores"), "vang_bao_ve", Map.of(A, true), "noi_dung_hoi_dap", "A vang mat"));
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        assertEquals("[\"" + A + "\"]", state(gvu).at("/de_tai/0/sv_chua_ket_qua").toString());
        send(bcn, 200, "/grades/sign", Map.of());
        assertEquals("true|false", row(B, "bcn_ky_duyet::text") + "|" + row(A, "bcn_ky_duyet::text"));
        send(gvu, 409, "/topics/920/lock-grades", Map.of()); // B chưa nộp lưu chiểu
        daNhanLuuChieu(B);
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("true|false", row(B, "da_khoa_so_hoc_phan::text") + "|" + row(A, "da_khoa_so_hoc_phan::text"));
        assertTrue(send(gvu, 409, "/topics/920/lock-grades", Map.of()).contains("đang chờ bảo vệ"));
        // A vẫn còn quyền bảo vệ lần 2
        long hd = json.readTree(send(tbm, 200, "/councils", hoiDong(30))).at("/data/ma_hd").asLong();
        send(bcn, 200, "/councils/" + hd + "/topics/920/postpone", Map.of("ly_do", "A bo han"));
        db.update("UPDATE hoi_dong SET ca_hop = ca_hop - interval '46 days' WHERE ma_hd = 920");
        send(bcn, 200, "/grades/sign", Map.of());
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("DAT|true|KHONG_DAT|true", row(B, "ket_qua_bao_ve, da_khoa_so_hoc_phan::text") + "|" + row(A, "ket_qua_bao_ve, da_khoa_so_hoc_phan::text"));
        assertEquals("HOAN_THANH_LUU_CHIEU", topic());
    }

    @Test
    void banConLaiKhongDatThiVanChoBaoVeTiep() throws Exception {
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));
        send(tk, 200, DIEM, diem(B, 0));
        assertEquals("CHO_BAO_VE_LAI", topic());
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        assertTrue(send(tbm, 409, "/councils", hoiDong(30)).contains("chưa đối chiếu với bản giấy"));
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        // trong 45 ngày thì cả hai cùng bảo vệ: B lần 2, A lần đầu
        send(tbm, 200, "/councils", hoiDong(30));
        JsonNode slots = state(tk).get("phan_bo_de_tai_hoi_dong");
        assertEquals(2, slots.size());
        for (JsonNode p : slots) assertEquals(p.get("ma_hd").asLong() == 920 ? 1 : 2, p.get("sv_du_cham").size());
    }

    @Test
    void thieuDiemThanhPhanThiChuaLapDuocBienBan() throws Exception {
        db.update("UPDATE diem_hoc_phan_sv SET a12_10 = NULL WHERE ma_de_tai = 920 AND ma_sv = ?", B);
        Map<String, Object> d = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8), ca = Map.of("scores", Map.of(A, d, B, d), "noi_dung_hoi_dap", "Hoi dap");
        String loi = send(tk, 409, DIEM, ca);
        assertTrue(loi.contains("(A12)") && loi.contains("Giảng viên hướng dẫn nhập"), loi);
        assertNull(db.queryForObject("SELECT diem_tong_ket FROM diem_hoc_phan_sv WHERE ma_de_tai = 920 AND ma_sv = ?", java.math.BigDecimal.class, B));
        // bạn thiếu điểm mà vắng thì chắc chắn 0 điểm, không giữ biên bản của cả nhóm
        send(tk, 200, DIEM, Map.of("scores", Map.of(A, d), "vang_bao_ve", Map.of(B, true), "noi_dung_hoi_dap", "Vang"));
        db.update("UPDATE diem_hoc_phan_sv SET a12_10 = 8 WHERE ma_de_tai = 920 AND ma_sv = ?", B);
        send(tk, 200, DIEM, ca);
    }

    @Test
    void diemChiLeMotChuSo() throws Exception {
        assertTrue(send(ct, 422, "/councils/920/topics/920/my-score", Map.of("scores", Map.of(A, 7.25))).contains("một chữ số thập phân"));
        send(ct, 200, "/councils/920/topics/920/my-score", Map.of("scores", Map.of(A, "7.50")));
        send(a, 409, DON, Map.of("ly_do", "Om")); // hội đồng đã chấm thì không xin hoãn được nữa
    }

    private void daNhanLuuChieu(String sv) {
        db.update("INSERT INTO xac_nhan_chinh_sua_bm11 (ma_de_tai, noi_dung_da_sua, tep_bao_cao_luu_chieu_url, xac_nhan_gvhd, xac_nhan_thu_ky_hd, giao_vu_nhan_luu_chieu) SELECT 920,'x','/api/files/x.pdf',true,true,true "
                + "WHERE NOT EXISTS (SELECT 1 FROM xac_nhan_chinh_sua_bm11 WHERE ma_de_tai = 920)");
        db.update("UPDATE diem_hoc_phan_sv SET xac_nhan_chinh_sua = 'XONG' WHERE ma_de_tai = 920 AND ma_sv = ?", sv);
    }

    /** Bạn đã đạt và đã xong bản chỉnh sửa không bị buổi sau của bạn cùng nhóm kéo lại; bạn bảo vệ sau nộp bản riêng. */
    @Test
    void buoiSauKhongKeoLaiBanDaXong() throws Exception {
        int truoc = soLanBaoKyLai();
        Map<String, Object> ban = Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.pdf");
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));
        send(tk, 200, DIEM, diem(B, 8));
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        send(b, 200, "/topics/920/bm11", ban);
        kyBanChinhSua();
        assertEquals("XONG", row(B, "xac_nhan_chinh_sua"));
        send(b, 409, "/topics/920/bm11", ban); // đã xong thì không nộp lại
        assertTrue(state(gvu).at("/de_tai/0/sv_khoa_so_duoc").isEmpty(), "Khoa chưa ký điểm");

        long hd = json.readTree(send(tbm, 200, "/councils", hoiDong(20))).at("/data/ma_hd").asLong();
        db.update("UPDATE hoi_dong SET trang_thai = 'DA_CONG_BO' WHERE ma_hd = ?", hd);
        denNgay(hd);
        send(tk, 200, "/councils/" + hd + "/topics/920/scores", diem(A, 8));
        // biên bản buổi sau chưa ký: A chờ, còn B vẫn được Khoa ký và khóa sổ
        assertEquals("true|false", state(a).at("/de_tai/0/cho_ky_bien_ban").asText() + "|" + state(b).at("/de_tai/0/cho_ky_bien_ban").asText());
        assertEquals("DA_BAO_VE_CHO_SUA", state(b).at("/de_tai/0/trang_thai_de_tai").asText());
        assertEquals("XONG|", row(B, "xac_nhan_chinh_sua") + "|" + row(A, "xac_nhan_chinh_sua"));
        assertEquals(truoc, soLanBaoKyLai());
        send(bcn, 200, "/grades/sign", Map.of());
        assertEquals("[\"" + B + "\"]", state(gvu).at("/de_tai/0/sv_khoa_so_duoc").toString());
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("true|false", row(B, "da_khoa_so_hoc_phan::text") + "|" + row(A, "da_khoa_so_hoc_phan::text"));
        assertEquals("DA_BAO_VE_CHO_SUA", topic());

        send(ct, 200, "/councils/" + hd + "/topics/920/chair-sign", Map.of());
        send(gvu, 200, "/councils/" + hd + "/topics/920/verify-hardcopy", Map.of("approve", true));
        send(bcn, 200, "/grades/sign", Map.of());
        send(gvu, 409, "/topics/920/lock-grades", Map.of()); // A chưa nộp bản chỉnh sửa
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE + 1 WHERE ma_dot = 'DOT-2026-1'");
        var nhac = reminders.pending(n -> n == 1, false);
        assertTrue(nhac.getOrDefault(A, List.of()).toString().contains("Nộp bản chỉnh sửa"), nhac.toString());
        assertFalse(nhac.getOrDefault(B, List.of()).toString().contains("Nộp bản chỉnh sửa"), "đã xong thì không nhắc");
        send(a, 200, "/topics/920/bm11", ban);
        assertEquals("DANG_XET", row(A, "xac_nhan_chinh_sua"));
        kyBanChinhSua();
        send(gvu, 200, "/topics/920/lock-grades", Map.of());
        assertEquals("HOAN_THANH_LUU_CHIEU", topic());
    }

    private void kyBanChinhSua() throws Exception {
        String ky = "/bm11/" + db.queryForObject("SELECT ma_bm11 FROM xac_nhan_chinh_sua_bm11 WHERE ma_de_tai = 920", Long.class) + "/sign";
        send(login("GV_DUNG", "GV"), 200, ky, Map.of("who", "gvhd", "approve", true));
        send(tk, 200, ky, Map.of("who", "tk", "approve", true));
        send(gvu, 200, ky, Map.of("who", "gvu"));
    }

    /** Sửa điểm của chính người đã nộp bản chỉnh sửa thì bản đó phải xác nhận lại. */
    @Test
    void suaDiemThiXacNhanLaiBanChinhSua() throws Exception {
        int truoc = soLanBaoKyLai();
        Map<String, Object> d = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8), hai = Map.of("scores", Map.of(A, d, B, d), "noi_dung_hoi_dap", "Hoi dap");
        send(tk, 200, DIEM, hai);
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        send(a, 200, "/topics/920/bm11", Map.of("noi_dung_da_sua", "Da sua", "tep_bao_cao_luu_chieu_url", "/api/files/x.pdf"));
        assertEquals("DANG_XET|DANG_XET", row(A, "xac_nhan_chinh_sua") + "|" + row(B, "xac_nhan_chinh_sua"));
        db.update("UPDATE xac_nhan_chinh_sua_bm11 SET xac_nhan_gvhd = true WHERE ma_de_tai = 920");
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", false, "ly_do", "Ban giay ghi khac"));
        Map<String, Object> lai = new HashMap<>(hai);
        lai.put("yeu_cau_chinh_sua", "Bo sung chuong 3");
        send(tk, 200, DIEM, lai);
        assertEquals(truoc + 1, soLanBaoKyLai());
        assertEquals("false|Bo sung chuong 3", db.queryForObject("SELECT xac_nhan_gvhd::text || '|' || yeu_cau_sua_tiep FROM xac_nhan_chinh_sua_bm11 WHERE ma_de_tai = 920", String.class));
    }

    @Test
    void phieuChamKhopBienBan() throws Exception {
        String phieu = "/councils/920/topics/920/my-score";
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(ct, 409, phieu, Map.of("scores", Map.of(B, 8))); // chờ Khoa trả lời đơn
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", false, "ly_do", "Thieu giay to"));
        send(ct, 200, phieu, Map.of("scores", Map.of(A, 8, B, 8)));
        Map<String, Object> d = Map.of("GV_NAM", 8, "GV_HA", 8, "GV_TUAN", 8);
        send(tk, 200, DIEM, Map.of("scores", Map.of(A, d, B, d)));
        send(ct, 409, phieu, Map.of("scores", Map.of(A, 2))); // đã có biên bản
        send(tk, 200, DIEM, Map.of("vang_bao_ve", Map.of(A, true), "noi_dung_hoi_dap", "Vang")); // sửa lại: A vắng, B giữ điểm cũ
        assertEquals(0, db.queryForObject("SELECT count(*) FROM phieu_cham_hoi_dong WHERE ma_de_tai = 920 AND ma_sv = ?", Integer.class, A));
        assertEquals("KHONG_DAT|DAT", row(A, "ket_qua_bao_ve") + "|" + row(B, "ket_qua_bao_ve"));
        assertEquals(1, state(tk).get("ket_qua_tung_buoi").findValues("vang").stream().filter(JsonNode::asBoolean).count());
        send(tbm, 422, "/councils", hoiDong(-1)); // ngày họp đã qua
    }

    @Test
    void caNhomHoanThiKhongBiKhoaHanChinhSua() throws Exception {
        for (String t : List.of(a, b)) send(t, 200, DON, Map.of("ly_do", "Om"));
        for (String sv : List.of(A, B)) send(bcn, 200, "/councils/postpone-requests/" + don(sv) + "/decide", Map.of("approve", true));
        db.update("UPDATE de_tai SET trang_thai_de_tai = 'DA_BAO_VE_CHO_SUA' WHERE ma_de_tai = 920");
        var han = db.queryForObject("SELECT han_chinh_sua_bm11 FROM dot_do_an WHERE ma_dot = 'DOT-2026-1'", java.sql.Date.class);
        db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
        try {
            assertFalse(send(a, 422, "/topics/920/bm11", Map.of()).contains("quá hạn"));
        } finally {
            db.update("UPDATE dot_do_an SET han_chinh_sua_bm11 = ? WHERE ma_dot = 'DOT-2026-1'", han);
        }
    }

    @Test
    void lapBuoiSauKhongLamMatLuotCuaBanChuaDat() throws Exception {
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));
        send(tk, 200, DIEM, diem(B, 0));
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        String loi = send(tbm, 409, "/councils", hoiDong(46));
        assertTrue(loi.contains("Trần Thảo Vy") && loi.contains("trước hết ngày"), loi);
        // B đã quá 45 ngày thì không giữ A lại nữa
        db.update("UPDATE hoi_dong SET ca_hop = ca_hop - interval '50 days' WHERE ma_hd = 920");
        send(tbm, 200, "/councils", hoiDong(46));
    }

    @Test
    void chuaKyBienBanThiSinhVienChoVaBanDaDatKhongNhanTinBuoiSau() throws Exception {
        send(a, 200, DON, Map.of("ly_do", "Om"));
        send(bcn, 200, "/councils/postpone-requests/" + don(A) + "/decide", Map.of("approve", true));
        send(tk, 200, DIEM, diem(B, 8));
        assertTrue(state(b).at("/de_tai/0/cho_ky_bien_ban").asBoolean());
        assertTrue(state(b).get("ket_qua_tung_buoi").isEmpty(), "chưa ký thì sinh viên chưa thấy kết quả buổi này");
        send(ct, 200, "/councils/920/topics/920/chair-sign", Map.of());
        send(gvu, 200, "/councils/920/topics/920/verify-hardcopy", Map.of("approve", true));
        assertFalse(state(b).at("/de_tai/0/cho_ky_bien_ban").asBoolean());
        assertEquals("DAT", state(b).at("/ket_qua_tung_buoi/0/ket_qua").asText());
        assertTrue(state(a).get("ket_qua_tung_buoi").isEmpty(), "kết quả của bạn khác thì không gửi xuống");

        long hd = json.readTree(send(tbm, 200, "/councils", hoiDong(20))).at("/data/ma_hd").asLong();
        db.update("UPDATE hoi_dong SET ten_hd = 'HD rieng buoi sau', trang_thai = 'DA_DUYET_CHO_CONG_BO', phong_hoc = 'P1' WHERE ma_hd = ?", hd);
        send(gvu, 200, "/councils/" + hd + "/publish", Map.of());
        assertTrue(tinBao(a).contains("HD rieng buoi sau"));
        assertFalse(tinBao(b).contains("HD rieng buoi sau"), "đã đạt thì không phải dự buổi sau");
        assertTrue(tinBao(ct).contains("HD rieng buoi sau"));
    }

    private int soLanBaoKyLai() {
        return db.queryForObject("SELECT count(*) FROM nhat_ky_he_thong WHERE hanh_dong = 'XAC_NHAN_LAI_BAN_SUA'", Integer.class);
    }

    private String tinBao(String token) throws Exception {
        return mvc.perform(get("/api/notifications").header("Authorization", "Bearer " + token)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String bienBan(long maHd) throws Exception {
        byte[] zip = mvc.perform(get("/api/councils/" + maHd + "/forms.zip").header("Authorization", "Bearer " + gvu)).andReturn().getResponse().getContentAsByteArray();
        try (var z = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                if (!e.getName().endsWith("Biên bản họp hội đồng bảo vệ.docx")) continue;
                var d = new ZipInputStream(new ByteArrayInputStream(z.readAllBytes()));
                for (var x = d.getNextEntry(); x != null; x = d.getNextEntry()) {
                    if (x.getName().equals("word/document.xml")) return new String(d.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        return fail("không có BM-10c");
    }

    /** Giờ kết thúc không cố định nên trùng lịch được xét theo ngày và buổi, cho cả giảng viên lẫn phòng. */
    @Test
    void motBuoiMotHoiDong() throws Exception {
        // hội đồng không còn đề tài thì không giữ chỗ, nên hai hội đồng có sẵn cần đề tài riêng
        for (int id : List.of(921, 922)) {
            db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (?,'DOT-2026-1','CNPM','Nhom khac','GV_DUNG','DA_PHAN_GVHD')", id);
            db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (?,?,'DATN','De tai khac',true,'DU_DK_BAO_VE')", id, id);
        }
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (920,921,1)");
        db.update("DELETE FROM phan_bo_de_tai_hoi_dong WHERE ma_de_tai = 920");
        LocalDate ngay = LocalDate.now().plusDays(5);
        db.update("UPDATE hoi_dong SET ca_hop = ?::timestamp, phong_hoc = 'P101' WHERE ma_hd = 920", ngay + " 08:00");
        Map<String, Object> moi = new HashMap<>(hoiDong(5));
        for (String gio : List.of("T08:00", "T08:30", "T00:00", "T11:59")) {
            moi.put("ca_hop", ngay + gio);
            assertTrue(send(tbm, 409, "/councils", moi).contains("cùng buổi sáng"), gio);
        }
        // Cùng thành viên vẫn họp được buổi chiều, từ đúng 12:00.
        moi.put("ca_hop", ngay + "T12:00");
        long chieu = json.readTree(send(tbm, 200, "/councils", moi)).at("/data/ma_hd").asLong();
        send(gvu, 200, "/councils/" + chieu + "/room", Map.of("phong_hoc", "P101"));

        // Hội đồng thứ ba cũng buổi chiều nhưng khác giờ: trùng phòng thì chặn, thay thành viên thành người đang bận cũng chặn.
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (921,'DOT-2026-1','CNPM','HD ba','BAO_VE',?::timestamp,'CHO_XEP_PHONG')", ngay + " 14:30");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (921,922,1)");
        assertTrue(send(gvu, 409, "/councils/921/room", Map.of("phong_hoc", "p101")).contains("cùng buổi chiều"));
        send(gvu, 200, "/councils/921/room", Map.of("phong_hoc", "P102"));
        Map<String, Object> thay = Map.of("ly_do", "Ban viec", "thanh_vien", moi.get("thanh_vien"));
        send(bcn, 409, "/councils/921/members", thay);
        // Sang ngày khác thì không còn trùng.
        db.update("UPDATE hoi_dong SET ca_hop = ?::timestamp WHERE ma_hd = 921", ngay.plusDays(1) + " 14:30");
        send(bcn, 200, "/councils/921/members", thay);
        for (String t : List.of("phan_bo_de_tai_hoi_dong WHERE ma_de_tai", "de_tai WHERE ma_de_tai", "nhom_sv WHERE ma_nhom")) db.update("DELETE FROM " + t + " IN (921, 922)");
    }

    @Test
    void motNguyenVongVaMotTruongBoMon() {
        db.update("DELETE FROM nguyen_vong_gvhd WHERE ma_nhom = 920");
        db.update("INSERT INTO nguyen_vong_gvhd (ma_nhom, ma_gv) VALUES (920,'GV_NAM')");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> db.update("INSERT INTO nguyen_vong_gvhd (ma_nhom, ma_gv, thu_tu_uu_tien) VALUES (920,'GV_HA',2)"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> db.update("UPDATE bo_mon SET ma_truong_bm = 'GV_TBM' WHERE ma_bo_mon = 'DPT'"));
    }
}
