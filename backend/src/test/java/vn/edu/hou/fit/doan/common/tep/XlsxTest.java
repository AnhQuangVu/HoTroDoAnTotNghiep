package vn.edu.hou.fit.doan.common.tep;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

class XlsxTest {
    @Test
    void writeWithTitleGeneratesStylesMergeAndAutoFilter() throws Exception {
        byte[] bytes = Xlsx.write(List.of(
                List.of("Mã SV", "Họ tên", "Điểm"),
                List.of("22A1001D0101", "Nguyễn Minh Khôi", "9.25"),
                List.of("22A1001D0102", "Trần Thảo Vy", "8.5")
        ), "Bảng điểm đồ án");

        Map<String, String> entries = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                entries.put(e.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        assertTrue(entries.containsKey("xl/styles.xml"));
        String sheet = entries.get("xl/worksheets/sheet1.xml");
        assertNotNull(sheet);
        assertTrue(sheet.contains("<mergeCell ref=\"A1:C1\"/>"));
        assertTrue(sheet.contains("<autoFilter ref=\"A3:C5\"/>"));
        assertTrue(sheet.indexOf("<autoFilter") < sheet.indexOf("<mergeCells"), "sai thứ tự thì Excel không mở được tệp");
        assertTrue(sheet.contains("state=\"frozen\""));
        assertTrue(sheet.contains("Bảng điểm đồ án"));
    }

    @Test
    void writeWithoutTitleRoundTripsThroughRead() {
        List<List<String>> input = List.of(
                List.of("ma_nd", "ho_ten", "vai_tro"),
                List.of("22A1001D0101", "Nguyễn Minh Khôi", "SV")
        );
        byte[] bytes = Xlsx.write(input);
        List<List<String>> parsed = Xlsx.read(new ByteArrayInputStream(bytes));
        assertEquals(input, parsed);
    }
}
