package vn.edu.hou.fit.doan.xetbaove;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api/topics/{id}")
public class XetBaoVeController {
    private final XetBaoVeService s;

    public XetBaoVeController(XetBaoVeService s) { this.s = s; }

    @PostMapping("/register-defense")
    public Res register(@PathVariable long id) { return s.register(id); }

    @PostMapping("/defense-permit")
    public Res permit(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.permit(id, new Body(in)); }

    @PostMapping("/bm09")
    public Res bm09(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitBm09(id, new Body(in)); }

    @PostMapping("/bm09/verify")
    public Res verify(@PathVariable long id) { return s.verifyBm09(id); }

    @PostMapping("/gvpb")
    public Res gvpb(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignGvpb(id, new Body(in)); }

    @PostMapping("/reviews")
    public Res review(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.saveReview(id, new Body(in)); }
}
