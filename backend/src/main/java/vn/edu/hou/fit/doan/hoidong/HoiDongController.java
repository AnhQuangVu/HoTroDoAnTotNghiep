package vn.edu.hou.fit.doan.hoidong;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api/councils")
public class HoiDongController {
    private final HoiDongService s;

    public HoiDongController(HoiDongService s) { this.s = s; }

    @PostMapping
    public Res create(@RequestBody Map<String, Object> in) { return s.create(new Body(in)); }

    @PostMapping("/{id}/decide")
    public Res decide(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decide(id, new Body(in)); }

    @PostMapping("/{id}/room")
    public Res room(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignRoom(id, new Body(in)); }

    @PostMapping("/{id}/topics/{topic}/scores")
    public Res scores(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.submitScores(id, topic, new Body(in));
    }

    @PostMapping("/{id}/topics/{topic}/verify-hardcopy")
    public Res verify(@PathVariable long id, @PathVariable long topic) { return s.verifyMinutes(id, topic); }

    @PostMapping("/{id}/topics/{topic}/postpone")
    public Res postpone(@PathVariable long id, @PathVariable long topic, @RequestBody Map<String, Object> in) {
        return s.postpone(id, topic, new Body(in));
    }
}
