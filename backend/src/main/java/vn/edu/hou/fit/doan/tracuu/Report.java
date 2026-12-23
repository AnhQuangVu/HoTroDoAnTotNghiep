package vn.edu.hou.fit.doan.tracuu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;

/** Đọc chữ từ báo cáo Word/PDF, ẩn thông tin cá nhân và rà bố cục. Không cần AI. */
public final class Report {
    private Report() {}

    public record Masked(String text, int count) {}

    public record Section(String muc, boolean dat, String ghi_chu) {}

    private static final int MAX_XML = 20 * 1024 * 1024;

    public static String read(Path file) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".pdf")) {
            try (var doc = Loader.loadPDF(file.toFile())) {
                return new PDFTextStripper().getText(doc);
            }
        }
        if (name.endsWith(".docx")) {
            try (var zip = new ZipFile(file.toFile())) {
                var entry = zip.getEntry("word/document.xml");
                if (entry == null) throw new IOException("Tệp Word không đúng cấu trúc.");
                try (var in = zip.getInputStream(entry)) {
                    // Giới hạn dung lượng giải nén để chặn tệp nén độc hại.
                    return plain(new String(in.readNBytes(MAX_XML), StandardCharsets.UTF_8));
                }
            }
        }
        throw new IOException("Chỉ đọc được tệp .docx hoặc .pdf.");
    }

    /** Số trang; tệp Word lấy theo số Word ghi lúc lưu lần cuối. Không xác định được thì trả 0. */
    public static int pages(Path file) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".pdf")) {
            try (var doc = Loader.loadPDF(file.toFile())) {
                return doc.getNumberOfPages();
            }
        }
        try (var zip = new ZipFile(file.toFile())) {
            var entry = zip.getEntry("docProps/app.xml");
            if (entry == null) return 0;
            try (var in = zip.getInputStream(entry)) {
                Matcher m = Pattern.compile("<Pages>(\\d{1,5})</Pages>").matcher(new String(in.readNBytes(MAX_XML), StandardCharsets.UTF_8));
                return m.find() ? Integer.parseInt(m.group(1)) : 0;
            }
        }
    }

    static String plain(String xml) {
        return xml.replaceAll("</w:p>", "\n").replaceAll("<w:(tab|br)[^>]*/>", " ").replaceAll("<[^>]+>", "")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }

    /** Ẩn họ tên, mã đã biết, email và số điện thoại trước khi gửi ra ngoài (NĐ 13/2023). */
    public static Masked mask(String text, Collection<String> names) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFC);
        List<Pattern> patterns = new ArrayList<>();
        names.stream().filter(n -> n != null && n.length() >= 4).sorted(Comparator.comparingInt(String::length).reversed())
                .forEach(n -> patterns.add(Pattern.compile(Pattern.quote(Normalizer.normalize(n, Normalizer.Form.NFC)),
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)));
        patterns.add(Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+"));
        patterns.add(Pattern.compile("(?<!\\d)(\\+84|0)\\d{9}(?!\\d)"));
        patterns.add(Pattern.compile("(?i)\\b\\d{2}a\\d{4}d\\d{4}\\b|(?<!\\d)\\d{10,12}(?!\\d)"));
        int count = 0;
        for (Pattern p : patterns) {
            Matcher m = p.matcher(s);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                count++;
                m.appendReplacement(out, "[ẩn]");
            }
            m.appendTail(out);
            s = out.toString();
        }
        return new Masked(s, count);
    }

    static String fold(String text) {
        return Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private static final Map<String, String[]> SECTIONS = new LinkedHashMap<>();
    static {
        SECTIONS.put("Mở đầu", new String[]{"mo dau", "loi noi dau", "gioi thieu"});
        SECTIONS.put("Cơ sở lý thuyết", new String[]{"co so ly thuyet", "cong nghe su dung", "tong quan"});
        SECTIONS.put("Phân tích và thiết kế", new String[]{"phan tich", "thiet ke"});
        SECTIONS.put("Kiểm thử", new String[]{"kiem thu", "thu nghiem", "danh gia ket qua"});
        SECTIONS.put("Kết luận", new String[]{"ket luan"});
        SECTIONS.put("Tài liệu tham khảo", new String[]{"tai lieu tham khao"});
    }

    /** Một mục được coi là có khi một dòng tiêu đề ngắn chứa từ khóa của mục đó. */
    public static List<Section> outline(String text) {
        List<String> headings = fold(text).lines().map(String::strip).filter(l -> !l.isEmpty() && l.length() <= 90).toList();
        return SECTIONS.entrySet().stream().map(e -> {
            boolean found = headings.stream().anyMatch(h -> Arrays.stream(e.getValue()).anyMatch(h::contains));
            return new Section(e.getKey(), found, found ? "" : "Không thấy tiêu đề mục này trong báo cáo.");
        }).toList();
    }
}
