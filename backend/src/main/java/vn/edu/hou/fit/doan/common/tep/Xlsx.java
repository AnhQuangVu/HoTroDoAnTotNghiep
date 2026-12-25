package vn.edu.hou.fit.doan.common.tep;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import vn.edu.hou.fit.doan.common.ApiException;

/** Đọc và ghi trang tính đầu tiên của tệp .xlsx (có định dạng tiêu đề, viền ô, độ rộng cột tự động và lọc dữ liệu). */
final class Xlsx {
    private static final int MAX_PART = 5 * 1024 * 1024, MAX_ROWS = 5000;
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Xlsx() {}

    static byte[] write(List<List<String>> rows) {
        return write(rows, null);
    }

    static byte[] write(List<List<String>> rows, String title) {
        boolean hasTitle = title != null && !title.isBlank();
        int colCount = rows.stream().mapToInt(List::size).max().orElse(1);
        colCount = Math.max(1, Math.min(colCount, 100));

        int[] widths = computeWidths(rows, colCount);
        int headerRowNum = hasTitle ? 3 : 1;
        int totalRows = (hasTitle ? 2 : 0) + rows.size();
        String lastCol = colRef(colCount - 1);

        StringBuilder sheet = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        if (!rows.isEmpty()) {
            sheet.append("<sheetViews><sheetView workbookViewId=\"0\">")
                    .append("<pane ySplit=\"").append(headerRowNum)
                    .append("\" topLeftCell=\"A").append(headerRowNum + 1)
                    .append("\" activePane=\"bottomLeft\" state=\"frozen\"/>")
                    .append("</sheetView></sheetViews>");
        }
        sheet.append("<sheetFormatPr defaultRowHeight=\"20\"/><cols>");
        for (int c = 0; c < colCount; c++) {
            sheet.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                    .append("\" width=\"").append(widths[c]).append("\" customWidth=\"1\"/>");
        }
        sheet.append("</cols><sheetData>");

        int currentRow = 1;
        if (hasTitle) {
            int dataCount = Math.max(0, rows.size() - 1);
            appendMergedBannerRow(sheet, currentRow++, colCount, title.trim(), 1, 28);
            appendMergedBannerRow(sheet, currentRow++, colCount,
                    "Ngày xuất: " + LocalDateTime.now().format(TS_FMT) + "  |  Tổng số dòng: " + dataCount, 2, 20);
        }

        for (int rIdx = 0; rIdx < rows.size(); rIdx++) {
            List<String> row = rows.get(rIdx);
            boolean isHeader = rIdx == 0;
            boolean isEvenData = !isHeader && (rIdx % 2 == 0);
            int maxLines = 1;
            for (String v : row) {
                if (v != null && v.contains("\n")) maxLines = Math.max(maxLines, v.split("\n", -1).length);
            }
            int rowHeight = isHeader ? 26 : Math.max(20, maxLines * 16 + 4);
            sheet.append("<row r=\"").append(currentRow).append("\" ht=\"").append(rowHeight).append("\" customHeight=\"1\">");
            for (int c = 0; c < colCount; c++) {
                String value = c < row.size() && row.get(c) != null ? row.get(c) : "";
                String ref = colRef(c) + currentRow;
                boolean isNum = !isHeader && value.matches("-?(0|[1-9]\\d{0,8})(\\.\\d+)?");
                int style = isHeader ? 3
                        : isNum ? (isEvenData ? 7 : 6)
                        : (isShortCentered(value) ? (isEvenData ? 9 : 8) : (isEvenData ? 5 : 4));
                if (isNum) {
                    sheet.append("<c r=\"").append(ref).append("\" s=\"").append(style).append("\"><v>").append(value).append("</v></c>");
                } else {
                    sheet.append("<c r=\"").append(ref).append("\" s=\"").append(style)
                            .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escape(value)).append("</t></is></c>");
                }
            }
            sheet.append("</row>");
            currentRow++;
        }
        sheet.append("</sheetData>");

        // chuẩn .xlsx bắt autoFilter đứng trước mergeCells; ngược lại thì Excel không mở được tệp
        if (!rows.isEmpty() && totalRows >= headerRowNum) {
            sheet.append("<autoFilter ref=\"A").append(headerRowNum).append(":").append(lastCol).append(totalRows).append("\"/>");
        }
        if (hasTitle && colCount > 1) {
            sheet.append("<mergeCells count=\"2\">")
                    .append("<mergeCell ref=\"A1:").append(lastCol).append("1\"/>")
                    .append("<mergeCell ref=\"A2:").append(lastCol).append("2\"/>")
                    .append("</mergeCells>");
        }
        sheet.append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/></worksheet>");

        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            put(zip, "[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/></Types>");
            put(zip, "_rels/.rels", rels("officeDocument", "xl/workbook.xml"));
            put(zip, "xl/workbook.xml", "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"DuLieu\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels",
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/styles.xml", stylesXml());
            put(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void appendMergedBannerRow(StringBuilder sheet, int rowNum, int colCount, String text, int style, int height) {
        sheet.append("<row r=\"").append(rowNum).append("\" ht=\"").append(height).append("\" customHeight=\"1\">");
        for (int c = 0; c < colCount; c++) {
            String ref = colRef(c) + rowNum;
            if (c == 0) {
                sheet.append("<c r=\"").append(ref).append("\" s=\"").append(style)
                        .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(escape(text)).append("</t></is></c>");
            } else {
                sheet.append("<c r=\"").append(ref).append("\" s=\"").append(style).append("\"/>");
            }
        }
        sheet.append("</row>");
    }

    private static int[] computeWidths(List<List<String>> rows, int colCount) {
        int[] widths = new int[colCount];
        Arrays.fill(widths, 12);
        for (List<String> row : rows) {
            for (int c = 0; c < colCount && c < row.size(); c++) {
                String v = row.get(c);
                if (v == null) continue;
                int maxLine = 0;
                for (String line : v.split("\n", -1)) maxLine = Math.max(maxLine, line.length());
                widths[c] = Math.max(widths[c], Math.min(48, maxLine + 4));
            }
        }
        return widths;
    }

    private static boolean isShortCentered(String v) {
        return v.equals("Có") || v.equals("Không") || v.equals("—") || v.matches("\\d{2}/\\d{2}/\\d{4}(\\s\\d{2}:\\d{2})?");
    }

    private static String colRef(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index;
        while (n >= 0) {
            sb.insert(0, (char) ('A' + (n % 26)));
            n = n / 26 - 1;
        }
        return sb.toString();
    }

    private static String stylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"4\">"
                + "<font><sz val=\"11\"/><color rgb=\"FF1E293B\"/><name val=\"Arial\"/></font>"
                + "<font><b/><sz val=\"14\"/><color rgb=\"FF1E3A8A\"/><name val=\"Arial\"/></font>"
                + "<font><i/><sz val=\"10\"/><color rgb=\"FF475569\"/><name val=\"Arial\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Arial\"/></font>"
                + "</fonts>"
                + "<fills count=\"4\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1E3A8A\"/></patternFill></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF8FAFC\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\">"
                + "<border><left/><right/><top/><bottom/><diagonal/></border>"
                + "<border>"
                + "<left style=\"thin\"><color rgb=\"FFCBD5E1\"/></left>"
                + "<right style=\"thin\"><color rgb=\"FFCBD5E1\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFCBD5E1\"/></top>"
                + "<bottom style=\"thin\"><color rgb=\"FFCBD5E1\"/></bottom>"
                + "<diagonal/>"
                + "</border>"
                + "</borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"10\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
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
