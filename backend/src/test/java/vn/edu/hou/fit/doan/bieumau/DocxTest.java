package vn.edu.hou.fit.doan.bieumau;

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
    void diemBangChu() {
        assertEquals("Bảy phẩy năm", FormService.words(new BigDecimal("7.5")));
        assertEquals("Mười", FormService.words(new BigDecimal("10")));
        assertEquals("Không", FormService.words(BigDecimal.ZERO));
        assertEquals("Tám phẩy ba", FormService.words(new BigDecimal("8.25")));
    }
}
