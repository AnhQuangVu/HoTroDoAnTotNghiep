package vn.edu.hou.fit.doan.thuchien;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "3. Quản lý thực hiện đề tài")
@RestController
@RequestMapping("/api/topics/{id}")
public class ThucHienController {
    private final ThucHienService s;

    public ThucHienController(ThucHienService s) { this.s = s; }

    @Operation(summary = "Nộp nhật ký tiến độ (BM-04) và báo cáo BC1, BC2")
    @PostMapping("/progress")
    public Res progress(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitProgress(id, new Body(in)); }

    @Operation(summary = "Giảng viên hướng dẫn xác nhận điều kiện")
    @PostMapping("/gate")
    public Res gate(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.review(id, new Body(in)); }

    @Operation(summary = "Tiếp nhận đăng ký báo cáo")
    @PostMapping("/gvu-bc")
    public Res sign(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.gvuSignBc(id, new Body(in)); }

    @io.swagger.v3.oas.annotations.Operation(summary = "Ghi sổ theo dõi đề tài (FR-04.4)")
    @org.springframework.web.bind.annotation.PostMapping("/logbook")
    public vn.edu.hou.fit.doan.common.Res logbook(@org.springframework.web.bind.annotation.PathVariable long id,
                                                  @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, Object> in) {
        return s.logbook(id, new vn.edu.hou.fit.doan.common.Body(in));
    }
}
