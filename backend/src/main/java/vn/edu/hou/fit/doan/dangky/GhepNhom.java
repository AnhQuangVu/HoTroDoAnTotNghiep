package vn.edu.hou.fit.doan.dangky;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import vn.edu.hou.fit.doan.domain.NguoiDung;

/**
 * Gom sinh viên thành nhóm dự kiến theo mã nhóm đã khai trên form. Form yêu cầu mã dạng ĐA/KL_chữ cái đầu tên các thành viên,
 * nên hai nhóm khác nhau vẫn có thể trùng mã: phải đối chiếu thêm giảng viên mong muốn, số người và chữ cái đầu của tên.
 */
final class GhepNhom {
    /** KHOP: lập được ngay. CAN_XEM: Giáo vụ xem rồi mới lập. CHUA_DUOC: chưa đủ điều kiện để lập. */
    enum KetQua { KHOP, CAN_XEM, CHUA_DUOC }

    static final class Nhom {
        final String ma;
        final List<NguoiDung> sv;
        KetQua ketQua = KetQua.KHOP;
        final List<String> lyDo = new ArrayList<>(), ghiChu = new ArrayList<>();

        Nhom(String ma, List<NguoiDung> sv) { this.ma = ma; this.sv = sv; }

        /** Nhận ra đúng nhóm Giáo vụ đã xem: đổi thành viên thì thành khóa khác. */
        String khoa() { return sv.stream().map(u -> u.maNd).sorted().collect(Collectors.joining("|")); }

        String giangVien() { return sv.stream().map(u -> u.dkGvhdNguyenVong).filter(Objects::nonNull).findFirst().orElse(null); }

        private void ha(KetQua k, String vi) {
            if (k.compareTo(ketQua) > 0) ketQua = k;
            lyDo.add(vi);
        }
    }

    private static final Pattern MA_CHU = Pattern.compile("^(?:da|kl)[^a-z0-9]*([a-z]+)$");

    private GhepNhom() {}

    /**
     * @param cho sinh viên được làm đồ án, có mã nhóm, chưa có nhóm
     * @param khac sinh viên khác trong đợt có khai mã nhóm, kèm lý do không xếp được (đã có nhóm, Khoa chưa duyệt)
     */
    static List<Nhom> xep(List<NguoiDung> cho, Map<NguoiDung, String> khac, int min, int max) {
        Map<String, List<NguoiDung>> theoMa = new LinkedHashMap<>();
        for (NguoiDung u : cho) theoMa.computeIfAbsent(FormDangKy.khoaNhom(u.dkMaNhom), k -> new ArrayList<>()).add(u);
        List<Nhom> out = new ArrayList<>();
        for (List<NguoiDung> list : theoMa.values()) {
            Nhom chung = xet(list, min, max);
            List<Nhom> tach = chung.ketQua == KetQua.KHOP ? List.of() : tachTheoGiangVien(list, min, max);
            if (tach.isEmpty()) out.add(chung);
            else {
                tach.forEach(n -> n.ghiChu.add("Có " + tach.size() + " nhóm khai cùng mã này, đã tách theo giảng viên mong muốn"));
                out.addAll(tach);
            }
        }
        Map<String, List<Nhom>> nhomTheoMa = out.stream().collect(Collectors.groupingBy(n -> FormDangKy.khoaNhom(n.ma)));
        khac.forEach((u, vi) -> nhomTheoMa.getOrDefault(FormDangKy.khoaNhom(u.dkMaNhom), List.of())
                .forEach(n -> n.ghiChu.add(ten(u) + " cũng khai mã này nhưng " + vi)));
        goiY(out, max);
        return out;
    }

    private static Nhom xet(List<NguoiDung> list, int min, int max) {
        Nhom n = new Nhom(list.get(0).dkMaNhom, list);
        // mã ghép từ mã sinh viên thì biết đích danh bạn nào còn thiếu
        List<String> khai = FormDangKy.cacMaSv(n.ma);
        List<String> thieu = khai.stream().filter(id -> list.stream().noneMatch(u -> u.maNd.equals(id))).toList();
        if (!thieu.isEmpty()) n.ha(KetQua.CHUA_DUOC, String.join(", ", thieu) + " chưa khai cùng nhóm này, chưa đủ điều kiện hoặc đã thuộc nhóm khác");
        String loi = khongHopLe(list, min, max);
        if (loi == null && cacGiangVien(list).size() > 1) loi = "các thành viên khai nguyện vọng giảng viên khác nhau";
        if (loi != null) n.ha(KetQua.CHUA_DUOC, loi);
        if (khai.isEmpty()) {
            String lech = lechChu(n.ma, list);
            if (lech != null) n.ha(KetQua.CAN_XEM, lech);
        }
        return n;
    }

    /** Lý do không lập được nhóm với các bạn này, hoặc null nếu hợp lệ. Khai khác giảng viên thì Giáo vụ vẫn lập tay được. */
    static String khongHopLe(List<NguoiDung> list, int min, int max) {
        if (list.size() < min || list.size() > max) return "có " + list.size() + " sinh viên đủ điều kiện, mỗi nhóm cần " + min + "–" + max;
        if (list.stream().map(u -> u.dkLoaiHocPhan).filter(Objects::nonNull).distinct().count() > 1) return "có bạn đăng ký đồ án, có bạn đăng ký khóa luận";
        return null;
    }

    private static Set<String> cacGiangVien(List<NguoiDung> list) {
        return list.stream().map(u -> u.dkGvhdNguyenVong).filter(Objects::nonNull).map(FormDangKy::tenNguoi).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Hai nhóm trùng mã nhưng khác giảng viên: chỉ tách khi mọi phần đều khớp mã, không thì để Giáo vụ xem. */
    private static List<Nhom> tachTheoGiangVien(List<NguoiDung> list, int min, int max) {
        if (cacGiangVien(list).size() < 2 || list.stream().anyMatch(u -> u.dkGvhdNguyenVong == null)) return List.of();
        List<Nhom> phan = list.stream().collect(Collectors.groupingBy(u -> FormDangKy.tenNguoi(u.dkGvhdNguyenVong), LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(l -> xet(l, min, max)).toList();
        return phan.stream().allMatch(n -> n.ketQua == KetQua.KHOP) ? phan : List.of();
    }

    /** Hai mã gõ lệch nhau (ĐA_MHLH và DA_MHL) mà ghép lại vừa khớp một trong hai mã thì nhiều khả năng là một nhóm. */
    private static void goiY(List<Nhom> ds, int max) {
        for (int i = 0; i < ds.size(); i++) {
            for (int j = i + 1; j < ds.size(); j++) {
                Nhom a = ds.get(i), b = ds.get(j);
                if (a.ketQua == KetQua.KHOP && b.ketQua == KetQua.KHOP) continue;
                List<NguoiDung> gop = new ArrayList<>(a.sv);
                gop.addAll(b.sv);
                if (khongHopLe(gop, 1, max) != null || cacGiangVien(gop).size() > 1 || lechChu(a.ma, gop) != null && lechChu(b.ma, gop) != null) continue;
                a.ghiChu.add("Có thể cùng nhóm với mã " + b.ma + " (" + cacTen(b.sv) + ")");
                b.ghiChu.add("Có thể cùng nhóm với mã " + a.ma + " (" + cacTen(a.sv) + ")");
            }
        }
    }

    /** Chữ cái đầu tên các thành viên lệch với mã nhóm chỗ nào; null là khớp. */
    static String lechChu(String ma, List<NguoiDung> list) {
        Matcher m = MA_CHU.matcher(FormDangKy.khongDau(ma));
        if (!m.matches()) return "mã không theo dạng ĐA_ hoặc KL_ kèm chữ cái đầu của tên, không đối chiếu được với tên các thành viên";
        List<String> thieu = new ArrayList<>(), thua = new ArrayList<>();
        for (char c : m.group(1).toUpperCase().toCharArray()) thieu.add(String.valueOf(c));
        int soChu = thieu.size();
        for (NguoiDung u : list) if (!thieu.remove(chuDau(u.hoTen))) thua.add(u.hoTen.trim());
        if (thieu.isEmpty() && thua.isEmpty()) return null;
        String s = "mã có " + soChu + " chữ cái, có " + list.size() + " bạn khai";
        if (!thieu.isEmpty()) s += "; chưa có bạn tên bắt đầu bằng " + String.join(", ", thieu);
        if (!thua.isEmpty()) s += "; " + String.join(", ", thua) + " không khớp chữ nào trong mã";
        return soChu > 1 && list.size() >= 2 * soChu ? s + "; có thể là hai nhóm trùng mã" : s;
    }

    private static String chuDau(String hoTen) {
        String t = FormDangKy.khongDau(hoTen);
        return t.isEmpty() ? "" : t.substring(t.lastIndexOf(' ') + 1).substring(0, 1).toUpperCase();
    }

    private static String ten(NguoiDung u) { return u.hoTen + " (" + u.maNd + ")"; }

    private static String cacTen(List<NguoiDung> l) { return l.stream().map(u -> u.hoTen).collect(Collectors.joining(", ")); }
}
