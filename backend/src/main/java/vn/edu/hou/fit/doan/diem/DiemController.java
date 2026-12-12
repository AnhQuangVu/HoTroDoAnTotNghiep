package vn.edu.hou.fit.doan.diem;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api")
public class DiemController {
    private final DiemService s;

    public DiemController(DiemService s) { this.s = s; }

    @PostMapping("/topics/{id}/bm11")
    public Res bm11(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitBm11(id, new Body(in)); }

    @PostMapping("/bm11/{id}/sign")
    public Res sign(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.sign(id, new Body(in)); }

    @PostMapping("/topics/{id}/lock-grades")
    public Res lock(@PathVariable long id) { return s.lock(id); }
}
