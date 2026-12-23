package vn.edu.hou.fit.doan.common.tep;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hou.fit.doan.common.ApiException;
import vn.edu.hou.fit.doan.common.Me;
import vn.edu.hou.fit.doan.common.TopicRules;
import vn.edu.hou.fit.doan.domain.*;

/** Lưu tệp nộp trên đĩa máy chủ (thư mục app.upload-dir). Bản dùng MinIO chưa cài đặt. */
@Service
public class FileService {
    private final Path dir;
    private final ThanhVienNhomRepo members;
    private final Me me;
    private final DotDoAnRepo cohorts;
    private final NhomSvRepo groups;
    private final DeTaiRepo topics;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final NguoiDungRepo users;
    private final TopicRules rules;

    public FileService(@Value("${app.upload-dir:uploads}") String dir, ThanhVienNhomRepo members, Me me, DotDoAnRepo cohorts,
                       NhomSvRepo groups, DeTaiRepo topics, PhanBoDeTaiRepo slots, ThanhVienHoiDongRepo seats,
                       NguoiDungRepo users, TopicRules rules) {
        this.dir = Path.of(dir).toAbsolutePath();
        this.members = members;
        this.me = me;
        this.cohorts = cohorts;
        this.groups = groups;
        this.topics = topics;
        this.slots = slots;
        this.seats = seats;
        this.users = users;
        this.rules = rules;
    }

    /** Giới hạn theo cấu hình của đợt hiện tại (FR-01.4), mặc định 50 MB và 200 MB cho mã nguồn. */
    private long limitMb(String ext) {
        String key = ext.equals("zip") ? "max_zip_mb" : "max_pdf_mb";
        Object v = cohorts.findFirstByOrderByNgayBatDauDesc().map(d -> d.cauHinhTrongSoJson.get(key)).orElse(null);
        return v instanceof Number n ? n.longValue() : ext.equals("zip") ? 200 : 50;
    }

    /** Sinh viên mà giảng viên đang hướng dẫn, phản biện hoặc chấm trong hội đồng. */
    private Set<String> studentsOfLecturer(String gv) {
        Set<Long> nhom = new HashSet<>();
        groups.findAll().stream().filter(g -> gv.equals(g.maGvhd)).forEach(g -> nhom.add(g.maNhom));
        for (DeTai t : topics.findAll()) {
            boolean seated = slots.findByMaDeTai(t.maDeTai).stream()
                    .anyMatch(p -> seats.findByMaHd(p.maHd).stream().anyMatch(s -> gv.equals(s.maGv)));
            if (gv.equals(t.maGvpb) || seated) nhom.add(t.maNhom);
        }
        Set<String> out = new HashSet<>();
        nhom.forEach(n -> members.findByMaNhom(n).forEach(m -> out.add(owner(m.maSv))));
        return out;
    }

    private boolean isStudentFile(String uploader) {
        return users.findAll().stream().anyMatch(u -> owner(u.maNd).equals(uploader) && rules.hasRole(u.maNd, "SV"));
    }

    private static String owner(String id) { return id.replaceAll("[^A-Za-z0-9]", ""); }

    public Map<String, Object> save(MultipartFile file) {
        String original = Optional.ofNullable(file.getOriginalFilename()).orElse("tailieu");
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase();
        if (!List.of("pdf", "docx", "doc", "pptx", "ppt", "zip").contains(ext)) {
            throw ApiException.sai("Chỉ chấp nhận định dạng tệp .pdf, .doc, .docx, .ppt, .pptx hoặc .zip.");
        }
        long max = limitMb(ext);
        if (file.getSize() > max * 1024 * 1024) throw ApiException.sai("Kích thước tệp vượt quá giới hạn " + max + " MB.");
        String base = original.substring(0, dot).replaceAll("[^a-zA-Z0-9_-]", "_");
        base = base.length() > 50 ? base.substring(0, 50) : base;
        String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "_" + owner(me.id()) + "_"
                + UUID.randomUUID().toString().substring(0, 8) + "_" + base + "." + ext;
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(4);
            boolean pdf = head.length == 4 && head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F';
            boolean zip = head.length == 4 && head[0] == 'P' && head[1] == 'K';
            boolean ole = head.length == 4 && head[0] == (byte) 0xD0 && head[1] == (byte) 0xCF;
            // Kiểm tra chữ ký thật của tệp để chặn tệp giả đuôi.
            boolean valid = switch (ext) { case "pdf" -> pdf; case "doc", "ppt" -> ole || zip; default -> zip; };
            if (!valid) throw ApiException.sai("Nội dung tệp không khớp với định dạng " + ext + ". Vui lòng kiểm tra lại tệp.");
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được tệp", e);
        }
        return Map.of("url", "/api/files/" + name, "originalName", original, "size", file.getSize());
    }

    /** Cán bộ Khoa được tải mọi tệp; giảng viên tải bài của sinh viên mình phụ trách; sinh viên chỉ tải tệp của nhóm mình. */
    public ResponseEntity<Resource> load(String name) {
        if (!name.matches("[a-zA-Z0-9._-]+") || name.contains("..")) throw ApiException.sai("Tên tệp không hợp lệ.");
        if (me.is("SV")) {
            Set<String> allowed = new HashSet<>(Set.of(me.id()));
            members.findByMaSv(me.id()).forEach(m -> members.findByMaNhom(m.maNhom).forEach(x -> allowed.add(x.maSv)));
            String[] parts = name.split("_");
            if (parts.length < 4 || allowed.stream().map(FileService::owner).noneMatch(parts[2]::equals)) {
                throw ApiException.cam("Bạn không có quyền tải tệp này.");
            }
        }
        if (me.is("GV")) {
            String[] parts = name.split("_");
            String uploader = parts.length < 4 ? "" : parts[2];
            if (!uploader.equals(owner(me.id())) && isStudentFile(uploader) && !studentsOfLecturer(me.id()).contains(uploader)) {
                throw ApiException.cam("Đề tài này không thuộc phần bạn phụ trách.");
            }
        }
        Path path = dir.resolve(name);
        if (!Files.isRegularFile(path)) throw ApiException.khongThay("Không tìm thấy tệp trên máy chủ.");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(new FileSystemResource(path));
    }
}
