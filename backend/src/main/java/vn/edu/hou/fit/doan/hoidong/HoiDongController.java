package vn.edu.hou.fit.doan.hoidong;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "6. Hội đồng (QT-07, QT-14)")
@RestController
@RequestMapping("/api/councils")
public class HoiDongController {
    private final HoiDongService s;

    public HoiDongController(HoiDongService s) { this.s = s; }

    @Operation(summary = "Lập hội đồng")
    @PostMapping
    public Res create(@RequestBody Map<String, Object> in) { return s.create(new Body(in)); }

    @Operation(summary = "Phê duyệt hội đồng")
    @PostMapping("/{id}/decide")
    public Res decide(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decide(id, new Body(in)); }

    @Operation(summary = "Thay đổi thành viên hội đồng")
    @PostMapping("/{id}/members")
    public Res members(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.changeMembers(id, new Body(in)); }

    @Operation(summary = "Xếp phòng và lịch")
    @PostMapping("/{id}/room")
    public Res room(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignRoom(id, new Body(in)); }

    @Operation(summary = "Công bố lịch hội đồng")
    @PostMapping("/{id}/publish")
    public Res publish(@PathVariable long id) { return s.publish(id); }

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
    public Res verify(@PathVariable long id, @PathVariable long topic) { return s.verifyMinutes(id, topic); }

    @Operation(summary = "Hoãn bảo vệ đề tài")
    @PostMapping("/{id}/topics/{topic}/postpone")
    public Res postpone(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.postpone(id, topic, new Body(in));
    }
}
