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
import vn.edu.hou.fit.doan.tracuu.ReminderService;

/** Đề tài chưa xong của đợt trước vẫn làm tiếp được theo đợt của nó, và thông báo không bị việc của nhóm khác đẩy mất. Cần cơ sở dữ liệu trống riêng, xem LuongXetBaoVeTest. */
@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class LuongDotCuTest {
    private static final String A = "22A1001D0101", B = "22A1001D0102", CU = "DOT-2020-1";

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

    @Autowired ReminderService reminders;

    private String a, gvu, bcn, tk, ct, tbm;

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

    private List<String> notices(String token) throws Exception {
        List<String> out = new ArrayList<>();
        json.readTree(mvc.perform(get("/api/notifications").header("Authorization", "Bearer " + token)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).get("data").forEach(n -> out.add(n.get("noi_dung").asText() + "|" + n.get("doi_tuong").asText()));
        return out;
    }

    private void log(String who, String action, String table, String id) {
        db.update("INSERT INTO nhat_ky_he_thong (ma_nd, hanh_dong, bang_tac_dong, ma_ban_ghi, du_lieu_moi_json) VALUES (?,?,?,?,'{}')", who, action, table, id);
    }

    private static Set<Long> ids(JsonNode list, String key) {
        Set<Long> out = new HashSet<>();
        list.forEach(x -> out.add(x.get(key).asLong()));
        return out;
    }

    @BeforeAll
    void duLieu() throws Exception {
        // trọng số khác hẳn đợt hiện tại: tổng kết chỉ tính A22
        db.update("INSERT INTO dot_do_an (ma_dot, nam_hoc, ngay_bat_dau, ngay_ket_thuc, han_nop_de_cuong, han_doi_de_tai, cau_hinh_trong_so_json) "
                + "VALUES (?,'2020-2021','2020-09-01','2021-01-31','2020-10-01','2020-11-01','{\"a11\":0,\"a12\":0,\"a13\":0,\"a14\":0,\"a22\":1}')", CU);
        for (int id : List.of(930, 931, 932)) {
            db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (?,?,'CNPM',?,'GV_DUNG','DA_PHAN_GVHD')", id, CU, "Nhom " + id);
            db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (?,?,'DATN',?,true,?)",
                    id, id, "De tai " + id, Map.of(930, "DANG_THUC_HIEN", 931, "KHONG_DAT", 932, "HOAN_THANH_LUU_CHIEU").get(id));
        }
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (930,?,?,true), (931,?,?,true)", CU, A, CU, B);
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a11_5, a12_10, a13_15, a14_15, da_khoa_so_hoc_phan) VALUES (930,?,2,2,2,2,false), (931,?,1,1,1,1,true)", A, B);
        a = login(A, "SV");
        gvu = login("GVU01", "GVU");
        bcn = login("BCN01", "BCN");
        tk = login("GV_HA", "GV");
        ct = login("GV_NAM", "GV");
        tbm = login("GV_TBM", "TBM");
    }

    @Test
    @Order(1)
    void chiDeTaiChuaXongMoiHien() throws Exception {
        for (String who : List.of(gvu, bcn, tbm)) {
            JsonNode s = state(who);
            Set<Long> thay = ids(s.get("de_tai"), "ma_de_tai");
            assertTrue(thay.contains(930L));
            assertFalse(thay.contains(931L), "đã khóa sổ thì chỉ còn trong kho lưu trữ");
            assertFalse(thay.contains(932L));
            assertEquals(CU, s.at("/dot_cu/0/ma_dot").asText());
            assertEquals("DOT-2026-1", s.at("/dot_do_an/ma_dot").asText());
        }
        assertEquals(Set.of(930L), ids(state(a).get("de_tai"), "ma_de_tai"));
        assertEquals(A, state(a).at("/nhom_sv/0/thanh_vien/0/ma_sv").asText());
        JsonNode cuaB = state(login(B, "SV")); // đợt đã khóa sổ thì vẫn xem lại được điểm của mình
        assertTrue(cuaB.at("/de_tai/0/da_xong").asBoolean());
        assertEquals(931, cuaB.at("/diem_hoc_phan_sv/0/ma_de_tai").asInt());
        assertTrue(state(tk).get("dot_cu").isEmpty(), "giảng viên không liên quan thì không thấy đợt cũ");
    }

    @Test
    @Order(2)
    void hanTinhTheoDotCuaDeTai() throws Exception {
        Map<String, Object> doiTen = Map.of("ten_moi", "Ten moi", "ly_do", "Thu hep pham vi");
        String hanHienTai = db.queryForObject("SELECT han_doi_de_tai::text FROM dot_do_an WHERE ma_dot = 'DOT-2026-1'", String.class);
        send(a, 409, "/topics/930/rename", doiTen);
        String mai = LocalDate.now().plusDays(1).toString();
        send(a, 403, "/admin/cohort", Map.of("ma_dot", CU, "han_doi_de_tai", mai));
        send(gvu, 404, "/admin/cohort", Map.of("ma_dot", "KHONG-CO", "han_doi_de_tai", mai));
        send(gvu, 422, "/admin/cohort", Map.of("ma_dot", CU, "han_doi_de_tai", "2020-08-01"));
        send(gvu, 200, "/admin/cohort", Map.of("ma_dot", CU, "han_doi_de_tai", mai, "han_nop_bc1", mai)); // vượt ngày kết thúc của đợt đã qua
        send(gvu, 422, "/admin/cohort", Map.of("han_chinh_sua_bm11", "2099-01-01")); // đợt hiện tại thì không được vượt
        send(a, 200, "/topics/930/rename", doiTen);
        assertEquals(hanHienTai, db.queryForObject("SELECT han_doi_de_tai::text FROM dot_do_an WHERE ma_dot = 'DOT-2026-1'", String.class));
        var nhac = reminders.pending(n -> n == 1, false);
        assertTrue(nhac.getOrDefault(A, List.of()).stream().anyMatch(x -> x.contains("BC1")), "nhắc theo mốc của đợt cũ: " + nhac);
        assertFalse(nhac.containsKey(B));
    }

    @Test
    @Order(3)
    void thongBaoKhongBiDayMat() throws Exception {
        log("GV_DUNG", "XET_DIEU_KIEN_BC1", "de_tai", "930");
        log("GV_NAM", "CHU_TICH_KY_BIEN_BAN", "bien_ban_hoi_dong", "77-930");
        log(A, "TRAO_DOI", "de_tai", "930"); // việc của chính mình thì không báo
        log("BCN01", "DUYET_DINH_MUC", "bo_mon", "CNPM");
        for (int i = 0; i < 500; i++) log("GV_DUNG", "TRAO_DOI", "de_tai", "931");
        for (int i = 0; i < 250; i++) log("GV_DUNG", "NOP_SAN_PHAM_DOT", "nop_san_pham_dot", "930"); // trùng số với đề tài nhưng là bảng khác
        List<String> cua = notices(a);
        assertEquals(2, cua.size(), cua.toString());
        assertEquals("Chủ tịch hội đồng đã ký chốt biên bản|De tai 930", cua.get(0));
        assertTrue(cua.get(1).startsWith("Giảng viên hướng dẫn đã xét điều kiện tham gia BC1"), cua.toString());
        assertEquals(100, notices(login(B, "SV")).size());
        assertEquals(List.of("Khoa đã duyệt định mức hướng dẫn|" + db.queryForObject("SELECT ten_bo_mon FROM bo_mon WHERE ma_bo_mon = 'CNPM'", String.class)), notices(tbm));
        assertTrue(notices(tk).isEmpty());
    }

    @Test
    @Order(4)
    void chamKyVaKhoaTheoDotCu() throws Exception {
        db.update("UPDATE de_tai SET trang_thai_de_tai = 'DU_DK_BAO_VE' WHERE ma_de_tai = 930");
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (930,?,'CNPM','HD cu','BAO_VE',CURRENT_DATE,'DA_CONG_BO')", CU);
        db.update("INSERT INTO thanh_vien_hoi_dong (ma_hd, ma_gv, vai_tro_hd) VALUES (930,'GV_NAM','CHU_TICH'), (930,'GV_HA','THU_KY'), (930,'GV_TUAN','UY_VIEN')");
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (930,930,1)");
        for (String who : List.of(tk, gvu, a)) assertTrue(ids(state(who).get("hoi_dong"), "ma_hd").contains(930L));
        send(tk, 200, "/councils/930/topics/930/scores", Map.of("scores", Map.of(A, Map.of("GV_NAM", 9, "GV_HA", 9, "GV_TUAN", 9)), "khong_dat", Map.of(), "noi_dung_hoi_dap", "Hoi dap"));
        assertEquals("9.0", db.queryForObject("SELECT round(diem_tong_ket, 1)::text FROM diem_hoc_phan_sv WHERE ma_de_tai = 930", String.class), "dùng trọng số của đợt cũ");
        send(ct, 200, "/councils/930/topics/930/chair-sign", Map.of());
        db.update("UPDATE bien_ban_hoi_dong SET giao_vu_doi_chieu_ban_cung = true WHERE ma_de_tai = 930");
        send(bcn, 200, "/grades/sign", Map.of());
        assertTrue(db.queryForObject("SELECT bcn_ky_duyet FROM diem_hoc_phan_sv WHERE ma_de_tai = 930", Boolean.class));
        db.update("INSERT INTO xac_nhan_chinh_sua_bm11 (ma_de_tai, noi_dung_da_sua, tep_bao_cao_luu_chieu_url, xac_nhan_gvhd, xac_nhan_thu_ky_hd, giao_vu_nhan_luu_chieu) VALUES (930,'x','x',true,true,true)");
        db.update("UPDATE diem_hoc_phan_sv SET xac_nhan_chinh_sua = 'XONG' WHERE ma_de_tai = 930");
        send(gvu, 200, "/topics/930/lock-grades", Map.of());
        assertFalse(ids(state(gvu).get("de_tai"), "ma_de_tai").contains(930L), "xong rồi thì không hiện ở đợt mới nữa");
        assertTrue(state(gvu).get("dot_cu").isEmpty());
        assertEquals("9.0", state(a).at("/diem_hoc_phan_sv/0/diem_tong_ket").asText().substring(0, 3), "sinh viên vẫn xem được điểm");
        var bang = mvc.perform(get("/api/grades").param("ma_dot", CU).header("Authorization", "Bearer " + gvu)).andReturn().getResponse();
        assertEquals(Set.of(930L, 931L), ids(json.readTree(bang.getContentAsString(StandardCharsets.UTF_8)).get("data"), "ma_de_tai"));
        assertEquals(403, mvc.perform(get("/api/grades").param("ma_dot", CU).header("Authorization", "Bearer " + tbm)).andReturn().getResponse().getStatus());
    }

    /** Đã đăng ký đợt này mà còn nhóm ở đợt trước: Giáo vụ được báo, và thôi làm ở đợt nào thì chỉ ra khỏi nhóm của đợt đó. */
    @Test
    @Order(5)
    void conNhomDotTruocThiBaoVaThoiLamTheoDot() throws Exception {
        String c = "22A1001D0103", d = "22A1001D0104";
        for (String sv : List.of(c, d)) db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash) SELECT ?, 'Sinh vien ' || ?, ? || '@example.edu.vn', mat_khau_hash FROM nguoi_dung WHERE ma_nd = ? "
                + "ON CONFLICT DO NOTHING", sv, sv, sv, A);
        for (String sv : List.of(c, d)) db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES (?, 'SV') ON CONFLICT DO NOTHING", sv);
        db.update("DELETE FROM thanh_vien_nhom WHERE ma_sv IN (?,?)", c, d);
        db.update("UPDATE nguoi_dung SET dk_ma_dot = 'DOT-2026-1', dk_trang_thai = 'DA_DUYET' WHERE ma_nd IN (?,?)", c, d);
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (934,?,'CNPM','Nhom 934','GV_DUNG','DA_PHAN_GVHD')", CU);
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (934,934,'DATN','De tai 934',true,'DANG_THUC_HIEN')");
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (934,?,?,false), (934,?,?,true)", CU, c, CU, d);
        assertEquals("còn đề tài chưa xong ở đợt " + CU, dotKhac(c));
        assertTrue(send(gvu, 200, "/course-registration/" + c + "/withdraw", Map.of("ma_dot", CU, "ly_do", "Bo do an dot truoc")).contains("ở đợt " + CU));
        assertEquals("DOT-2026-1|DA_DUYET", db.queryForObject("SELECT dk_ma_dot || '|' || dk_trang_thai FROM nguoi_dung WHERE ma_nd = ?", String.class, c));
        assertEquals(1, db.queryForObject("SELECT count(*) FROM thanh_vien_nhom WHERE ma_nhom = 934", Integer.class));
        assertEquals("", dotKhac(c));
        send(gvu, 409, "/course-registration/" + c + "/withdraw", Map.of("ma_dot", CU, "ly_do", "Lan nua"));
        assertTrue(send(gvu, 200, "/course-registration/" + d + "/withdraw", Map.of("ly_do", "Bo dot nay")).contains("vẫn còn trong nhóm ở đợt " + CU));
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, diem_tong_ket, ket_qua_bao_ve, da_khoa_so_hoc_phan) VALUES (934,?,8,'DAT',true)", d);
        assertEquals("đã bảo vệ đạt ở đợt " + CU, dotKhac(d));
    }

    /** Còn chờ bảo vệ lần 2 ở đợt trước thì chưa vào được đợt này; hết 45 ngày thì được. */
    @Test
    @Order(6)
    void choLan2ThiChuaDangKyDotMoi() throws Exception {
        String e = "22A1001D0105";
        db.update("INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash) SELECT ?, 'Sinh vien E', 'e105@example.edu.vn', mat_khau_hash FROM nguoi_dung WHERE ma_nd = ? ON CONFLICT DO NOTHING", e, A);
        db.update("INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro) VALUES (?, 'SV') ON CONFLICT DO NOTHING", e);
        db.update("UPDATE nguoi_dung SET dk_ma_dot = 'DOT-2026-1', dk_trang_thai = 'CHO_RA_SOAT' WHERE ma_nd = ?", e);
        db.update("INSERT INTO nhom_sv (ma_nhom, ma_dot, ma_bo_mon, ten_nhom, ma_gvhd, trang_thai_nhom) VALUES (935,?,'CNPM','Nhom 935','GV_DUNG','DA_PHAN_GVHD')", CU);
        db.update("INSERT INTO thanh_vien_nhom (ma_nhom, ma_dot, ma_sv, la_truong_nhom) VALUES (935,?,?,true)", CU, e);
        db.update("INSERT INTO de_tai (ma_de_tai, ma_nhom, loai_hoc_phan, ten_de_tai, de_cuong_duyet, trang_thai_de_tai) VALUES (935,935,'DATN','De tai 935',true,'CHO_BAO_VE_LAI')");
        db.update("INSERT INTO diem_hoc_phan_sv (ma_de_tai, ma_sv, a22_55, diem_tong_ket, ket_qua_bao_ve) VALUES (935,?,0,0,'KHONG_DAT')", e);
        db.update("INSERT INTO hoi_dong (ma_hd, ma_dot, ma_bo_mon, ten_hd, loai_hd, ca_hop, trang_thai) VALUES (935,?,'CNPM','HD 935','BAO_VE',CURRENT_DATE - 10,'DA_DOI_CHIEU_BAN_CUNG')", CU);
        db.update("INSERT INTO phan_bo_de_tai_hoi_dong (ma_hd, ma_de_tai, thu_tu_bao_cao) VALUES (935,935,1)");
        db.update("INSERT INTO bien_ban_hoi_dong (ma_hd, ma_de_tai, noi_dung_hoi_dap, ky_thu_ky, ky_chu_tich, giao_vu_doi_chieu_ban_cung) VALUES (935,935,'x',true,true,true)");

        var form = vn.edu.hou.fit.doan.dangky.FormDangKyTest.dong(e, "Sinh Vien E", "2210A01KS", "0", "0");
        String nhap = send(gvu, 200, "/course-registration/import", Map.of("rows", List.of(vn.edu.hou.fit.doan.dangky.FormDangKyTest.TIEU_DE, form)));
        assertTrue(nhap.contains("Đã nhập 0 sinh viên") && nhap.contains("đang chờ bảo vệ lần 2 ở đợt " + CU), nhap);
        String xet = "/course-registration/" + e + "/review";
        assertTrue(send(gvu, 409, xet, Map.of("eligible", true)).contains("bảo vệ lần 2 ở đợt " + CU));
        db.update("UPDATE dot_do_an SET han_nop_don_bm01 = CURRENT_DATE + 1 WHERE ma_dot = 'DOT-2026-1'");
        assertTrue(send(login(e, "SV"), 409, "/bm01", Map.of("ly_do", "Xin lam dot moi")).contains("bảo vệ lần 2"));
        db.update("UPDATE nguoi_dung SET dk_trang_thai = 'DU_DK' WHERE ma_nd = ?", e);
        send(bcn, 409, "/course-registration/approve", Map.of("ma_sv", e, "approve", true));
        send(bcn, 409, "/course-registration/approve", Map.of());
        db.update("UPDATE hoi_dong SET ca_hop = CURRENT_DATE - 46 WHERE ma_hd = 935");
        send(bcn, 200, "/course-registration/approve", Map.of("ma_sv", e, "approve", true));
    }

    private String dotKhac(String sv) throws Exception {
        for (JsonNode u : state(gvu).get("nguoi_dung")) if (u.get("ma_nd").asText().equals(sv)) return u.path("dot_khac").isNull() ? "" : u.path("dot_khac").asText();
        return fail("không thấy " + sv);
    }
}
