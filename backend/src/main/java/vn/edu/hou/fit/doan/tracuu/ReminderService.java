package vn.edu.hou.fit.doan.tracuu;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import vn.edu.hou.fit.doan.common.TopicRules;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Phân hệ 7 Hỗ trợ tra cứu, chức năng 7.4: nhắc hạn.
 * Nhắc hạn qua email (FR-09.4): chỉ gửi cho người còn việc chưa làm, thư không kèm điểm.
 */
@Service
public class ReminderService {
    private static final Logger LOG = LoggerFactory.getLogger(ReminderService.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int WINDOW = 3;
    private static final int LATE_DAYS = 14;

    private final DotDoAnRepo cohorts;
    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final DeTaiRepo topics;
    private final NopSanPhamDotRepo submissions;
    private final HoSoBaoVeRepo dossiers;
    private final NhanXetRepo reviews;
    private final DiemHocPhanRepo scores;
    private final HoiDongRepo councils;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final String from;
    private final String web;
    private final JavaMailSenderImpl mail;

    public ReminderService(DotDoAnRepo cohorts, NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, NhomSvRepo groups, ThanhVienNhomRepo members, DeTaiRepo topics,
                           NopSanPhamDotRepo submissions, HoSoBaoVeRepo dossiers, NhanXetRepo reviews, DiemHocPhanRepo scores,
                           HoiDongRepo councils, PhanBoDeTaiRepo slots, ThanhVienHoiDongRepo seats,
                           @Value("${app.smtp.host:}") String host, @Value("${app.smtp.port:587}") int port,
                           @Value("${app.smtp.user:}") String user, @Value("${app.smtp.password:}") String password,
                           @Value("${app.smtp.from:}") String from, @Value("${app.web-url:}") String web) {
        this.web = web.strip();
        this.cohorts = cohorts;
        this.users = users;
        this.userRoles = userRoles;
        this.groups = groups;
        this.members = members;
        this.topics = topics;
        this.submissions = submissions;
        this.dossiers = dossiers;
        this.reviews = reviews;
        this.scores = scores;
        this.councils = councils;
        this.slots = slots;
        this.seats = seats;
        this.from = !from.isBlank() ? from : !user.isBlank() ? user : "fithou@localhost";
        if (host.isBlank()) {
            this.mail = null;
            return;
        }
        this.mail = new JavaMailSenderImpl();
        mail.setHost(host);
        mail.setPort(port);
        var p = mail.getJavaMailProperties();
        p.put("mail.smtp.connectiontimeout", "5000");
        p.put("mail.smtp.timeout", "10000");
        // khai sẵn tên máy và người gửi: không khai thì mỗi thư phải chờ Windows tra tên máy vài giây
        p.put("mail.smtp.localhost", "localhost");
        p.put("mail.from", this.from);
        if (!user.isBlank()) {
            mail.setUsername(user);
            mail.setPassword(password);
            p.put("mail.smtp.auth", "true");
            p.put("mail.smtp.starttls.enable", "true");
            p.put("mail.smtp.starttls.required", "true");
        }
    }

    public boolean configured() { return mail != null; }

    public record Thu(String to, String subject, String text) {}

    /** Gửi nhiều thư trong một lần kết nối; trả về từng thư gửi được hay không, ghi nhật ký máy chủ (không ghi nội dung thư). */
    public List<Boolean> sendMails(List<Thu> list) {
        if (mail == null) return Collections.nCopies(list.size(), false);
        if (list.isEmpty()) return List.of();
        var messages = list.stream().map(t -> {
            var m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(t.to());
            m.setSubject(t.subject());
            m.setText(web.isEmpty() ? t.text() : t.text() + "\n\nĐịa chỉ hệ thống: " + web); // mọi thư đều chỉ rõ vào đâu
            return m;
        }).toList();
        try {
            mail.send(messages.toArray(SimpleMailMessage[]::new));
            return Collections.nCopies(list.size(), true);
        } catch (MailParseException ex) {
            // một địa chỉ sai làm cả đợt chưa gửi thư nào: gửi lại từng thư để chỉ thư đó bị bỏ
            if (list.size() > 1) return list.stream().map(t -> sendMails(List.of(t)).get(0)).toList();
            LOG.warn("Địa chỉ email không hợp lệ.");
            return List.of(false);
        } catch (MailSendException ex) {
            LOG.warn("Máy chủ thư từ chối {}/{} thư.", ex.getFailedMessages().size(), list.size());
            return messages.stream().map(m -> !ex.getFailedMessages().containsKey(m)).toList();
        } catch (RuntimeException ex) {
            LOG.warn("Máy chủ thư từ chối: {}", ex.getClass().getSimpleName());
            return Collections.nCopies(list.size(), false);
        }
    }

    /** Người nhận → các dòng việc còn thiếu, cho những hạn có số ngày còn lại thỏa điều kiện. */
    public Map<String, List<String>> pending(IntPredicate daysLeft, boolean warnLate) {
        Map<String, List<String>> out = new TreeMap<>();
        var cohort = cohorts.hienTai();
        if (cohort.isEmpty()) return out;
        remind(cohort.get(), null, daysLeft, warnLate, out);
        // Đề tài của đợt trước chưa xong: nhắc theo mốc của chính đợt đó.
        List<DeTai> open = topics.chuaXongNgoaiDot(cohort.get().maDot);
        for (DotDoAn d : open.isEmpty() ? List.<DotDoAn>of() : cohorts.findAll()) {
            if (!d.maDot.equals(cohort.get().maDot)) remind(d, open, daysLeft, warnLate, out);
        }
        return out;
    }

    /** chuaXong = null: cả đợt hiện tại; ngược lại chỉ những đề tài này của đợt trước. */
    private void remind(DotDoAn d, List<DeTai> chuaXong, IntPredicate daysLeft, boolean warnLate, Map<String, List<String>> out) {
        BiConsumer<String, String> add = (who, what) -> {
            if (who != null) out.computeIfAbsent(who, k -> new ArrayList<>()).add(what);
        };
        List<NhomSv> nhom = groups.findByMaDotOrderByMaNhomDesc(d.maDot);
        Map<Long, NhomSv> byId = new HashMap<>();
        nhom.forEach(g -> byId.put(g.maNhom, g));
        List<DeTai> list = (chuaXong == null ? topics.findAll() : chuaXong).stream().filter(t -> byId.containsKey(t.maNhom)).toList();
        if (chuaXong != null && list.isEmpty()) return;
        Set<Long> withTopic = new HashSet<>();
        list.forEach(t -> withTopic.add(t.maNhom));
        List<ThanhVienNhom> tv = members.findByMaDot(d.maDot);
        Set<String> grouped = new HashSet<>();
        tv.forEach(m -> grouped.add(m.maSv));
        Set<Long> submitted1 = new HashSet<>(), submitted2 = new HashSet<>();
        submissions.findAll().forEach(s -> {
            if ("BC1".equals(s.mocTienDo)) submitted1.add(s.maDeTai);
            if ("BC2".equals(s.mocTienDo)) submitted2.add(s.maDeTai);
        });

        if (chuaXong == null) due(d.hanDangKyNhom, daysLeft).ifPresent(h -> {
            long left = users.findByDkMaDotAndDkTrangThai(d.maDot, "DA_DUYET").stream().filter(u -> !grouped.contains(u.maNd)).count();
            if (left > 0) userRoles.findByMaVaiTro("GVU").forEach(r -> add.accept(r.maNd, "Lập nhóm cho " + left + " sinh viên chưa có nhóm – hạn " + h));
        });
        if (chuaXong == null) due(d.hanNopDeCuong, daysLeft).ifPresent(h -> tv.stream().filter(m -> !withTopic.contains(m.maNhom))
                .forEach(m -> add.accept(m.maSv, "Đăng ký đề tài, nộp đề cương – hạn " + h)));
        for (DeTai t : list) {
            List<String> team = members.findByMaNhom(t.maNhom).stream().map(m -> m.maSv).toList();
            int rank = TopicRules.rank(t);
            BiConsumer<Optional<String>, String> teamTask = (h, what) -> h.ifPresent(x -> team.forEach(sv -> add.accept(sv, what + " – hạn " + x)));
            if (rank == 2 && !submitted1.contains(t.maDeTai)) teamTask.accept(due(d.hanNopBc1, daysLeft), "Nộp báo cáo giữa kỳ (BC1)");
            if (rank == 3 && !submitted2.contains(t.maDeTai)) teamTask.accept(due(d.hanNopBc2, daysLeft), "Nộp báo cáo chuyên môn (BC2)");
            if (rank == 4 && dossiers.findByMaDeTai(t.maDeTai).isEmpty()) teamTask.accept(due(d.hanNopHoSoBv, daysLeft), "Nộp hồ sơ bảo vệ");
            // từng bạn đã đạt mà chưa nộp; bạn đã nộp hoặc còn chờ bảo vệ thì không nhắc
            if ("DA_BAO_VE_CHO_SUA".equals(t.trangThaiDeTai)) due(d.hanChinhSuaBm11, daysLeft).ifPresent(h -> scores.findByMaDeTai(t.maDeTai).stream()
                    .filter(x -> "DAT".equals(x.ketQuaBaoVe) && x.xacNhanChinhSua == null).forEach(x -> add.accept(x.maSv, "Nộp bản chỉnh sửa và giấy xác nhận chỉnh sửa – hạn " + h)));
            if (rank >= 4 && rank <= 5 && !"KHONG_DU_DK".equals(t.trangThaiDeTai)) {
                due(d.hanBaoVe, daysLeft).ifPresent(h -> {
                    if (t.maGvpb != null && reviews.findByMaDeTaiAndLoaiPhieu(t.maDeTai, "BM08_GVPB").isEmpty()) {
                        add.accept(t.maGvpb, "Phiếu nhận xét phản biện cho đề tài \"" + t.tenDeTai + "\" – hạn bảo vệ " + h);
                    }
                    if (reviews.findByMaDeTaiAndLoaiPhieu(t.maDeTai, "BM07_GVHD").isEmpty()) {
                        add.accept(byId.get(t.maNhom).maGvhd, "Phiếu nhận xét hướng dẫn cho đề tài \"" + t.tenDeTai + "\" – hạn bảo vệ " + h);
                    }
                });
            }
        }
        // Lịch hội đồng đã công bố: báo cho nhóm được xếp và thành viên hội đồng.
        DateTimeFormatter time = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");
        for (HoiDong h : councils.findByMaDotOrderByMaHdDesc(d.maDot)) {
            if (!List.of("DA_CONG_BO", "DA_NHAP_BIEN_BAN").contains(h.trangThai)
                    || h.caHop.isBefore(LocalDateTime.now())
                    || !daysLeft.test((int) ChronoUnit.DAYS.between(LocalDate.now(), h.caHop.toLocalDate()))) continue;
            if (chuaXong != null && slots.findByMaHd(h.maHd).stream().noneMatch(p -> list.stream().anyMatch(t -> t.maDeTai.equals(p.maDeTai)))) continue;
            if (slots.findByMaHd(h.maHd).isEmpty()) continue;
            String when = h.caHop.format(time) + (h.phongHoc == null ? "" : ", phòng " + h.phongHoc);
            String label = "BAO_VE".equals(h.loaiHd) ? "Lịch bảo vệ" : "Lịch báo cáo " + h.loaiHd;
            for (PhanBoDeTai p : slots.findByMaHd(h.maHd)) {
                topics.findById(p.maDeTai).ifPresent(t -> members.findByMaNhom(t.maNhom).forEach(m -> add.accept(m.maSv, label + ": " + when)));
            }
            seats.findByMaHd(h.maHd).forEach(s -> add.accept(s.maGv, label + " (" + h.tenHd + "): " + when));
        }
        if (warnLate) lagging(d, list, byId, add);
    }

    /** Cảnh báo chậm tiến độ (FR-09.4): đang thực hiện mà quá 14 ngày không nộp bài thì nhắc nhóm và GVHD đôn đốc. */
    private void lagging(DotDoAn d, List<DeTai> list, Map<Long, NhomSv> byId, BiConsumer<String, String> add) {
        LocalDate start = d.hanNopDeCuong != null ? d.hanNopDeCuong : d.ngayBatDau.plusDays(28);
        LocalDate limit = LocalDate.now().minusDays(LATE_DAYS);
        if (!start.isBefore(limit)) return;
        Set<Long> recent = new HashSet<>();
        submissions.findAll().stream().filter(s -> !s.ngayNop.toLocalDate().isBefore(limit)).forEach(s -> recent.add(s.maDeTai));
        for (DeTai t : list) {
            int rank = TopicRules.rank(t);
            if (rank < 2 || rank > 3 || recent.contains(t.maDeTai)) continue;
            String what = "Chậm tiến độ: đề tài \"" + t.tenDeTai + "\" đã hơn " + LATE_DAYS + " ngày không nộp bài";
            members.findByMaNhom(t.maNhom).forEach(m -> add.accept(m.maSv, what));
            add.accept(byId.get(t.maNhom).maGvhd, what + ", thầy/cô vui lòng đôn đốc");
        }
    }

    private static Optional<String> due(LocalDate deadline, IntPredicate daysLeft) {
        if (deadline == null || !daysLeft.test((int) ChronoUnit.DAYS.between(LocalDate.now(), deadline))) return Optional.empty();
        return Optional.of(deadline.format(DAY));
    }

    public record Recipient(String ma_nd, String ho_ten, String email, List<String> viec, boolean da_gui) {}

    public record Result(int total, int sent, List<Recipient> items) {}

    public List<Recipient> previewUpcoming() {
        return pending(n -> n <= WINDOW, true).entrySet().stream().map(e -> {
            NguoiDung u = users.findById(e.getKey()).orElse(null);
            return new Recipient(e.getKey(), u != null ? u.hoTen : e.getKey(), u != null ? u.email : null, e.getValue(), false);
        }).toList();
    }

    public Result send(Map<String, List<String>> tasks) {
        List<Recipient> items = new ArrayList<>();
        List<NguoiDung> nhan = new ArrayList<>();
        for (var e : tasks.entrySet()) {
            NguoiDung u = users.findById(e.getKey()).orElse(null);
            if (u == null || u.email == null || Boolean.TRUE.equals(u.trangThaiKhoa)) {
                items.add(new Recipient(e.getKey(), u != null ? u.hoTen : e.getKey(), u != null ? u.email : null, e.getValue(), false));
            } else {
                nhan.add(u);
            }
        }
        List<Boolean> ok = sendMails(nhan.stream().map(u -> new Thu(u.email, "[FITHOU] Nhắc hạn đồ án, khóa luận tốt nghiệp",
                "Chào " + u.hoTen + ",\n\nBạn còn các việc sau:\n- " + String.join("\n- ", tasks.get(u.maNd))
                        + "\n\nVui lòng đăng nhập hệ thống để thực hiện. Đây là thư tự động, không cần trả lời.")).toList());
        for (int i = 0; i < nhan.size(); i++) {
            NguoiDung u = nhan.get(i);
            if (mail != null && !ok.get(i)) LOG.warn("Không gửi được thư nhắc hạn tới tài khoản {}.", u.maNd);
            items.add(new Recipient(u.maNd, u.hoTen, u.email, tasks.get(u.maNd), ok.get(i)));
        }
        return new Result(tasks.size(), (int) ok.stream().filter(x -> x).count(), items);
    }

    public Result sendUpcoming() { return send(pending(n -> n <= WINDOW, true)); }

    /** Tự gửi mỗi sáng, chỉ vào lúc còn 3 ngày và còn 1 ngày để không nhắc lặp. */
    @Scheduled(cron = "${app.smtp.cron:0 0 7 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void daily() {
        if (mail == null) return;
        // Cảnh báo chậm chỉ gửi thứ Hai để không lặp mỗi ngày.
        var r = send(pending(n -> n == WINDOW || n == 1, LocalDate.now().getDayOfWeek() == java.time.DayOfWeek.MONDAY));
        LOG.info("Nhắc hạn: {} người cần nhắc, đã gửi {} thư.", r.total(), r.sent());
    }
}
