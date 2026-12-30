package vn.edu.hou.fit.doan.tracuu;

import jakarta.annotation.PreDestroy;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Có quyết định (duyệt, trả lại, yêu cầu bổ sung) thì gửi email cho người liên quan, dựa trên nhật ký hệ thống như chuông thông báo.
 * Chỉ gửi khi quyết định đã lưu xong và gửi ở luồng riêng, nên người duyệt không phải chờ; thư lỗi thì quyết định vẫn giữ.
 * Thư không kèm điểm. Phân công phản biện, thành viên hội đồng và giảng viên hướng dẫn có thư riêng ở chức năng tương ứng.
 */
@Service
public class BaoKetQuaService {
    private static final Logger LOG = LoggerFactory.getLogger(BaoKetQuaService.class);
    private static final String CUOI = "\n\nVui lòng đăng nhập hệ thống để xem chi tiết. Đây là thư tự động, không cần trả lời.";

    /** nhận: SV sinh viên trong nhóm, HD giảng viên hướng dẫn, PB phản biện, BM Trưởng bộ môn, GVU Giáo vụ. */
    private record Mau(String tieuDe, String noiDung, String nhan) {}

    /** Quyết định gắn với một đề tài. */
    private static final Map<String, Mau> DE_TAI = Map.ofEntries(
            m("DUYET_BM03_CHAM_A12", "Đã duyệt đề cương", "Giảng viên hướng dẫn đã duyệt đề cương. Đề tài đang chờ Ban Chủ nhiệm Khoa phê duyệt.", "SV"),
            m("TU_CHOI_YEU_CAU_SUA_BM03", "Yêu cầu sửa đề cương", "Đề cương được trả lại để nhóm chỉnh sửa rồi nộp lại.", "SV HD"),
            m("PHE_DUYET_DE_TAI", "Đã phê duyệt đề tài", "Ban Chủ nhiệm Khoa đã phê duyệt đề tài. Nhóm bắt đầu giai đoạn thực hiện.", "SV HD"),
            m("YEU_CAU_BO_SUNG_BC1", "Yêu cầu bổ sung báo cáo BC1", "Giáo vụ Khoa yêu cầu nhóm bổ sung báo cáo BC1 và nộp lại.", "SV"),
            m("YEU_CAU_BO_SUNG_BC2", "Yêu cầu bổ sung báo cáo BC2", "Giáo vụ Khoa yêu cầu nhóm bổ sung báo cáo BC2 và nộp lại.", "SV"),
            m("GVHD_CHO_DANG_KY_BV", "Đã duyệt đăng ký bảo vệ", "Giảng viên hướng dẫn đã đồng ý cho nhóm đăng ký bảo vệ. Nhóm nộp hồ sơ bảo vệ trên hệ thống.", "SV"),
            m("GVHD_KHONG_CHO_DANG_KY_BV", "Chưa duyệt đăng ký bảo vệ", "Giảng viên hướng dẫn chưa đồng ý cho nhóm đăng ký bảo vệ. Nhóm hoàn thiện rồi đăng ký lại.", "SV"),
            m("XAC_NHAN_BM09_CHUYEN_QT07", "Đã nhận đủ hồ sơ bảo vệ", "Giáo vụ Khoa đã xác nhận hồ sơ bảo vệ của nhóm đầy đủ.", "SV HD"),
            m("YEU_CAU_BO_SUNG_HO_SO", "Yêu cầu bổ sung hồ sơ bảo vệ", "Giáo vụ Khoa yêu cầu nhóm bổ sung hồ sơ bảo vệ và nộp lại.", "SV"),
            m("BCN_KHONG_DUYET_GVPB", "Trả lại đề xuất phản biện", "Ban Chủ nhiệm Khoa trả lại đề xuất giảng viên phản biện. Trưởng bộ môn đề xuất lại.", "BM"),
            m("KET_LUAN_KHONG_CHO_BAO_VE", "Không được bảo vệ", "Giảng viên nhận xét kết luận chưa cho nhóm bảo vệ.", "SV HD"),
            m("KET_LUAN_KHONG_DU_DK", "Không đủ điều kiện bảo vệ", "Giáo vụ Khoa kết luận nhóm không đủ điều kiện bảo vệ.", "SV HD"),
            m("HOAN_BAO_VE", "Hoãn bảo vệ", "Đề tài được hoãn bảo vệ và chờ xếp buổi khác.", "SV HD PB BM"),
            m("CHU_TICH_KY_BIEN_BAN", "Hội đồng đã chốt biên bản", "Chủ tịch hội đồng đã ký chốt biên bản. Kết quả có trên trang Điểm.", "SV HD"),
            m("YEU_CAU_SUA_TIEP_BM11", "Yêu cầu sửa tiếp sau bảo vệ", "Bản chỉnh sửa sau bảo vệ cần sửa tiếp rồi nộp lại.", "SV"),
            m("NHAN_LUU_CHIEU", "Đã nhận bản lưu chiểu", "Giáo vụ Khoa đã nhận bản lưu chiểu của nhóm.", "SV HD"));

    private static final Set<String> KHAC = Set.of("DUYET_BM01", "TU_CHOI_BM01", "KHEP_DON_XET_RIENG", "PHAN_CONG_GVHD_UC09A", "BCN_KHONG_DUYET_GVHD", "DUYET_DINH_MUC", "KHONG_DUYET_DINH_MUC",
            "GVHD_DUYET_DOI_TEN", "KHOA_DUYET_DOI_TEN", "KHOA_KHONG_DUYET_DOI_TEN", "XET_DIEU_KIEN_BC1", "XET_DIEU_KIEN_BC2",
            "PHE_DUYET_HOI_DONG_UC11", "YEU_CAU_SUA_HOI_DONG", "CONG_BO_LICH_HOI_DONG", "DOI_PHONG_HOI_DONG", "DUYET_DON_HOAN_BAO_VE", "TU_CHOI_DON_HOAN_BAO_VE",
            "THAY_DOI_THANH_VIEN_HOI_DONG", "BCN_PHE_DUYET_GVPB_UC09B", "THEM_THANH_VIEN_NHOM", "RUT_KHOI_NHOM", "THOI_LAM_DO_AN");

    private static Map.Entry<String, Mau> m(String viec, String tieuDe, String noiDung, String nhan) { return Map.entry(viec, new Mau(tieuDe, noiDung, nhan)); }

    private final ReminderService mail;
    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final DeTaiRepo topics;
    private final DonBm01Repo petitions;
    private final DonHoanBaoVeRepo hoan;
    private final YeuCauDoiDeTaiRepo renames;
    private final XacNhanChinhSuaRepo corrections;
    private final HoiDongRepo councils;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final BoMonRepo departments;
    private final vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong;
    private final TransactionTemplate doc;
    private final ExecutorService luong = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bao-ket-qua");
        t.setDaemon(true);
        return t;
    });

    public BaoKetQuaService(ReminderService mail, NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, NhomSvRepo groups, ThanhVienNhomRepo members, DeTaiRepo topics,
                            DonBm01Repo petitions, DonHoanBaoVeRepo hoan, YeuCauDoiDeTaiRepo renames, XacNhanChinhSuaRepo corrections, HoiDongRepo councils,
                            PhanBoDeTaiRepo slots, ThanhVienHoiDongRepo seats, BoMonRepo departments,
                            vn.edu.hou.fit.doan.hoidong.HoiDongService hoiDong, PlatformTransactionManager tm) {
        this.mail = mail;
        this.users = users;
        this.userRoles = userRoles;
        this.groups = groups;
        this.members = members;
        this.topics = topics;
        this.petitions = petitions;
        this.hoan = hoan;
        this.renames = renames;
        this.corrections = corrections;
        this.councils = councils;
        this.slots = slots;
        this.seats = seats;
        this.departments = departments;
        this.hoiDong = hoiDong;
        this.doc = new TransactionTemplate(tm);
        this.doc.setReadOnly(true);
    }

    /** Mặc định chạy sau khi giao dịch đã lưu xong; giao dịch bị hủy thì không gửi. */
    @TransactionalEventListener(fallbackExecution = true)
    public void khiCoQuyetDinh(NhatKy log) {
        if (!mail.configured() || !DE_TAI.containsKey(log.hanhDong) && !KHAC.contains(log.hanhDong)) return;
        luong.execute(() -> {
            try {
                List<ReminderService.Thu> thu = doc.execute(s -> soanThu(log));
                List<Boolean> ok = mail.sendMails(thu);
                if (ok.contains(false)) LOG.warn("Báo kết quả {}: {}/{} thư chưa gửi được.", log.hanhDong, ok.stream().filter(x -> !x).count(), ok.size());
            } catch (RuntimeException ex) {
                LOG.warn("Không soạn được thư báo kết quả {}: {}", log.hanhDong, ex.getClass().getSimpleName());
            }
        });
    }

    @PreDestroy
    void dong() throws InterruptedException {
        luong.shutdown();
        luong.awaitTermination(15, TimeUnit.SECONDS); // gửi nốt thư đang chờ
    }

    private List<ReminderService.Thu> soanThu(NhatKy log) {
        Map<String, Object> d = log.duLieuMoiJson == null ? Map.of() : log.duLieuMoiJson;
        String lyDo = Objects.toString(d.get("ly_do"), "").strip(), coLyDo = lyDo.isEmpty() ? "" : "\nLý do, nội dung cần sửa: " + lyDo;
        Set<String> nhan = new LinkedHashSet<>();
        String ve, noiDung, tieuDe;
        Mau mau = DE_TAI.get(log.hanhDong);
        if (mau != null) {
            long so = maCuoi(log.maBanGhi);
            DeTai t = topics.findById(log.hanhDong.equals("NHAN_LUU_CHIEU") ? corrections.findById(so).orElseThrow().maDeTai : so).orElseThrow();
            // mọi sinh viên được hoãn: người nộp đơn và người hướng dẫn đã có thư riêng
            boolean hoanBv = log.hanhDong.equals("HOAN_BAO_VE");
            nguoiCuaDeTai(t, hoanBv && lyDo.startsWith("Mọi sinh viên") ? "PB BM" : mau.nhan(), nhan);
            if (d.get("sinh_vien") instanceof Collection<?> rieng) members.findByMaNhom(t.maNhom).stream().filter(m -> !rieng.contains(m.maSv)).forEach(m -> nhan.remove(m.maSv)); // việc của riêng vài bạn
            tieuDe = mau.tieuDe();
            if (hoanBv) coLyDo = "\nLý do: " + lyDo; // hoãn thì không có gì phải sửa
            noiDung = mau.noiDung() + coLyDo;
            if (hoanBv) { // thành viên hội đồng cũng phải biết để không đến họp
                HoiDong h = councils.findById(Long.valueOf(log.maBanGhi.split(":")[0])).orElseThrow();
                if (List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN", "DA_DOI_CHIEU_BAN_CUNG").contains(h.trangThai)) seats.findByMaHd(h.maHd).forEach(s -> nhan.add(s.maGv));
                if (!h.loaiHd.equals("BAO_VE")) {
                    tieuDe = "Hoãn báo cáo " + h.loaiHd;
                    noiDung = "Buổi báo cáo " + h.loaiHd + " của đề tài được hoãn và chờ xếp buổi khác." + coLyDo;
                }
                noiDung += "\nHội đồng: " + h.tenHd + "\nBuổi họp đã hoãn: " + luc(h);
                if (slots.findByMaHd(h.maHd).isEmpty()) noiDung += "\nHội đồng không còn đề tài nào nên không họp.";
            }
            if (log.hanhDong.equals("CHU_TICH_KY_BIEN_BAN")) noiDung += "\nHội đồng: " + councils.findById(Long.valueOf(log.maBanGhi.split("-")[0])).orElseThrow().tenHd;
            ve = "Đề tài: " + t.tenDeTai;
        } else switch (log.hanhDong) {
            case "DUYET_BM01", "TU_CHOI_BM01" -> {
                boolean ok = log.hanhDong.equals("DUYET_BM01");
                nhan.add(petitions.findById(maCuoi(log.maBanGhi)).orElseThrow().maSv);
                tieuDe = ok ? "Đã duyệt đơn xét riêng" : "Không duyệt đơn xét riêng";
                ve = "Đơn xét riêng điều kiện làm đồ án, khóa luận tốt nghiệp";
                noiDung = (ok ? "Ban Chủ nhiệm Khoa đã đồng ý đơn của bạn." : "Ban Chủ nhiệm Khoa không đồng ý đơn của bạn.") + (ok ? "" : "\nLý do: " + lyDo);
            }
            case "KHEP_DON_XET_RIENG" -> {
                nhan.add(String.valueOf(d.get("ma_sv")));
                tieuDe = "Đã đủ điều kiện làm đồ án";
                ve = "Đơn xét riêng điều kiện làm đồ án, khóa luận tốt nghiệp";
                noiDung = "Ban Chủ nhiệm Khoa đã duyệt bạn theo danh sách đủ điều kiện, nên đơn xét riêng của bạn không cần xét nữa.";
            }
            case "PHAN_CONG_GVHD_UC09A", "BCN_KHONG_DUYET_GVHD" -> {
                NhomSv g = groups.findById(maCuoi(log.maBanGhi)).orElseThrow();
                ve = "Nhóm: " + g.tenNhom;
                if (log.hanhDong.equals("PHAN_CONG_GVHD_UC09A")) {
                    members.findByMaNhom(g.maNhom).forEach(x -> nhan.add(x.maSv));
                    NguoiDung gv = users.findById(String.valueOf(d.get("ma_gvhd"))).orElseThrow();
                    tieuDe = "Đã phân công giảng viên hướng dẫn";
                    noiDung = "Ban Chủ nhiệm Khoa đã duyệt giảng viên hướng dẫn của nhóm.\nGiảng viên hướng dẫn: " + gv.hoTen + lienHe(gv)
                            + "\nNhóm chủ động liên hệ thầy/cô để thống nhất đề tài.";
                } else {
                    truongBoMon(g.maBoMon, nhan);
                    tieuDe = "Trả lại phân công hướng dẫn";
                    noiDung = "Ban Chủ nhiệm Khoa trả lại phân công giảng viên hướng dẫn. Trưởng bộ môn phân công lại." + coLyDo;
                }
            }
            case "DUYET_DINH_MUC", "KHONG_DUYET_DINH_MUC" -> {
                boolean ok = log.hanhDong.equals("DUYET_DINH_MUC");
                truongBoMon(log.maBanGhi, nhan);
                ve = "Bộ môn: " + departments.findById(log.maBanGhi).orElseThrow().tenBoMon;
                tieuDe = ok ? "Đã duyệt định mức hướng dẫn" : "Trả lại đề xuất định mức hướng dẫn";
                noiDung = ok ? "Ban Chủ nhiệm Khoa đã duyệt định mức hướng dẫn: " + d.get("dinh_muc_duyet") + " nhóm mỗi giảng viên."
                        : "Ban Chủ nhiệm Khoa trả lại đề xuất định mức hướng dẫn." + coLyDo;
            }
            case "GVHD_DUYET_DOI_TEN", "KHOA_DUYET_DOI_TEN", "KHOA_KHONG_DUYET_DOI_TEN" -> {
                YeuCauDoiDeTai y = renames.findById(maCuoi(log.maBanGhi)).orElseThrow();
                boolean khoa = !log.hanhDong.equals("GVHD_DUYET_DOI_TEN"), ok = !"TU_CHOI".equals(d.get("trang_thai"));
                nguoiCuaDeTai(topics.findById(y.maDeTai).orElseThrow(), khoa ? "SV HD" : "SV", nhan);
                tieuDe = ok ? khoa ? "Đã duyệt đổi tên đề tài" : "Giảng viên hướng dẫn đồng ý đổi tên đề tài" : "Không duyệt đổi tên đề tài";
                ve = "Tên cũ: " + y.tenCu + "\nTên mới: " + y.tenMoi;
                noiDung = (khoa ? "Ban Chủ nhiệm Khoa " : "Giảng viên hướng dẫn ") + (ok ? "đã đồng ý đổi tên đề tài." + (khoa ? "" : " Yêu cầu đang chờ Ban Chủ nhiệm Khoa duyệt.")
                        : "không đồng ý đổi tên đề tài. Đề tài giữ tên cũ.") + (lyDo.isEmpty() ? "" : "\nLý do: " + lyDo);
            }
            case "XET_DIEU_KIEN_BC1", "XET_DIEU_KIEN_BC2" -> {
                String moc = log.hanhDong.substring("XET_DIEU_KIEN_".length()), nhanXet = Objects.toString(d.get("nhan_xet"), "").strip();
                boolean ok = Boolean.TRUE.equals(d.get("dong_y")), khongCho = Boolean.TRUE.equals(d.get("khong_cho_du"));
                DeTai t = topics.findById(maCuoi(log.maBanGhi)).orElseThrow();
                nguoiCuaDeTai(t, "SV", nhan);
                tieuDe = (ok ? "Đã đồng ý cho tham gia " : khongCho ? "Không được tham gia " : "Chưa được tham gia ") + moc;
                ve = "Đề tài: " + t.tenDeTai;
                noiDung = "Giảng viên hướng dẫn " + (ok ? "đã đồng ý cho nhóm tham gia " + moc + ". " + (Objects.toString(d.get("qua_han"), "").isEmpty() ? "Nhóm nộp báo cáo trên hệ thống."
                        : "Hạn nộp đã hết từ ngày " + d.get("qua_han") + ", nhóm liên hệ Giáo vụ Khoa để được gia hạn rồi mới nộp.") : khongCho ? "không cho nhóm tham gia " + moc + ". Kết quả " + moc + " của nhóm có trên trang Điểm."
                        : "chưa đồng ý cho nhóm tham gia " + moc + ". Nhóm hoàn thiện theo nhận xét.") + (nhanXet.isEmpty() ? "" : "\nNhận xét: " + nhanXet);
            }
            case "DUYET_DON_HOAN_BAO_VE", "TU_CHOI_DON_HOAN_BAO_VE" -> {
                boolean ok = log.hanhDong.equals("DUYET_DON_HOAN_BAO_VE");
                DonHoanBaoVe x = hoan.findById(((Number) d.get("ma_don")).longValue()).orElseThrow();
                DeTai t = topics.findById(x.maDeTai).orElseThrow();
                nhan.add(x.maSv);
                if (ok) nguoiCuaDeTai(t, "HD", nhan); // lý do từ chối là chuyện riêng, chỉ báo người nộp đơn
                tieuDe = ok ? "Đã duyệt đơn xin hoãn bảo vệ" : "Không duyệt đơn xin hoãn bảo vệ";
                ve = "Sinh viên: " + users.findById(x.maSv).orElseThrow().hoTen + "\nĐề tài: " + t.tenDeTai;
                noiDung = ok ? "Ban Chủ nhiệm Khoa đã đồng ý cho sinh viên hoãn bảo vệ." : "Ban Chủ nhiệm Khoa không đồng ý đơn xin hoãn bảo vệ.\nLý do: " + x.lyDoTuChoi;
            }
            case "PHE_DUYET_HOI_DONG_UC11", "YEU_CAU_SUA_HOI_DONG" -> {
                boolean ok = log.hanhDong.equals("PHE_DUYET_HOI_DONG_UC11");
                HoiDong h = councils.findById(maCuoi(log.maBanGhi)).orElseThrow();
                truongBoMon(h.maBoMon, nhan);
                if (ok) userRoles.findByMaVaiTro("GVU").forEach(r -> nhan.add(r.maNd));
                tieuDe = ok ? "Đã phê duyệt hội đồng" : "Yêu cầu lập lại hội đồng";
                ve = "Hội đồng: " + h.tenHd + "\nThời gian: " + luc(h);
                noiDung = ok ? "Ban Chủ nhiệm Khoa đã phê duyệt hội đồng. Hội đồng đang chờ Giáo vụ Khoa công bố lịch." : "Ban Chủ nhiệm Khoa chưa phê duyệt hội đồng. Trưởng bộ môn lập lại." + coLyDo;
            }
            case "THAY_DOI_THANH_VIEN_HOI_DONG" -> { // người mới đã có thư riêng, ở đây báo người ra khỏi hội đồng
                HoiDong h = councils.findById(maCuoi(log.maBanGhi)).orElseThrow();
                if (!h.trangThai.equals("DA_CONG_BO")) return List.of(); // chưa công bố thì họ chưa nhận lịch
                Set<String> con = new HashSet<>();
                seats.findByMaHd(h.maHd).forEach(s -> con.add(s.maGv));
                if (log.duLieuCuJson != null && log.duLieuCuJson.get("thanh_vien") instanceof Collection<?> cu)
                    for (Object x : cu) if (!con.contains(String.valueOf(x).split(":")[0])) nhan.add(String.valueOf(x).split(":")[0]);
                tieuDe = "Thôi tham gia hội đồng";
                ve = "Hội đồng: " + h.tenHd + "\nThời gian: " + luc(h);
                noiDung = "Ban Chủ nhiệm Khoa đã thay đổi thành viên hội đồng. Thầy/cô không còn trong hội đồng này nên không phải dự họp.";
            }
            case "BCN_PHE_DUYET_GVPB_UC09B" -> {
                Object cu = log.duLieuCuJson == null ? null : log.duLieuCuJson.get("ma_gvpb");
                if (cu == null || cu.equals(d.get("ma_gvpb"))) return List.of();
                nhan.add(String.valueOf(cu));
                tieuDe = "Thôi phản biện đề tài";
                ve = "Đề tài: " + topics.findById(maCuoi(log.maBanGhi)).orElseThrow().tenDeTai;
                noiDung = "Ban Chủ nhiệm Khoa đã phân công giảng viên khác phản biện đề tài. Thầy/cô không phải viết phiếu nhận xét cho đề tài này nữa.";
            }
            case "THEM_THANH_VIEN_NHOM", "RUT_KHOI_NHOM", "THOI_LAM_DO_AN" -> {
                boolean go = log.hanhDong.equals("RUT_KHOI_NHOM");
                String sv = go ? log.maBanGhi.split(":")[1] : String.valueOf(d.get("ma_sv"));
                NguoiDung u = users.findById(sv).orElseThrow();
                boolean thoi = log.hanhDong.equals("THOI_LAM_DO_AN");
                if (!thoi) nhan.add(sv);
                String ten = u.hoTen + " (" + sv + ")";
                if (log.bangTacDong.equals("nguoi_dung")) ve = "Sinh viên: " + ten; // bạn chưa có nhóm
                else {
                    NhomSv g = groups.findById(Long.valueOf(log.maBanGhi.split(":")[0])).orElseThrow();
                    members.findByMaNhom(g.maNhom).forEach(x -> nhan.add(x.maSv));
                    if (g.maGvhd != null) nhan.add(g.maGvhd);
                    ve = "Nhóm: " + g.tenNhom;
                    if (d.get("bao_them") instanceof Collection<?> them) them.forEach(x -> nhan.add(String.valueOf(x)));
                    if (d.get("de_tai_dung") != null) ve += "\nĐề tài: " + d.get("de_tai_dung");
                }
                tieuDe = go ? "Sinh viên ra khỏi nhóm" : log.hanhDong.equals("THOI_LAM_DO_AN") ? "Ghi nhận thôi làm đồ án" : "Thêm sinh viên vào nhóm";
                noiDung = go ? "Sinh viên " + ten + " không còn trong nhóm." : log.hanhDong.equals("THOI_LAM_DO_AN") ? "Giáo vụ Khoa đã ghi nhận sinh viên " + ten + " thôi làm đồ án " + dotThoi(d) + "."
                        : "Sinh viên " + ten + " đã được thêm vào nhóm.";
                if (d != null && d.get("de_tai_dung") != null) noiDung += " Nhóm không còn ai nên đề tài đã dừng. Thầy/cô không phải hướng dẫn, phản biện hay chấm đề tài này nữa.";
            }
            default -> { return thuLichHoiDong(councils.findById(maCuoi(log.maBanGhi)).orElseThrow(), log); }
        }
        nhan.remove(log.maNd); // người vừa quyết định không tự nhận thư
        List<ReminderService.Thu> out = new ArrayList<>();
        if (log.hanhDong.equals("THOI_LAM_DO_AN")) {
            them(out, String.valueOf(d.get("ma_sv")), tieuDe, "Giáo vụ Khoa đã ghi nhận bạn thôi làm đồ án " + dotThoi(d) + ". Nếu có nhầm lẫn, bạn liên hệ ngay Giáo vụ Khoa.");
            if (d.get("ma_gvhd") != null) them(out, String.valueOf(d.get("ma_gvhd")), "Nhóm đã giải thể: " + d.get("ten_nhom"),
                    noiDung + " Nhóm " + d.get("ten_nhom") + " không còn thành viên nên đã giải thể. Thầy/cô không còn hướng dẫn nhóm này nữa.");
        }
        for (String ma : nhan) them(out, ma, tieuDe + tenNgan(ve), noiDung + "\n\n" + ve);
        Object gvCu = log.hanhDong.equals("PHAN_CONG_GVHD_UC09A") && log.duLieuCuJson != null ? log.duLieuCuJson.get("ma_gvhd") : null;
        if (gvCu != null && !gvCu.equals(d.get("ma_gvhd"))) them(out, String.valueOf(gvCu), "Thôi hướng dẫn nhóm" + tenNgan(ve),
                "Ban Chủ nhiệm Khoa đã phân công giảng viên khác hướng dẫn nhóm. Thầy/cô không còn hướng dẫn nhóm này nữa.\n\n" + ve);
        return out;
    }

    /** Công bố lịch hoặc đổi phòng: sinh viên phải báo cáo ở buổi này, người hướng dẫn, phản biện biết giờ và phòng. Khi công bố, thành viên hội đồng đã có thư riêng. */
    private List<ReminderService.Thu> thuLichHoiDong(HoiDong h, NhatKy log) {
        boolean doiPhong = log.hanhDong.equals("DOI_PHONG_HOI_DONG");
        Map<String, List<String>> deTai = new LinkedHashMap<>();
        for (PhanBoDeTai p : slots.findByMaHd(h.maHd).stream().sorted(Comparator.comparing((PhanBoDeTai p) -> p.thuTuBaoCao)).toList()) {
            DeTai t = topics.findById(p.maDeTai).orElseThrow();
            Set<String> nhan = new LinkedHashSet<>();
            nguoiCuaDeTai(t, "BAO_VE".equals(h.loaiHd) ? "HD PB" : "HD", nhan);
            nhan.addAll(hoiDong.examinees(h, p.maDeTai)); // bạn đã bảo vệ xong hoặc được hoãn thì không dự buổi này
            nhan.forEach(ma -> deTai.computeIfAbsent(ma, k -> new ArrayList<>()).add(t.tenDeTai));
        }
        String tieuDe, moDau, phong;
        if (doiPhong) {
            List<String> tatCa = deTai.values().stream().flatMap(List::stream).distinct().toList();
            seats.findByMaHd(h.maHd).forEach(s -> deTai.put(s.maGv, tatCa));
            String cu = log.duLieuCuJson == null ? "" : Objects.toString(log.duLieuCuJson.get("phong_hoc"), "");
            String moi = String.valueOf(log.duLieuMoiJson.get("phong_hoc"));
            tieuDe = "Đổi phòng sang " + moi + ": " + h.tenHd + ", ";
            moDau = "Giáo vụ Khoa đã đổi phòng họp của hội đồng. Thời gian giữ nguyên.";
            phong = "Phòng mới: " + moi + (cu.isEmpty() ? "" : "\nPhòng cũ: " + cu);
        } else {
            seats.findByMaHd(h.maHd).forEach(s -> deTai.remove(s.maGv));
            tieuDe = ("BAO_VE".equals(h.loaiHd) ? "Lịch bảo vệ" : "Lịch báo cáo " + h.loaiHd) + ": ";
            moDau = "Giáo vụ Khoa đã công bố lịch hội đồng.";
            phong = "Phòng: " + h.phongHoc;
        }
        List<ReminderService.Thu> out = new ArrayList<>();
        deTai.forEach((ma, ds) -> them(out, ma, tieuDe + luc(h), moDau + "\n\nHội đồng: " + h.tenHd + "\nThời gian: " + luc(h)
                + "\n" + phong + "\nĐề tài:\n- " + String.join("\n- ", ds)));
        return out;
    }

    private void them(List<ReminderService.Thu> out, String ma, String tieuDe, String noiDung) {
        NguoiDung u = users.findById(ma).orElse(null);
        if (u == null || u.email == null || u.email.isBlank() || Boolean.TRUE.equals(u.trangThaiKhoa)) return;
        String chao = userRoles.existsByMaNdAndMaVaiTro(ma, "SV") ? "Chào " : "Kính gửi thầy/cô ";
        out.add(new ReminderService.Thu(u.email, "[FITHOU] " + tieuDe.replaceAll("\\s+", " "), chao + u.hoTen + ",\n\n" + noiDung + CUOI));
    }

    private static String dotThoi(Map<String, Object> d) { return d.get("dot_khac") == null ? "trong đợt này" : "ở đợt " + d.get("dot_khac"); }

    private void nguoiCuaDeTai(DeTai t, String cach, Set<String> nhan) {
        NhomSv g = groups.findById(t.maNhom).orElseThrow();
        for (String c : cach.split(" ")) switch (c) {
            case "SV" -> members.findByMaNhom(g.maNhom).forEach(x -> nhan.add(x.maSv));
            case "HD" -> { if (g.maGvhd != null) nhan.add(g.maGvhd); }
            case "PB" -> { if (t.maGvpb != null) nhan.add(t.maGvpb); }
            default -> truongBoMon(g.maBoMon, nhan);
        }
    }

    /** Trưởng bộ môn chưa ghi bộ môn thì phụ trách tất cả, như ở các bước đề xuất. */
    private void truongBoMon(String maBoMon, Set<String> nhan) {
        for (NguoiDungVaiTro r : userRoles.findByMaVaiTro("TBM")) {
            String bm = users.findById(r.maNd).map(u -> u.maBoMon).orElse(null);
            if (bm == null || maBoMon == null || bm.equals(maBoMon)) nhan.add(r.maNd);
        }
    }

    private static long maCuoi(String maBanGhi) { return Long.parseLong(maBanGhi.replaceFirst("^.*?([0-9]+)$", "$1")); }

    private static String luc(HoiDong h) { return h.caHop.format(DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy")); }

    /** Tên đề tài, nhóm, hội đồng ghi thêm vào tiêu đề thư. */
    private static String tenNgan(String ve) {
        String dong = ve.lines().reduce((a, b) -> b.startsWith("Thời gian") ? a : b).orElse("");
        int i = dong.indexOf(": ");
        return i < 0 ? "" : ": " + dong.substring(i + 2);
    }

    private static String lienHe(NguoiDung u) {
        return (u.email == null || u.email.isBlank() ? "" : ", email " + u.email) + (u.soDienThoai == null || u.soDienThoai.isBlank() ? "" : ", điện thoại " + u.soDienThoai);
    }
}
