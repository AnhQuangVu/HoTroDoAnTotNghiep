package vn.edu.hou.fit.doan.dangky;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hou.fit.doan.common.ApiException;

public class FormDangKyTest {
    /** Nguyên văn các câu hỏi trên form của Khoa (HK2 2026-2027), thêm cột thời gian do Google tự ghi. */
    public static final List<String> TIEU_DE = List.of("Dấu thời gian", "Địa chỉ email", "Mã sinh viên", "Họ và tên",
            "Ngày sinh (Viết chính xác thêm dấu ' ở trước dạng dd/mm/yyyy)", "Lớp hành chính (ghi đầy đủ mã lớp. VD: 2210A01)",
            "Số điện thoại liên lạc (thêm ' ở trước)", "Số tín chỉ tích lũy hiện tại",
            "Liệt kê đầy đủ những môn học chưa học theo CTĐT cần phải hoàn thành (không viết tắt, không còn môn nào ngoài ĐATN/KLTN thì ghi không còn)",
            "Liệt kê đầy đủ những môn học đã đăng ký trong kỳ 2 theo kế hoạch đào tạo (đăng ký trên hệ thống uni, không viết tắt)",
            "Chuyên ngành đang học (Sai so với CN đăng ký sẽ bị loại)", "Sở trường, sở thích của bạn trong chuyên ngành học",
            "Đăng ký làm KLTN/ĐATN  (Sai so với CTĐT đăng ký sẽ bị loại)",
            "Mã nhóm đăng ký (ĐA/KL_chữ cái dầu tiên các thành viên trong nhóm) Yêu cầu các bạn trong cùng 1 nhóm mã nhóm phải giống nhau. Bạn nào chưa có nhóm sẽ điền số 0 và khoa phân nhóm.  nhóm 3-5 bạn)",
            "Nguyện vọng đăng ký giảng viên hướng dẫn (cùng nhóm thì nguyện vọng phải cùng 1 giảng viên, không có nguyện vọng phần này điền số 0 và Khoa sẽ phân công)",
            "Tên đề tài dự kiến của nhóm (chưa có thì để trống)");

    public static List<String> dong(String ma, String ten, String lop, String nhom, String gv) {
        return List.of("46380.5", ma.toLowerCase() + "@students.example.edu.vn", ma, ten, "'21/06/2005", lop, "'0912345678", "134",
                "không còn", "Đồ án tốt nghiệp", "2 Công nghệ phần mềm", "Lập trình web",
                "1 Đồ án tốt nghiệp (Chương trình đào tạo kỹ sư)", nhom, gv, "Quản lý đồ án");
    }

    @Test
    void docDungCacCotCuaFormKhoa() {
        var d = FormDangKy.doc(List.of(TIEU_DE, dong("23a1001d0901", "Sinh Viên Một", "2310A01KS", "ĐA_ABC", "ThS. Trần Tiến Dũng"))).get(0);
        assertNull(d.loi());
        assertEquals("23A1001D0901", d.maSv());
        assertEquals(LocalDate.of(2005, 6, 21), d.ngaySinh());
        assertEquals("0912345678", d.dienThoai());
        assertEquals(134, d.tinChi());
        assertEquals("không còn", d.monChuaHoc());
        assertTrue(d.hetMon());
        assertEquals("Đồ án tốt nghiệp", d.monDangKy());
        assertEquals("Công nghệ phần mềm", d.chuyenNganh());
        assertEquals("Lập trình web", d.soTruong());
        assertEquals("DATN", d.loai());
        assertEquals("ĐA_ABC", d.maNhom());
        assertEquals("ThS. Trần Tiến Dũng", d.giangVien());
        assertEquals("Quản lý đồ án", d.deTai());
        assertTrue(d.canhBao().isEmpty());
    }

    @Test
    void ghepMaSinhVienThanhMotMaNhom() {
        String a = "22A1001D0601", b = "22A1001D0602", c = "22A1001D0603", du = a + "-" + b + "-" + c;
        for (String[] x : new String[][] {{a, du}, {b, c + ", " + a + " " + b}, {c, a + b + c}, {c, a.toLowerCase() + "_" + b}}) {
            assertEquals(du, FormDangKy.doc(List.of(TIEU_DE, dong(x[0], "Sinh Viên", "2210A01KS", x[1], "0"))).get(0).maNhom(), x[1]);
        }
        assertEquals(List.of(a, b, c), FormDangKy.cacMaSv(du));
        assertEquals(List.of(), FormDangKy.cacMaSv("ĐA_ABC"));
    }

    @Test
    void soKhongLaChuaCoNhomVaKhongCoNguyenVong() {
        var d = FormDangKy.doc(List.of(TIEU_DE, dong("23A1001D0901", "Sinh Viên Một", "23A1001D0901", "0", "0"))).get(0);
        assertNull(d.maNhom());
        assertNull(d.giangVien());
        assertNull(d.lop(), "điền mã sinh viên vào ô lớp thì không lưu");
        assertEquals(1, d.canhBao().size());
    }

    @Test
    void maSinhVienKhacEmailTruongThiBao() {
        for (String[] x : new String[][] {{"23A1001D0290", "23A1001D0299"}, {"23A1001D0031", "23A10010031"}, {"23A1001D0282", "23a1001d0282@students.example.edu.vn"}}) {
            List<String> r = new java.util.ArrayList<>(dong(x[0], "Sinh Viên", "2310A01", "0", "0"));
            r.set(2, x[1]);
            assertTrue(FormDangKy.doc(List.of(TIEU_DE, r)).get(0).loi().contains("nhập lại"), x[1]);
            r.set(1, "sinhvien@gmail.example"); // email cá nhân không so được
            if (!x[1].contains("@")) assertNull(FormDangKy.doc(List.of(TIEU_DE, r)).get(0).loi());
        }
        assertNull(FormDangKy.doc(List.of(TIEU_DE, dong("21A100100429", "Sinh Viên", "2110A03", "0", "0"))).get(0).loi());
        assertEquals(List.of("21A100100429", "20A10010178"), FormDangKy.cacMaSv("21A100100429-20A10010178"));
        assertEquals(List.of("23A1001001", "23A1001002"), FormDangKy.cacMaSv("23A100100123A1001002"));
    }

    @Test
    void duoiKsCuaLopLaHeKySu() {
        assertEquals("KY_SU_DATN", FormDangKy.heTheoLop("2310A03KS"));
        assertEquals("KY_SU_DATN", FormDangKy.heTheoLop("2310a03 - ks"));
        assertEquals("CU_NHAN_KLTN", FormDangKy.heTheoLop("2310A03"));
        assertNull(FormDangKy.heTheoLop(null));
        assertNull(FormDangKy.lechHe("2310A03KS", "DATN"));
        assertNull(FormDangKy.lechHe("2310A03", "KLTN"));
        assertNotNull(FormDangKy.lechHe("2310A03KS", "KLTN"));
        assertNotNull(FormDangKy.lechHe("2310A03", "DATN"));
        assertNotNull(FormDangKy.lechHe("", "DATN"));
    }

    @Test
    void khopTenVaMaNhomGoKhacNhau() {
        assertEquals(FormDangKy.tenNguoi("ThS. Trần Tiến Dũng"), FormDangKy.tenNguoi("  trần tiến  dũng "));
        assertEquals(FormDangKy.tenNguoi("PGS.TS. Lê Văn Hùng"), FormDangKy.tenNguoi("Thầy Lê Văn Hùng"));
        for (String s : List.of("Th.S Trịnh Thị Xuân", "Thạc sĩ Trịnh Thị Xuân", "Gv.Trịnh Thị Xuân", "Ths.Trịnh Thị Xuân(đã làm việc)",
                "Đã có cô Trịnh Thị Xuân Hướng Dẫn ", "Trịnh Thị Xuân - đã liên hệ", "Ts. Trịnh Thị Xuân ( đã làm việc")) {
            assertEquals("trinh thi xuan", FormDangKy.tenNguoi(s), s);
        }
        assertEquals(FormDangKy.khoaNhom("ĐA_CAL"), FormDangKy.khoaNhom("DA-CAL"));
    }

    @Test
    void thieuCotHoacSaiTepThiBao() {
        assertThrows(ApiException.class, () -> FormDangKy.doc(List.of(List.of("Mã", "Tên"), List.of("1", "2"))));
        assertThrows(ApiException.class, () -> FormDangKy.doc(List.of(List.of("Mã sinh viên", "Họ và tên"), List.of("1", "2"))));
    }
}
