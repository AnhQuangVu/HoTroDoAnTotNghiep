package vn.edu.hou.fit.doan.thuchien;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api/topics/{id}")
public class ThucHienController {
    private final ThucHienService s;

    public ThucHienController(ThucHienService s) { this.s = s; }

    @PostMapping("/progress")
    public Res progress(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitProgress(id, new Body(in)); }

    @PostMapping("/gate")
    public Res gate(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.review(id, new Body(in)); }

    @PostMapping("/gvu-bc")
    public Res sign(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.gvuSignBc(id, new Body(in)); }
}
