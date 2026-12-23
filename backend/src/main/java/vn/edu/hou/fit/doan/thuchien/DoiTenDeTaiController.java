package vn.edu.hou.fit.doan.thuchien;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

/** Đổi tên đề tài (3.3–3.5). */
@Tag(name = "3. Quản lý thực hiện đề tài")
@RestController
@RequestMapping("/api")
public class DoiTenDeTaiController {
    private final DoiTenDeTaiService s;

    public DoiTenDeTaiController(DoiTenDeTaiService s) { this.s = s; }

    @Operation(summary = "Đề nghị đổi tên đề tài")
    @PostMapping("/topics/{id}/rename")
    public Res rename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.requestRename(id, new Body(in)); }

    @Operation(summary = "Duyệt đổi tên đề tài")
    @PostMapping("/renames/{id}/decide")
    public Res decideRename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideRename(id, new Body(in)); }
}
