package vn.edu.hou.fit.doan.dangky;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.BiConsumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Phân hệ 2.0 Quản lý đăng ký đề tài: mở đợt đồ án (2.1), cập nhật các mốc hạn (2.2). */
@Service
@Transactional
public class DotDoAnService {
    private static final Map<String, BiConsumer<DotDoAn, LocalDate>> MOC_HAN = new LinkedHashMap<>();

    static {
        MOC_HAN.put("han_nop_don_bm01", (d, v) -> d.hanNopDonBm01 = v);
        MOC_HAN.put("han_dang_ky_nhom", (d, v) -> d.hanDangKyNhom = v);
        MOC_HAN.put("han_nop_de_cuong", (d, v) -> d.hanNopDeCuong = v);
        MOC_HAN.put("han_doi_de_tai", (d, v) -> d.hanDoiDeTai = v);
        MOC_HAN.put("han_nop_bc1", (d, v) -> d.hanNopBc1 = v);
        MOC_HAN.put("han_nop_bc2", (d, v) -> d.hanNopBc2 = v);
        MOC_HAN.put("han_nop_ho_so_bv", (d, v) -> d.hanNopHoSoBv = v);
        MOC_HAN.put("han_bao_ve", (d, v) -> d.hanBaoVe = v);
        MOC_HAN.put("han_chinh_sua_bm11", (d, v) -> d.hanChinhSuaBm11 = v);
    }

    private final DotDoAnRepo cohorts;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    private final NhomSvRepo groups;

    public DotDoAnService(DotDoAnRepo cohorts, NhomSvRepo groups, TopicRules rules, AuditService audit, Me me) {
        this.cohorts = cohorts;
        this.groups = groups;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    private static LocalDate date(String v, String message) {
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw ApiException.sai(message);
        }
    }

    /** Sửa các mốc hạn của đợt hiện tại, hoặc của đợt trước còn đề tài chưa xong ({ma_dot}). */
    public Res updateDeadlines(Body in) {
        DotDoAn now = rules.currentCohort();
        String ma = in.strOr("ma_dot", now.maDot);
        DotDoAn dot = cohorts.findById(ma).orElseThrow(() -> ApiException.khongThay("Không tìm thấy đợt đồ án."));
        me.require("GVU"); // mốc hạn của đợt: Giáo vụ Khoa (FR-02.3)
        Map<String, Object> changed = new LinkedHashMap<>();
        doiNgay(dot, now, in, changed);
        MOC_HAN.forEach((key, set) -> {
            if (in.str(key).isEmpty()) return;
            set.accept(dot, date(in.str(key), "Ngày '" + key + "' phải đúng định dạng năm-tháng-ngày hợp lệ."));
            changed.put(key, in.str(key));
        });
        if (changed.isEmpty()) throw ApiException.sai("Không có thay đổi nào để lưu.");
        // Đợt trước đã hết ngày thì gia hạn cho đề tài còn lại phải vượt qua ngày kết thúc của đợt.
        validateTimeline(dot, !dot.maDot.equals(now.maDot) && dot.ngayBatDau.isBefore(now.ngayBatDau));
        cohorts.save(dot);
        audit.log("CAP_NHAT_MOC_HAN", "dot_do_an", dot.maDot, null, changed);
        return Res.ok("Đã lưu lịch hạn đợt đồ án.");
    }

    /** Gõ sai ngày bắt đầu, kết thúc khi mở đợt thì sửa ở đây; hai đợt không được chồng lên nhau. */
    private void doiNgay(DotDoAn dot, DotDoAn now, Body in, Map<String, Object> changed) {
        String message = "Ngày bắt đầu, ngày kết thúc của đợt không hợp lệ.";
        LocalDate from = in.str("ngay_bat_dau").isEmpty() ? dot.ngayBatDau : date(in.str("ngay_bat_dau"), message);
        LocalDate to = in.str("ngay_ket_thuc").isEmpty() ? dot.ngayKetThuc : date(in.str("ngay_ket_thuc"), message);
        if (from.equals(dot.ngayBatDau) && to.equals(dot.ngayKetThuc)) return;
        if (!to.isAfter(from)) throw ApiException.sai("Ngày kết thúc phải sau ngày bắt đầu.");
        for (DotDoAn x : cohorts.findAll()) {
            if (!x.maDot.equals(dot.maDot) && !from.isAfter(x.ngayKetThuc) && !to.isBefore(x.ngayBatDau)) {
                throw ApiException.sai("Thời gian của đợt bị chồng lên đợt " + x.maDot + ".");
            }
        }
        if (dot.maDot.equals(now.maDot) && from.isAfter(LocalDate.now()) && !groups.findByMaDotOrderByMaNhomDesc(dot.maDot).isEmpty()) {
            throw ApiException.xungDot("Đợt đang chạy và đã có nhóm sinh viên, ngày bắt đầu không được sau hôm nay.");
        }
        changed.put("ngay_bat_dau", from.toString());
        changed.put("ngay_ket_thuc", to.toString());
        dot.ngayBatDau = from;
        dot.ngayKetThuc = to;
    }

    private static void validateTimeline(DotDoAn d, boolean quaNgayKetThuc) {
        LocalDate[][] seq = {
                { d.hanNopDonBm01, d.hanDangKyNhom },
                { d.hanDangKyNhom, d.hanNopDeCuong },
                { d.hanNopDeCuong, d.hanNopBc1 },
                { d.hanNopBc1, d.hanNopBc2 },
                { d.hanNopBc2, d.hanNopHoSoBv },
                { d.hanNopHoSoBv, d.hanBaoVe },
                { d.hanBaoVe, d.hanChinhSuaBm11 },
                { d.hanNopDeCuong, d.hanDoiDeTai },
                { d.hanDoiDeTai, d.hanNopBc2 }
        };
        String[][] names = {
                { "Nộp đơn xét riêng", "Đăng ký nhóm" },
                { "Đăng ký nhóm", "Nộp đề cương" },
                { "Nộp đề cương", "Nộp BC1" },
                { "Nộp BC1", "Nộp BC2" },
                { "Nộp BC2", "Nộp hồ sơ bảo vệ" },
                { "Nộp hồ sơ bảo vệ", "Bảo vệ" },
                { "Bảo vệ", "Chỉnh sửa sau bảo vệ" },
                { "Nộp đề cương", "Đổi đề tài" },
                { "Đổi đề tài", "Nộp BC2" }
        };
        LocalDate[] all = { d.hanNopDonBm01, d.hanDangKyNhom, d.hanNopDeCuong, d.hanDoiDeTai, d.hanNopBc1, d.hanNopBc2, d.hanNopHoSoBv, d.hanBaoVe, d.hanChinhSuaBm11 };
        for (LocalDate dt : all) {
            if (dt != null && (dt.isBefore(d.ngayBatDau) || !quaNgayKetThuc && dt.isAfter(d.ngayKetThuc))) {
                throw ApiException.sai("Các mốc hạn phải nằm trong khoảng thời gian của đợt (" + d.ngayBatDau + " đến " + d.ngayKetThuc + ").");
            }
        }
        for (int i = 0; i < seq.length; i++) {
            if (seq[i][0] != null && seq[i][1] != null && seq[i][1].isBefore(seq[i][0])) {
                throw ApiException.sai("Mốc '" + names[i][1] + "' không được sớm hơn mốc '" + names[i][0] + "'.");
            }
        }
    }

    /** Mốc để trống được gợi ý theo lịch 15 tuần tính từ ngày bắt đầu (như đợt mẫu), không vượt quá ngày kết thúc; Giáo vụ sửa được. */
    private static void suggestDeadlines(DotDoAn d) {
        if (d.hanNopDonBm01 == null) d.hanNopDonBm01 = suggest(d, 7);
        if (d.hanDangKyNhom == null) d.hanDangKyNhom = suggest(d, 14);
        if (d.hanNopDeCuong == null) d.hanNopDeCuong = suggest(d, 28);
        if (d.hanNopBc1 == null) d.hanNopBc1 = suggest(d, 49);
        if (d.hanDoiDeTai == null) d.hanDoiDeTai = suggest(d, 56);
        if (d.hanNopBc2 == null) d.hanNopBc2 = suggest(d, 70);
        if (d.hanNopHoSoBv == null) d.hanNopHoSoBv = suggest(d, 98);
        if (d.hanBaoVe == null) d.hanBaoVe = suggest(d, 105);
        if (d.hanChinhSuaBm11 == null) d.hanChinhSuaBm11 = suggest(d, 119);
    }

    private static LocalDate suggest(DotDoAn d, int days) {
        LocalDate x = d.ngayBatDau.plusDays(days);
        return x.isAfter(d.ngayKetThuc) ? d.ngayKetThuc : x;
    }

    /** Tạo đợt mới. Đợt mới thành đợt hiện tại từ ngày bắt đầu, nên không được chồng lên đợt đang chạy. */
    public Res createCohort(Body in) {
        me.require("GVU"); // mở đợt: Giáo vụ Khoa (FR-02.3)
        String year = in.str("nam_hoc");
        if (!year.matches("\\d{4}-\\d{4}") || Integer.parseInt(year.substring(5)) != Integer.parseInt(year.substring(0, 4)) + 1) {
            throw ApiException.sai("Năm học phải có dạng 2026-2027 (hai năm liên tiếp).");
        }
        String message = "Vui lòng nhập ngày bắt đầu và ngày kết thúc của đợt.";
        LocalDate from = date(in.str("ngay_bat_dau"), message), to = date(in.str("ngay_ket_thuc"), message);
        if (to.isBefore(from)) throw ApiException.sai("Ngày kết thúc phải sau ngày bắt đầu.");
        DotDoAn current = cohorts.findAllByOrderByNgayBatDauDesc().stream().findFirst().orElse(null);
        if (current != null && !from.isAfter(current.ngayKetThuc)) {
            throw ApiException.sai("Ngày bắt đầu của đợt mới phải sau ngày kết thúc của đợt trước (" + current.ngayKetThuc.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ").");
        }
        DotDoAn dot = new DotDoAn();
        dot.namHoc = year;
        dot.ngayBatDau = from;
        dot.ngayKetThuc = to;
        MOC_HAN.forEach((key, set) -> {
            if (!in.str(key).isEmpty()) set.accept(dot, date(in.str(key), "Mốc hạn không hợp lệ."));
        });
        suggestDeadlines(dot);
        validateTimeline(dot, false);
        int n = 1;
        do dot.maDot = "DOT-" + year.substring(0, 4) + "-" + n++;
        while (cohorts.existsById(dot.maDot));
        dot.cauHinhTrongSoJson = current != null ? new LinkedHashMap<>(current.cauHinhTrongSoJson)
                : Map.of("a11", 0.05, "a12", 0.10, "a13", 0.15, "a14", 0.15, "a22", 0.55);
        cohorts.save(dot);
        audit.log("TAO_DOT_MOI", "dot_do_an", dot.maDot, null, Map.of("nam_hoc", year));
        return Res.ok(Map.of("ma_dot", dot.maDot), from.isAfter(LocalDate.now())
                ? "Đã tạo đợt mới. Đợt này thành đợt hiện tại từ ngày " + from.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + "; đến lúc đó hệ thống vẫn dùng đợt đang chạy."
                : "Đã tạo đợt mới. Đợt này là đợt hiện tại; đề tài chưa xong của đợt trước vẫn hiện để làm tiếp.");
    }
}
