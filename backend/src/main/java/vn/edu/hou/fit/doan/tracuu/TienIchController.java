package vn.edu.hou.fit.doan.tracuu;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hou.fit.doan.common.ApiException;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "10. Thông báo và Excel")
@RestController
@RequestMapping("/api")
public class TienIchController {
    private final ThongBaoService notices;

    public TienIchController(ThongBaoService notices) { this.notices = notices; }

    @Operation(summary = "30 thông báo sự kiện gần nhất liên quan đến người đăng nhập")
    @GetMapping("/notifications")
    public Res notifications() { return Res.data(notices.list()); }

    @Operation(summary = "Ghi các dòng đang xem ra tệp .xlsx")
    @PostMapping("/xlsx")
    public ResponseEntity<byte[]> write(@RequestBody Map<String, Object> body) {
        Object rawRows = body.get("rows");
        if (!(rawRows instanceof List<?> list) || list.size() > 5000) {
            throw ApiException.sai("Bảng cần xuất không hợp lệ hoặc quá lớn.");
        }
        List<List<String>> rows = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof List<?> row) || row.size() > 100) {
                throw ApiException.sai("Bảng cần xuất không hợp lệ hoặc quá lớn.");
            }
            List<String> cells = new ArrayList<>(row.size());
            for (Object c : row) cells.add(c == null ? "" : String.valueOf(c));
            rows.add(cells);
        }
        String title = body.get("title") instanceof String s ? s : null;
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(Xlsx.write(rows, title));
    }

    @Operation(summary = "Đọc trang đầu của tệp .xlsx thành các dòng")
    @PostMapping(value = "/xlsx/read", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Res read(@RequestParam("file") MultipartFile file) throws IOException {
        return Res.data(Xlsx.read(file.getInputStream()));
    }
}
