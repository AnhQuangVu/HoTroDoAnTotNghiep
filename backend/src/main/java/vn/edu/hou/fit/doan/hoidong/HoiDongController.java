package vn.edu.hou.fit.doan.hoidong;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "5. Quản lý hội đồng")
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

    @Operation(summary = "Sinh viên nộp đơn xin hoãn bảo vệ")
    @PostMapping("/{id}/topics/{topic}/postpone-request")
    public Res requestPostpone(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.requestPostpone(id, topic, new Body(in));
    }

    @Operation(summary = "Duyệt đơn xin hoãn bảo vệ")
    @PostMapping("/postpone-requests/{id}/decide")
    public Res decidePostpone(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decidePostpone(id, new Body(in)); }

    @Operation(summary = "Hoãn bảo vệ đề tài")
    @PostMapping("/{id}/topics/{topic}/postpone")
    public Res postpone(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.postpone(id, topic, new Body(in));
    }
}
