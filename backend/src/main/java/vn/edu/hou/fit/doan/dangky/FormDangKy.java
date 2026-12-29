package vn.edu.hou.fit.doan.dangky;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.edu.hou.fit.doan.common.ApiException;

/** Đọc tệp Excel xuất từ form đăng ký làm đồ án, khóa luận của Khoa. Nhận cột theo tiêu đề, không theo thứ tự. */
final class FormDangKy {
    /** Một câu trả lời. loi khác null thì không nhập dòng này. */
    record Dong(int so, String maSv, String hoTen, String email, LocalDate ngaySinh, String lop, String dienThoai, Integer tinChi,
                String monChuaHoc, boolean hetMon, String monDangKy, String chuyenNganh, String soTruong, String loai,
                String maNhom, String giangVien, String deTai, List<String> canhBao, String loi) {}

    private static final Map<String, Predicate<String>> COT = new LinkedHashMap<>();

    static {
        COT.put("email", h -> h.contains("email"));
        COT.put("ma_sv", h -> h.startsWith("ma sinh vien") || h.startsWith("ma sv"));
        COT.put("ho_ten", h -> h.startsWith("ho va ten") || h.startsWith("ho ten"));
        COT.put("loai", h -> h.startsWith("dang ky lam") || h.startsWith("loai hoc phan"));
        COT.put("ngay_sinh", h -> h.startsWith("ngay sinh"));
        COT.put("lop", h -> h.startsWith("lop"));
        COT.put("dien_thoai", h -> h.contains("dien thoai"));
        COT.put("tin_chi", h -> h.contains("tin chi"));
        COT.put("chua_hoc", h -> h.contains("chua hoc"));
        COT.put("dang_ky", h -> h.contains("da dang ky"));
        COT.put("chuyen_nganh", h -> h.startsWith("chuyen nganh"));
        COT.put("so_truong", h -> h.startsWith("so truong"));
        COT.put("ma_nhom", h -> h.startsWith("ma nhom"));
        COT.put("giang_vien", h -> h.contains("giang vien"));
        COT.put("de_tai", h -> h.startsWith("ten de tai"));
    }

    private static final Map<String, String> BAT_BUOC = new LinkedHashMap<>();

    static {
        BAT_BUOC.put("email", "Email");
        BAT_BUOC.put("ma_sv", "Mã sinh viên");
        BAT_BUOC.put("ho_ten", "Họ và tên");
        BAT_BUOC.put("loai", "Đăng ký làm KLTN/ĐATN");
        BAT_BUOC.put("ma_nhom", "Mã nhóm đăng ký");
    }

    private FormDangKy() {}

    /** Chữ thường, không dấu, một dấu cách: dùng để so tiêu đề, tên người, mã nhóm. */
    static String khongDau(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase().replaceAll("\\s+", " ").trim();
    }

    /** Tên người bỏ học hàm, học vị và lời ghi thêm: "Th.S Trần Tiến Dũng (đã làm việc)" và "Trần Tiến Dũng" là một. */
    static String tenNguoi(String s) {
        String t = khongDau(s).replaceAll("\\([^)]*\\)?", " ").replaceAll("\\b(th|t)\\s*\\.\\s*s\\b", "$1s")
                .replaceAll("[^a-z0-9]+", " ").trim()
                .replaceFirst("^(em |nhom )?da (co|lien he|lam viec|trao doi)( voi)? ", "")
                .replaceFirst(" (da (co|lien he|lam viec|trao doi|dong y)|huong dan)( .*)?$", "");
        return t.replaceFirst("^((thay|co|giang vien|gv|pgs|gs|ts|ths|cn|ks|tien si|thac si)\\s+)+", "");
    }

    static List<Dong> doc(List<List<String>> rows) {
        int dau = -1;
        Map<String, Integer> cot = Map.of();
        for (int i = 0; i < Math.min(rows.size(), 10) && dau < 0; i++) { // tệp có thể có dòng tên bảng ở trên
            Map<String, Integer> thu = timCot(rows.get(i));
            if (thu.containsKey("ma_sv") && thu.containsKey("ho_ten")) { dau = i; cot = thu; }
        }
        if (dau < 0) throw ApiException.sai("Không thấy dòng tiêu đề có cột Mã sinh viên và Họ và tên. Hãy chọn tệp Excel xuất từ form đăng ký.");
        List<String> thieu = new ArrayList<>();
        for (var e : BAT_BUOC.entrySet()) if (!cot.containsKey(e.getKey())) thieu.add(e.getValue());
        if (!thieu.isEmpty()) throw ApiException.sai("Tệp thiếu cột: " + String.join(", ", thieu) + ".");
        List<Dong> out = new ArrayList<>();
        for (int i = dau + 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (r.stream().allMatch(String::isBlank)) continue;
            out.add(dong(i + 1, r, cot));
        }
        return out;
    }

    private static Map<String, Integer> timCot(List<String> tieuDe) {
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < tieuDe.size(); i++) {
            String h = khongDau(tieuDe.get(i));
            for (var e : COT.entrySet()) {
                if (!out.containsKey(e.getKey()) && e.getValue().test(h)) { out.put(e.getKey(), i); break; }
            }
        }
        return out;
    }

    private static Dong dong(int so, List<String> r, Map<String, Integer> cot) {
        java.util.function.Function<String, String> o = k -> {
            Integer i = cot.get(k);
            String v = i == null || i >= r.size() || r.get(i) == null ? "" : r.get(i).trim();
            return v.replaceFirst("^['’‘]", "").trim(); // form yêu cầu gõ dấu ' ở trước ngày sinh, số điện thoại
        };
        List<String> canhBao = new ArrayList<>();
        String ma = o.apply("ma_sv").toUpperCase(), ten = o.apply("ho_ten"), email = o.apply("email");
        String lop = o.apply("lop"), nhom = maNhom(o.apply("ma_nhom"), ma), gv = trong(o.apply("giang_vien")), loai = loai(o.apply("loai"));

        LocalDate sinh = ngay(o.apply("ngay_sinh"));
        if (sinh == null && !o.apply("ngay_sinh").isEmpty()) canhBao.add("ngày sinh không đọc được");
        if (sinh != null && !sinh.isBefore(LocalDate.now())) { canhBao.add("ngày sinh không hợp lệ"); sinh = null; }
        String dt = o.apply("dien_thoai").replaceAll("[^0-9+]", "");
        if (dt.matches("[1-9]\\d{8}")) dt = "0" + dt; // Excel làm mất số 0 ở đầu
        if (!dt.isEmpty() && !dt.matches("\\+?\\d{9,14}")) { canhBao.add("số điện thoại không hợp lệ"); dt = ""; }
        Integer tc = null;
        Matcher m = Pattern.compile("\\d{1,4}").matcher(o.apply("tin_chi"));
        if (m.find() && Integer.parseInt(m.group()) <= 300) tc = Integer.valueOf(m.group());
        if (tc == null) canhBao.add("số tín chỉ không đọc được");
        if (lop.equalsIgnoreCase(ma) || lop.length() > 30) { canhBao.add("lớp hành chính ghi sai (cần mã lớp như 2210A01 hoặc 2210A01KS)"); lop = ""; }
        else if (loai != null && lechHe(lop, loai) != null) canhBao.add(lechHe(lop, loai));
        String chuaHoc = o.apply("chua_hoc");
        boolean hetMon = khongDau(chuaHoc).matches("0|khong|het.*|khong (con|co).*");

        String loi = null;
        if (!ma.matches("[A-Z0-9._-]{3,20}")) loi = "mã sinh viên không hợp lệ, hãy sửa lại cho đúng rồi nhập lại";
        else if (ten.isEmpty() || ten.length() > 100) loi = "thiếu họ tên";
        else if (khacEmail(ma, email)) loi = "mã sinh viên " + ma + " khác với email " + email + ", hãy sửa lại cho đúng rồi nhập lại";
        else if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 120) loi = "email không hợp lệ";
        else if (loai == null) loi = "chưa rõ đăng ký đồ án hay khóa luận";
        else if (nhom != null && nhom.length() > 120) loi = "mã nhóm dài quá 120 ký tự";
        else if (gv != null && gv.length() > 100) loi = "tên giảng viên dài quá 100 ký tự";
        String nganh = o.apply("chuyen_nganh").replaceFirst("^\\d+[.)]?\\s*", "");
        return new Dong(so, ma, ten, email, sinh, rong(lop), rong(dt), tc, rong(chuaHoc), hetMon, rong(o.apply("dang_ky")),
                rong(nganh.length() > 60 ? nganh.substring(0, 60) : nganh), rong(o.apply("so_truong")), loai, nhom, gv,
                trong(o.apply("de_tai")), canhBao, loi);
    }

    private static String rong(String s) { return s.isEmpty() ? null : s; }

    /** Form quy ước điền 0 khi chưa có nhóm hoặc không có nguyện vọng. */
    private static String trong(String s) { return s.isEmpty() || khongDau(s).matches("0+|khong|khong co|chua co") ? null : s; }

    private static final Pattern MA_SV = Pattern.compile("\\d{2}[A-Z]\\d{4}[A-Z]\\d{4}|\\d{2}[A-Z]\\d{7,9}(?=\\d{2}[A-Z]|[^A-Z0-9]|$)");

    /**
     * Sinh viên nối mã sinh viên của cả nhóm thành mã nhóm. Xếp lại theo thứ tự và thêm mã của chính người khai,
     * nên khai thứ tự nào, ngăn cách kiểu gì cũng ra cùng một mã. Mã tự đặt (ĐA_ABC) thì giữ nguyên.
     */
    private static String maNhom(String s, String maSv) {
        String v = trong(s);
        if (v == null) return null;
        String ma = v.toUpperCase().replaceAll("\\s+", " ");
        TreeSet<String> ds = new TreeSet<>(cacMaSv(ma));
        if (ds.isEmpty() || !MA_SV.matcher(ma).replaceAll("").matches("[^A-Z0-9Đ]*")) return ma.replace(" ", "");
        ds.add(maSv);
        return String.join("-", ds);
    }

    /** Email trường cấp có phần trước @ là mã sinh viên. Lệch với mã đã khai là gõ sai một trong hai; email cá nhân thì không so được. */
    private static boolean khacEmail(String ma, String email) {
        String ten = email.replaceFirst("@.*", "").toUpperCase();
        return MA_SV.matcher(ten).matches() && !ten.equals(ma);
    }

    /** Các mã sinh viên có trong mã nhóm; rỗng nếu là mã tự đặt. */
    static List<String> cacMaSv(String maNhom) {
        return maNhom == null ? List.of() : MA_SV.matcher(maNhom).results().map(java.util.regex.MatchResult::group).distinct().toList();
    }

    /** Cùng nhóm nhưng gõ "ĐA_CAL", "DA-CAL" vẫn tính là một mã. */
    static String khoaNhom(String ma) { return khongDau(ma).replaceAll("[^a-z0-9]", ""); }

    /** Lớp kỹ sư có đuôi KS (2310A03KS), lớp cử nhân thì không (2310A03). Chưa có lớp thì chưa biết hệ. */
    static String heTheoLop(String lop) {
        String t = lop == null ? "" : lop.toUpperCase().replaceAll("[^A-Z0-9]", "");
        return t.isEmpty() ? null : t.endsWith("KS") ? "KY_SU_DATN" : "CU_NHAN_KLTN";
    }

    /** Vì sao chưa biết sinh viên thuộc hệ nào; null là lớp khớp với loại đăng ký. Kỹ sư làm đồ án, cử nhân làm khóa luận. */
    static String lechHe(String lop, String loai) {
        String he = heTheoLop(lop);
        if (he == null) return "chưa có lớp nên chưa rõ hệ kỹ sư hay cử nhân";
        boolean kySu = he.equals("KY_SU_DATN");
        if (loai == null || kySu == loai.equals("DATN")) return null;
        return "lớp " + lop + " là hệ " + (kySu ? "kỹ sư nhưng đăng ký khóa luận" : "cử nhân nhưng đăng ký đồ án");
    }

    private static String loai(String s) {
        String t = khongDau(s);
        if (t.contains("khoa luan") || t.contains("kltn")) return "KLTN";
        if (t.contains("do an") || t.contains("datn")) return "DATN";
        return t.equals("1") ? "DATN" : t.equals("2") ? "KLTN" : null;
    }

    private static LocalDate ngay(String s) {
        try {
            Matcher m = Pattern.compile("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4})").matcher(s);
            if (m.matches()) return LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
            if (s.matches("\\d{4}-\\d{2}-\\d{2}")) return LocalDate.parse(s);
            if (s.matches("[1-5]\\d{4}")) return LocalDate.of(1899, 12, 30).plusDays(Integer.parseInt(s)); // ngày Excel lưu dạng số
        } catch (DateTimeException e) {
            return null;
        }
        return null;
    }
}
