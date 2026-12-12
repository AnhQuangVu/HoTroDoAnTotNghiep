package vn.edu.hou.fit.doan.quantri;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "2. Quản trị hệ thống")
@RestController
@RequestMapping("/api/admin")
public class QuanTriController {
    private final QuanTriService s;

    public QuanTriController(QuanTriService s) { this.s = s; }

    @Operation(summary = "Tạo tài khoản")
    @PostMapping("/users")
    public Res create(@RequestBody Map<String, Object> in) { return s.createUser(new Body(in)); }

    @Operation(summary = "Nhập danh sách tài khoản")
    @PostMapping("/users-import")
    public Res importUsers(@RequestBody Map<String, Object> in) { return s.importUsers(new Body(in)); }

    @Operation(summary = "Phân vai trò")
    @PostMapping("/users/{id}/roles")
    public Res roles(@PathVariable String id, @RequestBody Map<String, Object> in) { return s.updateRoles(id, new Body(in)); }

    @Operation(summary = "Khóa hoặc mở khóa tài khoản")
    @PostMapping("/users/{id}/toggle-lock")
    public Res lock(@PathVariable String id) { return s.toggleLock(id); }

    @Operation(summary = "Cập nhật tài khoản")
    @PostMapping("/users/{id}/update")
    public Res update(@PathVariable String id, @RequestBody Map<String, Object> in) { return s.updateUser(id, new Body(in)); }

    @Operation(summary = "Đặt lại mật khẩu")
    @PostMapping("/users/{id}/reset-password")
    public Res reset(@PathVariable String id, @RequestBody(required = false) Map<String, Object> in) {
        return s.resetPassword(id, new Body(in));
    }

    @Operation(summary = "Cập nhật đợt đồ án")
    @PostMapping("/cohort")
    public Res cohort(@RequestBody Map<String, Object> in) { return s.updateCohort(new Body(in)); }

    @Operation(summary = "Mở đợt đồ án mới")
    @PostMapping("/cohorts")
    public Res newCohort(@RequestBody Map<String, Object> in) { return s.createCohort(new Body(in)); }
}
