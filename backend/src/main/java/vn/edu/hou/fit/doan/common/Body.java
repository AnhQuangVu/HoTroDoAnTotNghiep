package vn.edu.hou.fit.doan.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/** Đọc dữ liệu JSON gửi lên; sai kiểu thì báo 422 thay vì lỗi máy chủ. */
public class Body {
    private static final String SAI_DINH_DANG = "Dữ liệu gửi lên không đúng định dạng. Vui lòng kiểm tra lại các trường nhập.";
    private final Map<String, Object> m;

    public Body(Map<String, Object> m) { this.m = m == null ? Map.of() : m; }

    public boolean has(String k) { return m.containsKey(k); }

    public Object raw(String k) { return m.get(k); }

    public static String text(Object v) {
        if (v == null) return "";
        if (v instanceof Map || v instanceof List) throw ApiException.sai(SAI_DINH_DANG);
        return String.valueOf(v).trim();
    }

    public String str(String k) { return text(m.get(k)); }

    public String strOr(String k, String def) {
        String s = str(k);
        return s.isEmpty() ? def : s;
    }

    public String orNull(String k) { return strOr(k, null); }

    /** Định dạng nhận trước khi bảo vệ; bản chỉnh sửa sau bảo vệ (BM-11) chỉ nhận PDF, mã nguồn là .zip. */
    public static final String[] TAI_LIEU = {"pdf", "doc", "docx"}, SLIDE = {"pdf", "ppt", "pptx"};

    /** Địa chỉ tệp nộp, đúng một trong các định dạng cho phép. Bỏ trống thì trả về chuỗi rỗng. */
    public String tep(String k, String... exts) {
        String s = str(k);
        if (!s.isEmpty() && !List.of(exts).contains(s.substring(s.lastIndexOf('.') + 1).toLowerCase())) {
            throw ApiException.sai("Tệp nộp không đúng định dạng. Mục này chỉ nhận ." + String.join(", .", exts) + ".");
        }
        return s;
    }

    /** Cờ đồng ý/từ chối: thiếu hoặc sai kiểu thì null, không tự suy ra "đồng ý". */
    public Boolean bool(String k) {
        return switch (text(m.get(k)).toLowerCase()) {
            case "true", "1" -> true;
            case "false", "0" -> false;
            default -> null;
        };
    }

    public boolean requireBool(String k, String msg) {
        Boolean b = bool(k);
        if (b == null) throw ApiException.sai(msg);
        return b;
    }

    /** Lý do khi trả lại; người phải làm lại cần biết để sửa cho đúng. */
    public String lyDoTraLai(String nguoiNhan) {
        String s = str("ly_do");
        if (s.isEmpty()) throw ApiException.sai("Vui lòng ghi rõ lý do để " + nguoiNhan + ".");
        return s;
    }

    public int intOr(String k, int def) {
        String s = str(k);
        if (s.isEmpty()) return def;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { throw ApiException.sai(SAI_DINH_DANG); }
    }

    public List<?> list(String k) {
        Object v = m.get(k);
        if (v == null) return List.of();
        if (v instanceof List<?> l) return l;
        throw ApiException.sai(SAI_DINH_DANG);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object v) {
        if (v == null) return Map.of();
        if (v instanceof Map<?, ?> x) return (Map<String, Object>) x;
        if (v instanceof List<?> l && l.isEmpty()) return Map.of();
        throw ApiException.sai(SAI_DINH_DANG);
    }

    public Map<String, Object> map(String k) { return asMap(m.get(k)); }

    public static boolean isNumber(Object v) {
        try { new BigDecimal(text(v)); return true; } catch (NumberFormatException e) { return false; }
    }

    /** Điểm hợp lệ thang 0–10; ngoài thang thì báo lỗi, không âm thầm cắt về biên. */
    public static BigDecimal score(Object v) {
        if (!isNumber(v)) throw ApiException.sai("Điểm phải là số trong khoảng từ 0 đến 10.");
        BigDecimal d = new BigDecimal(text(v));
        if (d.signum() < 0 || d.compareTo(BigDecimal.TEN) > 0) throw ApiException.sai("Điểm phải là số trong khoảng từ 0 đến 10.");
        // Phụ lục 20.1, mục 6a: điểm có thể lẻ đến một chữ số thập phân.
        if (d.stripTrailingZeros().scale() > 1) throw ApiException.sai("Điểm chỉ được lẻ đến một chữ số thập phân, ví dụ 7,5.");
        return d.setScale(2, RoundingMode.HALF_UP);
    }
}
