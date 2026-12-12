package vn.edu.hou.fit.doan.dangky;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api")
public class DangKyController {
    private final DangKyService s;

    public DangKyController(DangKyService s) { this.s = s; }

    @PostMapping("/bm01")
    public Res bm01(@RequestBody Map<String, Object> in) { return s.submitBm01(new Body(in)); }

    @PostMapping("/bm01/{id}/decide")
    public Res decideBm01(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideBm01(id, new Body(in)); }

    @PostMapping("/groups")
    public Res group(@RequestBody Map<String, Object> in) { return s.createGroup(new Body(in)); }

    @PostMapping("/quota")
    public Res quota(@RequestBody Map<String, Object> in) { return s.updateQuota(new Body(in)); }

    @PostMapping("/groups/{id}/assign-gvhd")
    public Res gvhd(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignGvhd(id, new Body(in)); }

    @PostMapping("/groups/{id}/remove-member")
    public Res remove(@PathVariable long id, @RequestBody(required = false) Map<String, Object> in) { return s.removeMember(id, new Body(in)); }

    @PostMapping("/topics/check-similarity")
    public Res similarity(@RequestBody Map<String, Object> in) { return s.checkSimilarity(new Body(in)); }

    @PostMapping("/topics")
    public Res register(@RequestBody Map<String, Object> in) { return s.registerTopic(new Body(in)); }

    @PostMapping("/topics/{id}/approve-outline")
    public Res approve(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.approveOutline(id, new Body(in)); }

    @PostMapping("/topics/{id}/resubmit-outline")
    public Res resubmit(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.resubmitOutline(id, new Body(in)); }

    @PostMapping("/topics/{id}/rename")
    public Res rename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.requestRename(id, new Body(in)); }

    @PostMapping("/renames/{id}/decide")
    public Res decideRename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideRename(id, new Body(in)); }
}
