package vn.edu.hou.fit.doan.xetbaove;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

/** Ghi nhận điều kiện bảo vệ của sinh viên (4.4). */
@Tag(name = "4. Quản lý xét bảo vệ")
@RestController
@RequestMapping("/api")
public class DieuKienBaoVeController {
    private final XetBaoVeService s;

    public DieuKienBaoVeController(XetBaoVeService s) { this.s = s; }

    @Operation(summary = "Giáo vụ ghi nhận sức khỏe, kỷ luật, học phí")
    @PostMapping("/students/{sv}/conditions")
    public Res conditions(@PathVariable String sv, @RequestBody Map<String, Object> in) { return s.updateConditions(sv, new Body(in)); }
}
