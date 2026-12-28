package vn.edu.hou.fit.doan.dangky;

import static org.junit.jupiter.api.Assertions.*;
import static vn.edu.hou.fit.doan.dangky.GhepNhom.KetQua.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import vn.edu.hou.fit.doan.domain.NguoiDung;

class GhepNhomTest {
    private int so;

    private List<NguoiDung> sv(String ma, String gv, String... ten) {
        List<NguoiDung> out = new ArrayList<>();
        for (String t : ten) {
            NguoiDung u = new NguoiDung();
            u.maNd = String.format("23A1001D%04d", ++so);
            u.hoTen = t;
            u.dkMaNhom = ma;
            u.dkGvhdNguyenVong = gv;
            u.dkLoaiHocPhan = ma.startsWith("KL") ? "KLTN" : "DATN";
            out.add(u);
        }
        return out;
    }

    @SafeVarargs
    private static List<GhepNhom.Nhom> xep(List<NguoiDung>... l) { return GhepNhom.xep(Arrays.stream(l).flatMap(List::stream).toList(), Map.of(), 3, 5); }

    private static GhepNhom.Nhom mot(List<GhepNhom.Nhom> l) { assertEquals(1, l.size()); return l.get(0); }

    @Test
    void tenKhopChuCaiThiLapDuoc() {
        assertEquals(KHOP, mot(xep(sv("ĐA_CAL", "Trần Tiến Dũng", "Trọng Chiến", "Quang Anh"), sv("DA-CAL", "ThS. Trần Tiến Dũng", "Khánh Ly"))).ketQua);
        assertEquals(KHOP, mot(xep(sv("KL_AĐĐH", null, "Ngọc Hiếu", "Minh Đăng", "Đình Anh", "Duy Đạt"))).ketQua);
    }

    @Test
    void haiNhomTrungMa() {
        List<NguoiDung> a = sv("DA_ACL", "Trần Tiến Dũng", "Quang Anh", "Trọng Chiến", "Khánh Ly"), b = sv("DA_ACL", "Lê Hữu Dũng", "Văn An", "Văn Cường", "Thị Linh");
        var tach = xep(a, b);
        assertEquals(List.of(KHOP, KHOP), tach.stream().map(n -> n.ketQua).toList());
        assertEquals(List.of(a, b), tach.stream().map(n -> n.sv).toList());

        // nhóm thứ hai chưa đủ người: cộng lại vẫn 5 bạn, trước đây bị gộp thành một nhóm
        assertEquals(CHUA_DUOC, mot(xep(a, b.subList(0, 2))).ketQua);
        b.forEach(u -> u.dkGvhdNguyenVong = "Trần Tiến Dũng");
        var gop = mot(xep(a, b.subList(0, 2)));
        assertEquals(CAN_XEM, gop.ketQua, "cùng giảng viên nhưng thừa người so với mã");
        assertTrue(gop.lyDo.get(0).contains("Văn An"), gop.lyDo.toString());
        gop = mot(xep(a, b));
        assertEquals(CHUA_DUOC, gop.ketQua);
        assertTrue(gop.lyDo.toString().contains("hai nhóm trùng mã"), gop.lyDo.toString());
    }

    @Test
    void maGoLechThiGoiYNhomGan() {
        var ds = xep(sv("ĐA_MHLH", "TS. Vũ Xuân Hạnh", "Đức Hợp", "Tuệ Linh", "Minh Hải"), sv("DA_MHL", "TS.Vũ Xuân Hạnh", "Văn Mạnh"));
        assertEquals(List.of(CAN_XEM, CHUA_DUOC), ds.stream().map(n -> n.ketQua).toList());
        assertTrue(ds.get(0).ghiChu.get(0).contains("DA_MHL") && ds.get(1).ghiChu.get(0).contains("ĐA_MHLH"));
        ds = xep(sv("KL_TLCM", "Nguyễn Thị Tâm", "Minh Chiến", "Mạnh Tiến", "Duy Lập", "Tuấn Minh"), sv("KL_THLCM", "Nguyễn Thị Tâm", "Thị Hiền"));
        assertEquals(List.of(KHOP, CHUA_DUOC), ds.stream().map(n -> n.ketQua).toList());
        assertTrue(ds.get(0).ghiChu.get(0).contains("Hiền"));
    }

    @Test
    void lechMaHoacMaTuDatThiGiaoVuXem() {
        assertEquals(CAN_XEM, mot(xep(sv("KL_HKT", null, "Ngọc Kiên", "Đức Mạnh", "Tiến Hùng", "Minh Duy"))).ketQua);
        assertEquals(CAN_XEM, mot(xep(sv("KL_BHHL", null, "Minh Hiếu", "Quốc Huy", "Xuân Lộc", "Thị Hà", "Công Ba"))).ketQua);
        assertEquals(CAN_XEM, mot(xep(sv("NHOM1", null, "Văn A", "Văn B", "Văn C"))).ketQua);
    }

    @Test
    void banChuaDuocDuyetThiGhiTen() {
        var l = sv("KL_TTU", null, "Duy Thuỷ", "Tố Uyên", "Phương Thảo", "Văn Tám");
        var n = mot(GhepNhom.xep(l.subList(0, 3), Map.of(l.get(3), "chưa được duyệt"), 3, 5));
        assertEquals(KHOP, n.ketQua);
        assertTrue(n.ghiChu.get(0).contains("Văn Tám"));
    }
}
