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
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chỉ chấp nhận định dạng tệp .pdf, .doc, .docx hoặc .zip.
        //  - Kích thước tệp vượt quá giới hạn cho phép.
        //  - Nội dung tệp không khớp với định dạng 
        //  - . Vui lòng kiểm tra lại tệp.
        throw new UnsupportedOperationException("TODO: save");
    }

    /** Cán bộ, giảng viên được tải; sinh viên chỉ tải tệp do mình hoặc bạn cùng nhóm nộp. */
    public ResponseEntity<Resource> load(String name) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Bạn không có quyền tải tệp này.
        //  - Không tìm thấy tệp trên máy chủ.
        throw new UnsupportedOperationException("TODO: load");
    }
}
