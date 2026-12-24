package vn.edu.hou.fit.doan.diem;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "6. Quản lý điểm")
@RestController
@RequestMapping("/api/councils")
public class ChamDiemController {
    private final ChamDiemService s;

    public ChamDiemController(ChamDiemService s) { this.s = s; }

    @Operation(summary = "Nhập phiếu chấm hội đồng")
    @PostMapping("/{id}/topics/{topic}/scores")
    public Res scores(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.submitScores(id, topic, new Body(in));
    }

    @Operation(summary = "Chủ tịch, Ủy viên ghi phiếu chấm cá nhân")
    @PostMapping("/{id}/topics/{topic}/my-score")
    public Res myScore(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.myScores(id, topic, new Body(in));
    }

    @Operation(summary = "Chủ tịch ký chốt biên bản")
    @PostMapping("/{id}/topics/{topic}/chair-sign")
    public Res chairSign(@PathVariable long id, @PathVariable long topic) { return s.chairSign(id, topic); }

    @Operation(summary = "Đối chiếu bản cứng")
    @PostMapping("/{id}/topics/{topic}/verify-hardcopy")
    public Res verify(@PathVariable long id, @PathVariable long topic, @RequestBody(required = false) Map<String, Object> in) {
        return s.verifyMinutes(id, topic, new Body(in));
    }
}
