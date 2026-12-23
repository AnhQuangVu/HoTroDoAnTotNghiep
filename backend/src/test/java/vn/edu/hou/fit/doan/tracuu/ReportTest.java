package vn.edu.hou.fit.doan.tracuu;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ReportTest {
    @Test
    void anThongTinCaNhan() {
        var masked = Report.mask("Sinh viên Nguyễn Văn A, mã 21A1001D0098, thư a.nv@sv.edu.vn, điện thoại 0912345678.",
                List.of("Nguyễn Văn A"));
        assertEquals(4, masked.count());
        for (String secret : List.of("Nguyễn Văn A", "21A1001D0098", "a.nv@sv.edu.vn", "0912345678")) {
            assertFalse(masked.text().contains(secret), secret);
        }
    }

    @Test
    void raBoCuc() {
        var sections = Report.outline("MỞ ĐẦU\nNội dung\nChương 1. Cơ sở lý thuyết\nChương 2. Phân tích và thiết kế\nKẾT LUẬN");
        assertTrue(sections.get(0).dat());
        assertTrue(sections.get(1).dat());
        assertTrue(sections.get(2).dat());
        assertFalse(sections.get(3).dat(), "không có mục kiểm thử");
        assertTrue(sections.get(4).dat());
        assertFalse(sections.get(5).dat(), "không có tài liệu tham khảo");
    }

    @Test
    void docChuTuXmlCuaWord() {
        assertEquals("Một & hai\nBa", Report.plain("<w:p><w:r><w:t>Một &amp; hai</w:t></w:r></w:p><w:t>Ba</w:t>"));
    }
}
