package vn.edu.hou.fit.doan.diem;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "7. Điểm (QT-15, QT-16)")
@RestController
@RequestMapping("/api")
public class DiemController {
    private final DiemService s;

    public DiemController(DiemService s) { this.s = s; }

    @Operation(summary = "Nộp xác nhận chỉnh sửa BM-11")
    @PostMapping("/topics/{id}/bm11")
    public Res bm11(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitBm11(id, new Body(in)); }

    @Operation(summary = "Ký xác nhận BM-11")
    @PostMapping("/bm11/{id}/sign")
    public Res sign(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.sign(id, new Body(in)); }

    @Operation(summary = "Ban Chủ nhiệm Khoa ký duyệt bảng điểm")
    @PostMapping("/grades/sign")
    public Res signTable() { return s.signGradeTable(); }

    @Operation(summary = "Khóa sổ điểm")
    @PostMapping("/topics/{id}/lock-grades")
    public Res lock(@PathVariable long id) { return s.lock(id); }
}
