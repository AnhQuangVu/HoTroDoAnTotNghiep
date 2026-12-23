package vn.edu.hou.fit.doan.common.bieumau;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;

class DocxTest {
    @Test
    void tepWordCoXmlHopLe() throws Exception {
        byte[] data = new Docx().center("TIÊU ĐỀ").p("Ký tự <đặc biệt> & xuống\ndòng\u0001")
                .table(List.of(List.of("A", "B"), List.of("1", "2"))).signatures("", "Người ký").build();
        Map<String, byte[]> parts = read(data);
        assertEquals(3, parts.size());
        for (byte[] xml : parts.values()) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        }
    }

    private static Map<String, byte[]> read(byte[] data) throws IOException {
        Map<String, byte[]> parts = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) parts.put(e.getName(), zip.readAllBytes());
        }
        return parts;
    }

    @Test
    void xuatPdfGiuTiengViet() throws Exception {
        var doc = new Docx().center("BIÊN BẢN").p("Đánh giá đồ án ".repeat(40))
                .table(List.of(List.of("Họ tên", "Điểm"), List.of("Nguyễn Văn Đức", "8,5"))).pageBreak().signatures("Thư ký", "Chủ tịch");
        var pdf = Pdf.render(doc.blocks(), "", "");
        org.junit.jupiter.api.Assumptions.assumeTrue(pdf.isPresent(), "máy không có phông tiếng Việt");
        try (var loaded = org.apache.pdfbox.Loader.loadPDF(pdf.get())) {
            assertEquals(2, loaded.getNumberOfPages());
            String text = new org.apache.pdfbox.text.PDFTextStripper().getText(loaded);
            assertTrue(text.contains("Nguyễn Văn Đức") && text.contains("Chủ tịch"), text);
        }
    }

    @Test
    void diemBangChu() {
        assertEquals("Bảy phẩy năm", FormService.words(new BigDecimal("7.5")));
        assertEquals("Mười", FormService.words(new BigDecimal("10")));
        assertEquals("Không", FormService.words(BigDecimal.ZERO));
        assertEquals("Tám phẩy hai năm", FormService.words(new BigDecimal("8.25")));
    }
}
