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

/** Có quyết định thì người liên quan nhận email. Cần cơ sở dữ liệu trống riêng, xem LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongBaoKetQuaTest {
    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
        r.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
        r.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        r.add("app.jwt-secret", () -> "khoa-chi-dung-khi-kiem-thu-0123456789");
        r.add("app.ai.base-url", () -> "");
        r.add("app.smtp.host", () -> "");
    }

    private static final String SV = "22A1001D0102";
    private final List<Thu> thu = new CopyOnWriteArrayList<>();
    private volatile boolean hong;

    @MockitoBean ReminderService mail;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    private String sv, hd, tbm, bcn, gvu;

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

    private void state(String s) { db.update("UPDATE de_tai SET trang_thai_de_tai = ? WHERE ma_de_tai = 910", s); }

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

    @BeforeAll
    void seed() throws Exception {
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (910,'DOT-2026-1','CNPM','Nhom bao tin','GV_DUNG','DA_PHAN_GVHD')");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (910,'DOT-2026-1',?,true)", SV);
        for (String b : List.of("24T1", "24T2")) { // hai bạn bị khóa tài khoản: đủ người để duyệt đề tài mà không nhận thư
            db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash, trang_thai_khoa) VALUES (?,?,?,'!',true)", b, "Ban " + b, b + "@example.test");
            db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES (?,'SV')", b);
            db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv) VALUES (910,'DOT-2026-1',?)", b);
        }
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (910,910,'DATN','De tai bao tin',true,'MOI_DANG_KY')");
        sv = login(SV, "SV");
        hd = login("GV_DUNG", "GV");
        tbm = login("GV_TBM", "TBM");
        bcn = login("BCN01", "BCN");
        gvu = login("GVU01", "GVU");
    }

    @BeforeEach
    void reset() {
        thu.clear();
        hong = false;
        db.update("DELETE FROM phan_bo_de_tai_hoi_dong WHERE ma_hd = 910");
        db.update("DELETE FROM hoi_dong WHERE ma_hd = 910");
        when(mail.configured()).thenReturn(true);
        when(mail.sendMails(any())).thenAnswer(i -> {
            if (hong) throw new IllegalStateException("may chu thu hong");
            List<Thu> l = i.getArgument(0);
            thu.addAll(l);
            return Collections.nCopies(l.size(), true);
        });
    }

    @Test
    void deCuongVaDeTai() throws Exception {
        state("MOI_DANG_KY");
        send(hd, 200, "/topics/910/approve-outline", Map.of("approve", false, "ly_do", "Bổ sung phạm vi"));
        assertTrue(nhan(SV).contains("Bổ sung phạm vi"));
        state("MOI_DANG_KY");
        send(hd, 200, "/topics/910/approve-outline", Map.of("approve", true));
        assertTrue(nhan(SV).contains("Đã duyệt đề cương: De tai bao tin"));
        send(hd, 409, "/topics/910/approve-outline", Map.of("approve", true));
        nhan(); // bị chặn thì không có thư
        send(bcn, 200, "/topics/910/approve-topic", Map.of("approve", false, "ly_do", "Tên đề tài quá rộng"));
        assertTrue(nhan(SV, "GV_DUNG").contains("Tên đề tài quá rộng"));
        state("CHO_KHOA_DUYET");
        send(bcn, 200, "/topics/910/approve-topic", Map.of("approve", true));
        assertTrue(nhan(SV, "GV_DUNG").contains("đã phê duyệt đề tài"));
    }

    @Test
    void thuHongThiQuyetDinhVanGiu() throws Exception {
        state("CHO_KHOA_DUYET");
        hong = true;
        send(bcn, 200, "/topics/910/approve-topic", Map.of("approve", true));
        Thread.sleep(300);
        assertEquals("DANG_THUC_HIEN", db.queryForObject("SELECT trang_thai_de_tai FROM de_tai WHERE ma_de_tai = 910", String.class));
        hong = false;
        state("CHO_KHOA_DUYET");
        send(bcn, 200, "/topics/910/approve-topic", Map.of("approve", true));
        nhan(SV, "GV_DUNG"); // lần sau vẫn gửi được
    }

    @Test
    void xetDuBaoCaoKhongGhiDiem() throws Exception {
        state("DANG_THUC_HIEN");
        send(hd, 200, "/topics/910/gate", Map.of("moc", "BC1", "approve", false, "nhan_xet", "Thiếu sơ đồ"));
        assertTrue(nhan(SV).contains("Nhận xét: Thiếu sơ đồ"));
        send(hd, 200, "/topics/910/gate", Map.of("moc", "BC1", "approve", false, "khong_cho_du", true, "nhan_xet", "Không nộp bài"));
        String t = nhan(SV);
        assertTrue(t.contains("không cho nhóm tham gia BC1") && !t.contains("điểm"), t);
    }

    @Test
    void donXetRiengVaPhanCongHuongDan() throws Exception {
        long don = db.queryForObject("INSERT INTO don_bm01 (ma_dot, ma_sv, ly_do, trang_thai) VALUES ('DOT-2026-1',?,'xin xet','CHO_DUYET') RETURNING ma_bm01", Long.class, SV);
        send(bcn, 200, "/bm01/" + don + "/decide", Map.of("approve", false, "ly_do", "Thiếu quá nhiều tín chỉ"));
        assertTrue(nhan(SV).contains("Thiếu quá nhiều tín chỉ"));
        db.update("UPDATE nhom_sv SET ma_gvhd = NULL, ma_gvhd_de_xuat = 'GV_HA' WHERE ma_nhom = 910");
        try {
            send(bcn, 200, "/groups/910/decide-gvhd", Map.of("approve", false, "ly_do", "Chọn người khác"));
            assertTrue(nhan("GV_TBM").contains("Chọn người khác"));
            db.update("UPDATE nhom_sv SET ma_gvhd_de_xuat = 'GV_HA' WHERE ma_nhom = 910");
            send(bcn, 200, "/groups/910/decide-gvhd", Map.of("approve", true));
            String t = nhan(SV, "GV_HA"); // mỗi bên có thông tin liên hệ của bên kia
            assertTrue(t.contains("email " + email("GV_HA")) && t.contains("email " + email(SV)), t);
        } finally {
            db.update("UPDATE nhom_sv SET ma_gvhd = 'GV_DUNG', ma_gvhd_de_xuat = NULL WHERE ma_nhom = 910");
        }
    }

    @Test
    void doiTen() throws Exception {
        state("DANG_THUC_HIEN");
        long yc = db.queryForObject("INSERT INTO yeu_cau_doi_de_tai (ma_de_tai, ten_cu, ten_moi, ly_do, trang_thai) VALUES (910,'De tai bao tin','Ten moi hon','ro hon','CHO_GVHD') RETURNING ma_yc", Long.class);
        send(hd, 200, "/renames/" + yc + "/decide", Map.of("approve", true));
        assertTrue(nhan(SV).contains("đang chờ Ban Chủ nhiệm Khoa duyệt"));
        send(bcn, 200, "/renames/" + yc + "/decide", Map.of("approve", false, "ly_do", "Tên mới chưa rõ"));
        assertTrue(nhan(SV, "GV_DUNG").contains("Tên mới chưa rõ"));
    }

    @Test
    void hoiDong() throws Exception {
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, phong_hoc, trang_thai) VALUES (910,'DOT-2026-1','CNPM','Hoi dong thu','BC1',now() + interval '1 day','P.301','CHO_PHE_DUYET')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (910,910,1)");
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (910,'GV_TUAN','CHU_TICH'),(910,'GV_HA','THU_KY'),(910,'GV_NAM','UY_VIEN')");
        state("DU_DK_BC1");
        send(bcn, 200, "/councils/910/decide", Map.of("approve", true));
        nhan("GV_TBM", "GVU01");
        send(gvu, 200, "/councils/910/publish", Map.of());
        String t = nhan(SV, "GV_DUNG", "GV_TUAN", "GV_HA", "GV_NAM"); // thành viên hội đồng chỉ nhận một thư
        assertTrue(t.contains("Lịch báo cáo BC1") && t.contains("Phòng: P.301"), t);

        // đổi phòng sau khi công bố: mọi người đã nhận lịch đều được báo; nhập lại đúng phòng cũ thì không gửi
        send(gvu, 200, "/councils/910/room", Map.of("phong_hoc", "P.501"));
        t = nhan(SV, "GV_DUNG", "GV_TUAN", "GV_HA", "GV_NAM");
        assertTrue(t.contains("Đổi phòng sang P.501") && t.contains("Phòng mới: P.501") && t.contains("Phòng cũ: P.301"), t);
        send(gvu, 409, "/councils/910/room", Map.of("phong_hoc", "P.501"));
    }
}
