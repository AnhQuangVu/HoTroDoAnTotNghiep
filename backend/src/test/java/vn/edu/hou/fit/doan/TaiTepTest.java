package vn.edu.hou.fit.doan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Chạy trên cơ sở dữ liệu kiểm thử (TEST_DB_URL), như LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class TaiTepTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.upload-dir", () -> System.getProperty("java.io.tmpdir") + "/doan-kiem-thu-tep");
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private int download(String id, String role) throws Exception {
        var body = json.writeValueAsString(Map.of("identity", id, "password", "123456", "role", role));
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        String token = json.readTree(res.getContentAsString()).at("/data/token").asText();
        return mvc.perform(get("/api/files/20260101_000000_22A1001D0101_abcd1234_bai.pdf").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void giangVienChiTaiBaiMinhPhuTrach() throws Exception {
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) "
                + "VALUES (900,'DOT-2026-1','CNPM','Nhom kiem thu','GV_DUNG','DA_PHAN_GVHD') ON CONFLICT DO NOTHING");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (900,'DOT-2026-1','22A1001D0101',true) ON CONFLICT DO NOTHING");
        assertEquals(404, download("GV_DUNG", "GV"), "có quyền, tệp không tồn tại");
        assertEquals(403, download("GV_TUAN", "GV"), "không liên quan đến nhóm");
        assertEquals(404, download("BCN01", "BCN"));
    }

    @Test
    void chanTepSaiDinhDang() throws Exception {
        var body = json.writeValueAsString(Map.of("identity", "22A1001D0101", "password", "123456", "role", "SV"));
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        String token = json.readTree(res.getContentAsString()).at("/data/token").asText();
        assertEquals(200, upload(token, "bao-cao.pdf", "%PDF-1.7"));
        assertEquals(200, upload(token, "ma-nguon.zip", "PK\u0003\u0004"));
        assertEquals(200, upload(token, "bao-cao.docx", "PK\u0003\u0004"));
        assertEquals(200, upload(token, "slide.pptx", "PK\u0003\u0004"));
        assertEquals(422, upload(token, "chay.exe", "MZ"));
        assertEquals(422, upload(token, "gia-word.docx", "MZ"));
        assertEquals(422, upload(token, "word-doi-duoi.pdf", "PK\u0003\u0004"));
    }

    private int upload(String token, String name, String content) throws Exception {
        var file = new org.springframework.mock.web.MockMultipartFile("file", name, null, content.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/upload").file(file)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }
}
