package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Chạy trên một cơ sở dữ liệu TRỐNG dùng riêng cho kiểm thử, khai báo qua TEST_DB_URL, TEST_DB_USER, TEST_DB_PASSWORD.
 * Không đặt biến thì bỏ qua. Không trỏ vào cơ sở dữ liệu đang dùng.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongXetBaoVeTest {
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

    private String sv, gv, tbm, bcn;

    private String login(String id, String role) throws Exception {
        var body = json.writeValueAsString(Map.of("identity", id, "password", "123456", "role", role));
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return json.readTree(res.getContentAsString()).at("/data/token").asText();
    }

    private int send(String token, String path, String body) throws Exception {
        return mvc.perform(post("/api/topics/900" + path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
    }

    private int fetch(String token, String path) throws Exception {
        return mvc.perform(get("/api/topics/900" + path).header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    @BeforeAll
    void seed() throws Exception {
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) "
                + "VALUES (900,'DOT-2026-1','CNPM','Nhom kiem thu','GV_DUNG','DA_PHAN_GVHD') ON CONFLICT DO NOTHING");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (900,'DOT-2026-1','22A1001D0101',true) ON CONFLICT DO NOTHING");
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) "
                + "VALUES (900,900,'DATN','De tai kiem thu',true,'DA_CHAM_BC2') ON CONFLICT DO NOTHING");
        db.update("UPDATE de_tai SET dk_bao_ve_qt10 = 0, ma_gvpb = NULL, ma_gvpb_de_xuat = NULL WHERE ma_de_tai = 900");
        db.update("INSERT INTO ho_so_bao_ve_bm09 (ma_de_tai, du_dieu_kien_ho_so) VALUES (900,true) ON CONFLICT DO NOTHING");
        sv = login("22A1001D0101", "SV");
        gv = login("GV_DUNG", "GV");
        tbm = login("GV_TBM", "TBM");
        bcn = login("BCN01", "BCN");
    }

    @Test
    void danhGiaBaiTienDoBaMuc() throws Exception {
        db.update("UPDATE de_tai SET trang_thai_de_tai = 'DANG_THUC_HIEN' WHERE ma_de_tai = 900");
        try {
            String redo = "{\"danh_gia\":\"SUA_LAI\",\"nhan_xet\":\"Bổ sung số liệu\"}";
            db.update("DELETE FROM nop_san_pham_dot WHERE ma_de_tai = 900");
            assertEquals(409, send(gv, "/gate", redo), "chưa nộp bài");
            db.update("INSERT INTO nop_san_pham_dot (ma_de_tai, moc_tien_do, tuan_thu, tep_bao_cao_url) VALUES (900,'TUAN_BM04',1,'/api/files/x.pdf')");
            assertEquals(422, send(gv, "/gate", "{\"danh_gia\":\"TOT\"}"));
            assertEquals(422, send(gv, "/gate", "{\"danh_gia\":\"SUA_LAI\"}"), "phải ghi cần sửa gì");
            assertEquals(200, send(gv, "/gate", redo));
            assertEquals("SUA_LAI", db.queryForObject("SELECT danh_gia FROM nop_san_pham_dot WHERE ma_de_tai = 900", String.class));
        } finally {
            db.update("UPDATE de_tai SET trang_thai_de_tai = 'DA_CHAM_BC2' WHERE ma_de_tai = 900");
        }
    }

    @Test
    void xinPhepLaiVaPhanCongPhanBien() throws Exception {
        assertEquals(200, send(sv, "/register-defense", "{}"));
        assertEquals(409, send(sv, "/register-defense", "{}"), "không gửi đè");
        assertEquals(200, send(gv, "/defense-permit", "{\"approve\":false,\"ly_do\":\"Thieu chuong 4\"}"));
        assertEquals(200, send(sv, "/register-defense", "{}"), "bị từ chối thì được xin lại");
        assertEquals(200, send(tbm, "/gvpb", "{\"ma_gv\":\"GV_HA\"}"));
        assertEquals(403, send(tbm, "/gvpb", "{\"approve\":false}"));
        assertEquals(200, send(bcn, "/gvpb", "{\"approve\":false,\"ly_do\":\"Doi nguoi\"}"));
    }

    @Test
    void xuatBieuMauTheoQuyen() throws Exception {
        assertEquals(200, fetch(sv, "/forms/BM-02"));
        assertEquals(200, fetch(sv, "/forms/BM-09"));
        assertEquals(404, fetch(sv, "/forms/BM-10a"), "sinh viên không xem phiếu chấm cá nhân");
        assertEquals(404, fetch(gv, "/forms/BM-07"), "chưa có phiếu thì không xuất");
    }

    @Test
    void quaHanThiKhongXinDoiTen() throws Exception {
        db.update("UPDATE de_tai SET trang_thai_de_tai = 'DANG_THUC_HIEN' WHERE ma_de_tai = 900");
        try {
            String body = "{\"ten_moi\":\"Ten moi\",\"ly_do\":\"Doi pham vi\"}";
            db.update("UPDATE dot_do_an SET han_doi_de_tai = CURRENT_DATE - 1 WHERE ma_dot = 'DOT-2026-1'");
            assertEquals(409, send(sv, "/rename", body));
            db.update("UPDATE dot_do_an SET han_doi_de_tai = CURRENT_DATE WHERE ma_dot = 'DOT-2026-1'");
            assertEquals(200, send(sv, "/rename", body), "đúng ngày hạn vẫn được gửi");
        } finally {
            db.update("UPDATE de_tai SET trang_thai_de_tai = 'DA_CHAM_BC2' WHERE ma_de_tai = 900");
        }
    }

    @Test
    void troLyChiDanhChoPhanBien() throws Exception {
        assertEquals(403, send(gv, "/assistant", "{}"));
    }
}
