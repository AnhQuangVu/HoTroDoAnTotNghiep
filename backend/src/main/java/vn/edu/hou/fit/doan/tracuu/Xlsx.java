package vn.edu.hou.fit.doan.tracuu;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import vn.edu.hou.fit.doan.common.ApiException;

/** Đọc và ghi trang tính đầu tiên của tệp .xlsx (một tệp zip chứa XML). Đủ cho bảng danh sách, không xử lý công thức, định dạng. */
final class Xlsx {
    private static final int MAX_PART = 5 * 1024 * 1024, MAX_ROWS = 5000;

    private Xlsx() {}

    static byte[] write(List<List<String>> rows) {
        StringBuilder sheet = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetFormatPr defaultRowHeight=\"15\"/><cols><col min=\"1\" max=\"30\" width=\"24\" customWidth=\"1\"/></cols><sheetData>");
        for (List<String> row : rows) {
            sheet.append("<row>");
            for (String value : row) {
                String v = value == null ? "" : value;
                // số ngắn, không có số 0 đứng đầu thì để kiểu số; mã sinh viên 10 chữ số vẫn là chữ
                if (v.matches("-?(0|[1-9]\\d{0,8})(\\.\\d+)?")) sheet.append("<c><v>").append(v).append("</v></c>");
                else sheet.append("<c t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escape(v)).append("</t></is></c>");
            }
            sheet.append("</row>");
        }
        sheet.append("</sheetData></worksheet>");
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            put(zip, "[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            put(zip, "_rels/.rels", rels("officeDocument", "xl/workbook.xml"));
            put(zip, "xl/workbook.xml", "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels", rels("worksheet", "worksheets/sheet1.xml"));
            put(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    static List<List<String>> read(InputStream in) {
        try (var zip = new ZipInputStream(in)) {
            byte[] sheet = null, shared = null;
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                boolean isSheet = e.getName().equals("xl/worksheets/sheet1.xml"), isShared = e.getName().equals("xl/sharedStrings.xml");
                if (!isSheet && !isShared) continue;
                byte[] data = zip.readNBytes(MAX_PART + 1);
                if (data.length > MAX_PART) throw ApiException.sai("Tệp Excel quá lớn.");
                if (isSheet) sheet = data; else shared = data;
            }
            if (sheet == null) throw ApiException.sai("Không đọc được tệp. Hãy chọn tệp Excel .xlsx.");
            List<String> strings = new ArrayList<>();
            if (shared != null) {
                NodeList items = parse(shared).getElementsByTagName("si");
                for (int i = 0; i < items.getLength(); i++) strings.add(text((Element) items.item(i)));
            }
            List<List<String>> rows = new ArrayList<>();
            NodeList list = parse(sheet).getElementsByTagName("row");
            if (list.getLength() > MAX_ROWS) throw ApiException.sai("Tệp Excel có quá 5000 dòng.");
            for (int i = 0; i < list.getLength(); i++) {
                List<String> row = new ArrayList<>();
                NodeList cells = ((Element) list.item(i)).getElementsByTagName("c");
                for (int j = 0; j < cells.getLength(); j++) {
                    Element c = (Element) cells.item(j);
                    int column = column(c.getAttribute("r"), row.size());
                    while (row.size() < column) row.add("");
                    row.add(value(c, strings));
                }
                if (row.stream().anyMatch(v -> !v.isBlank())) rows.add(row);
            }
            return rows;
        } catch (IOException e) {
            throw ApiException.sai("Không đọc được tệp. Hãy chọn tệp Excel .xlsx.");
        }
    }

    private static String value(Element cell, List<String> strings) {
        String type = cell.getAttribute("t");
        if (type.equals("inlineStr")) return text(cell).trim();
        NodeList v = cell.getElementsByTagName("v");
        if (v.getLength() == 0) return "";
        String raw = v.item(0).getTextContent().trim();
        try {
            if (type.equals("s")) return strings.get(Integer.parseInt(raw)).trim();
            // Excel lưu mã sinh viên gõ dạng số, có khi theo ký hiệu 2.0216001E9
            if (type.isEmpty() || type.equals("n")) return new BigDecimal(raw).stripTrailingZeros().toPlainString();
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw ApiException.sai("Tệp Excel bị hỏng ở một ô dữ liệu.");
        }
        return raw;
    }

    /** "C7" là cột thứ 2 (tính từ 0). Không ghi vị trí thì là ô kế tiếp. */
    private static int column(String ref, int next) {
        int n = 0;
        for (int i = 0; i < ref.length() && Character.isLetter(ref.charAt(i)) && n < 1000; i++) n = n * 26 + (ref.charAt(i) - 'A' + 1);
        return n == 0 ? next : Math.min(n - 1, 100);
    }

    private static String text(Element e) {
        NodeList t = e.getElementsByTagName("t");
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < t.getLength(); i++) s.append(t.item(i).getTextContent());
        return s.toString();
    }

    private static Document parse(byte[] xml) {
        try {
            var f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); // chặn XXE
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw ApiException.sai("Tệp Excel bị hỏng.");
        }
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String rels(String type, String target) {
        return "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/" + type + "\" Target=\"" + target + "\"/></Relationships>";
    }

    private static String escape(String s) {
        return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
