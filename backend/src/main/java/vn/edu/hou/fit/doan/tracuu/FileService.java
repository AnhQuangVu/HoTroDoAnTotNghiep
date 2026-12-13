package vn.edu.hou.fit.doan.tracuu;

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
import vn.edu.hou.fit.doan.domain.ThanhVienNhomRepo;

/** Lưu tệp nộp trên đĩa máy chủ (thư mục app.upload-dir). Bản dùng MinIO chưa cài đặt. */
@Service
public class FileService {
    private final Path dir;
    private final ThanhVienNhomRepo members;
    private final Me me;

    public FileService(@Value("${app.upload-dir:uploads}") String dir, ThanhVienNhomRepo members, Me me) {
        this.dir = Path.of(dir).toAbsolutePath();
        this.members = members;
        this.me = me;
    }

    private static String owner(String id) { return id.replaceAll("[^A-Za-z0-9]", ""); }

    public Map<String, Object> save(MultipartFile file) {
        String original = Optional.ofNullable(file.getOriginalFilename()).orElse("tailieu");
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase();
        if (!List.of("pdf", "docx", "doc", "pptx", "zip").contains(ext)) {
            throw ApiException.sai("Chỉ chấp nhận định dạng tệp .pdf, .doc, .docx, .pptx hoặc .zip.");
        }
        if (file.getSize() > (ext.equals("zip") ? 200L : 50L) * 1024 * 1024) throw ApiException.sai("Kích thước tệp vượt quá giới hạn cho phép.");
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
            boolean valid = switch (ext) { case "pdf" -> pdf; case "doc" -> ole || zip; default -> zip; };
            if (!valid) throw ApiException.sai("Nội dung tệp không khớp với định dạng " + ext + ". Vui lòng kiểm tra lại tệp.");
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được tệp", e);
        }
        return Map.of("url", "/api/files/" + name, "originalName", original, "size", file.getSize());
    }

    /** Cán bộ, giảng viên được tải; sinh viên chỉ tải tệp do mình hoặc bạn cùng nhóm nộp. */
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
        Path path = dir.resolve(name);
        if (!Files.isRegularFile(path)) throw ApiException.khongThay("Không tìm thấy tệp trên máy chủ.");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(new FileSystemResource(path));
    }
}
