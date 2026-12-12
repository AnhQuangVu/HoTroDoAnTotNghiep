package vn.edu.hou.fit.doan.quantri;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api/admin")
public class QuanTriController {
    private final QuanTriService s;

    public QuanTriController(QuanTriService s) { this.s = s; }

    @PostMapping("/users")
    public Res create(@RequestBody Map<String, Object> in) { return s.createUser(new Body(in)); }

    @PostMapping("/users-import")
    public Res importUsers(@RequestBody Map<String, Object> in) { return s.importUsers(new Body(in)); }

    @PostMapping("/users/{id}/roles")
    public Res roles(@PathVariable String id, @RequestBody Map<String, Object> in) { return s.updateRoles(id, new Body(in)); }

    @PostMapping("/users/{id}/toggle-lock")
    public Res lock(@PathVariable String id) { return s.toggleLock(id); }

    @PostMapping("/users/{id}/update")
    public Res update(@PathVariable String id, @RequestBody Map<String, Object> in) { return s.updateUser(id, new Body(in)); }

    @PostMapping("/users/{id}/reset-password")
    public Res reset(@PathVariable String id, @RequestBody(required = false) Map<String, Object> in) {
        return s.resetPassword(id, new Body(in));
    }

    @PostMapping("/cohort")
    public Res cohort(@RequestBody Map<String, Object> in) { return s.updateCohort(new Body(in)); }

    @PostMapping("/cohorts")
    public Res newCohort(@RequestBody Map<String, Object> in) { return s.createCohort(new Body(in)); }
}
