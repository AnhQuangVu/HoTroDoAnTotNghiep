package vn.edu.hou.fit.doan.common.bieumau;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Tạo tệp .docx tối giản (đoạn văn, bảng, ngắt trang), khổ A4, Times New Roman. */
public class Docx {
    private final StringBuilder body = new StringBuilder();

    /** Nội dung theo thứ tự, để dựng lại thành PDF. */
    sealed interface Block {}
    record Para(String text, String align, boolean bold) implements Block {}
    record Table(List<List<String>> rows, boolean border) implements Block {}
    record Break() implements Block {}
    private final List<Block> blocks = new ArrayList<>();

    static String esc(String s) {
        return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String para(String text, String align, boolean bold) {
        StringBuilder r = new StringBuilder();
        String[] lines = (text == null ? "" : text).split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) r.append("<w:br/>");
            r.append("<w:t xml:space=\"preserve\">").append(esc(lines[i])).append("</w:t>");
        }
        return "<w:p><w:pPr><w:spacing w:after=\"80\"/><w:jc w:val=\"" + align + "\"/></w:pPr><w:r><w:rPr>"
                + "<w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                + (bold ? "<w:b/>" : "") + "<w:sz w:val=\"26\"/></w:rPr>" + r + "</w:r></w:p>";
    }

    private Docx add(String text, String align, boolean bold) {
        blocks.add(new Para(text == null ? "" : text, align, bold));
        body.append(para(text, align, bold));
        return this;
    }

    public Docx p(String text) { return add(text, "left", false); }
    public Docx bold(String text) { return add(text, "left", true); }
    public Docx center(String text) { return add(text, "center", true); }
    public Docx right(String text) { return add(text, "right", false); }
    public Docx pageBreak() {
        blocks.add(new Break());
        body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>");
        return this;
    }

    private Docx grid(List<List<String>> rows, boolean border) {
        blocks.add(new Table(rows, border));
        String line = border ? "single" : "nil";
        body.append("<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/><w:tblBorders>");
        for (String side : List.of("top", "left", "bottom", "right", "insideH", "insideV")) {
            body.append("<w:").append(side).append(" w:val=\"").append(line).append("\" w:sz=\"4\"/>");
        }
        body.append("</w:tblBorders></w:tblPr><w:tblGrid>").append("<w:gridCol/>".repeat(rows.get(0).size())).append("</w:tblGrid>");
        for (int i = 0; i < rows.size(); i++) {
            body.append("<w:tr>");
            for (String cell : rows.get(i)) {
                body.append("<w:tc><w:tcPr/>").append(para(cell, border ? "left" : "center", i == 0)).append("</w:tc>");
            }
            body.append("</w:tr>");
        }
        body.append("</w:tbl>");
        return this;
    }

    /** Bảng có viền, dòng đầu là tiêu đề. */
    public Docx table(List<List<String>> rows) { return grid(rows, true).p(""); }

    /** Hàng ô chữ ký không viền. */
    public Docx signatures(String... titles) {
        return grid(List.of(List.of(titles), Arrays.stream(titles)
                .map(x -> x.isEmpty() ? "" : "(Ký và ghi rõ họ tên)\n\n\n\n").toList()), false);
    }

    List<Block> blocks() { return blocks; }

    public byte[] build() {
        String head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
        String doc = head + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>" + body
                + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1701\"/></w:sectPr></w:body></w:document>";
        String types = head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>";
        String rels = head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>";
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (String[] part : new String[][]{{"[Content_Types].xml", types}, {"_rels/.rels", rels}, {"word/document.xml", doc}}) {
                zip.putNextEntry(new ZipEntry(part[0]));
                zip.write(part[1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }
}
