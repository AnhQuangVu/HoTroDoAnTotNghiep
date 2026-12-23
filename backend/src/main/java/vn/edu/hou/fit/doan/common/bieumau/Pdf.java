package vn.edu.hou.fit.doan.common.bieumau;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.text.Normalizer;
import java.util.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Dựng PDF khổ A4 từ cùng nội dung với bản Word. Cần một phông TrueType có tiếng Việt. */
final class Pdf implements AutoCloseable {
    private static final float SIZE = 13, LEADING = 17, LEFT = 85, RIGHT = 57, TOP = 57, BOTTOM = 57, PAD = 4;
    private static final float WIDTH = PDRectangle.A4.getWidth() - LEFT - RIGHT;

    /** Cặp phông thường, đậm: phông chỉ định trước, sau đó phông có sẵn trên Windows và Linux. */
    private static final String[][] FONTS = {
            {"C:/Windows/Fonts/times.ttf", "C:/Windows/Fonts/timesbd.ttf"},
            {"/usr/share/fonts/truetype/liberation/LiberationSerif-Regular.ttf", "/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf"},
            {"/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"}};

    private final PDDocument doc = new PDDocument();
    private final PDFont regular, strong;
    private PDPageContentStream out;
    private float y;

    private Pdf(File plain, File bold) throws IOException {
        regular = PDType0Font.load(doc, plain);
        strong = PDType0Font.load(doc, bold);
    }

    /** Trả rỗng khi máy chủ không có phông phù hợp. */
    static Optional<byte[]> render(List<Docx.Block> blocks, String font, String boldFont) {
        List<String[]> candidates = new ArrayList<>();
        if (!font.isBlank()) candidates.add(new String[]{font, boldFont.isBlank() ? font : boldFont});
        candidates.addAll(Arrays.asList(FONTS));
        for (String[] c : candidates) {
            File plain = new File(c[0]), bold = new File(c[1]);
            if (!plain.isFile() || !bold.isFile()) continue;
            try (Pdf pdf = new Pdf(plain, bold)) {
                pdf.newPage();
                for (Docx.Block b : blocks) {
                    if (b instanceof Docx.Para p) pdf.paragraph(p);
                    else if (b instanceof Docx.Table t) pdf.table(t);
                    else pdf.newPage();
                }
                pdf.out.close();
                pdf.out = null;
                var bytes = new ByteArrayOutputStream();
                pdf.doc.save(bytes);
                return Optional.of(bytes.toByteArray());
            } catch (IOException e) {
                throw new IllegalStateException("Không tạo được tệp PDF", e);
            }
        }
        return Optional.empty();
    }

    private void newPage() throws IOException {
        if (out != null) out.close();
        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);
        out = new PDPageContentStream(doc, page);
        y = PDRectangle.A4.getHeight() - TOP;
    }

    private static float width(PDFont f, String s) throws IOException { return f.getStringWidth(s) / 1000 * SIZE; }

    /** Bỏ ký tự phông không vẽ được thay vì làm hỏng cả tệp. */
    private static String clean(PDFont f, String s) {
        StringBuilder r = new StringBuilder();
        Normalizer.normalize(s, Normalizer.Form.NFC).codePoints().forEach(c -> {
            String ch = c == '\t' ? " " : Character.toString(c);
            if (c < 32 && c != '\t') return;
            try {
                f.encode(ch);
                r.append(ch);
            } catch (IOException | IllegalArgumentException e) {
                r.append('?');
            }
        });
        return r.toString();
    }

    private static List<String> wrap(PDFont f, String text, float max) throws IOException {
        List<String> lines = new ArrayList<>();
        for (String raw : text.split("\r?\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : clean(f, raw).split(" ")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (width(f, next) <= max) {
                    line.setLength(0);
                    line.append(next);
                    continue;
                }
                if (!line.isEmpty()) lines.add(line.toString());
                line.setLength(0);
                for (int i = 0; i < word.length(); i++) { // từ dài hơn cả dòng thì cắt
                    if (width(f, line.toString() + word.charAt(i)) > max && !line.isEmpty()) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }
                    line.append(word.charAt(i));
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private void draw(PDFont f, String s, float x, float baseline) throws IOException {
        out.beginText();
        out.setFont(f, SIZE);
        out.newLineAtOffset(x, baseline);
        out.showText(s);
        out.endText();
    }

    private static float place(PDFont f, String s, String align, float x, float room) throws IOException {
        return switch (align) {
            case "center" -> x + (room - width(f, s)) / 2;
            case "right" -> x + room - width(f, s);
            default -> x;
        };
    }

    private void paragraph(Docx.Para p) throws IOException {
        PDFont f = p.bold() ? strong : regular;
        for (String line : wrap(f, p.text(), WIDTH)) {
            if (y - LEADING < BOTTOM) newPage();
            y -= LEADING;
            draw(f, line, place(f, line, p.align(), LEFT, WIDTH), y);
        }
        y -= 4;
    }

    private void table(Docx.Table t) throws IOException {
        int columns = t.rows().get(0).size();
        float cell = WIDTH / columns; y -= 6;
        for (int r = 0; r < t.rows().size(); r++) {
            PDFont f = r == 0 ? strong : regular;
            List<List<String>> wrapped = new ArrayList<>();
            int count = 1;
            for (String text : t.rows().get(r)) {
                List<String> lines = wrap(f, text == null ? "" : text, cell - 2 * PAD);
                wrapped.add(lines);
                count = Math.max(count, lines.size());
            }
            float height = count * LEADING + 2 * PAD;
            if (y - height < BOTTOM) newPage();
            for (int c = 0; c < columns; c++) {
                float x = LEFT + c * cell;
                if (t.border()) {
                    out.addRect(x, y - height, cell, height);
                    out.stroke();
                }
                float baseline = y - PAD - SIZE;
                for (String line : wrapped.get(c)) {
                    draw(f, line, place(f, line, t.border() ? "left" : "center", x + PAD, cell - 2 * PAD), baseline);
                    baseline -= LEADING;
                }
            }
            y -= height;
        }
    }

    @Override
    public void close() throws IOException {
        if (out != null) out.close();
        doc.close();
    }
}
