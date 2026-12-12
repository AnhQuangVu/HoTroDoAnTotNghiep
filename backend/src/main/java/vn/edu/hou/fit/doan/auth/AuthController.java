package vn.edu.hou.fit.doan.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "1. Đăng nhập và phiên làm việc")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) { this.service = service; }

    @Operation(summary = "Đăng nhập")
    @PostMapping("/login")
    public Res login(@RequestBody Map<String, Object> in) { return service.login(new Body(in)); }

    @Operation(summary = "Làm mới token")
    @PostMapping("/refresh")
    public Res refresh(@RequestBody Map<String, Object> in) { return service.refresh(new Body(in)); }

    @Operation(summary = "Chuyển vai trò")
    @PostMapping("/switch-role")
    public Res switchRole(@RequestBody Map<String, Object> in) { return service.switchRole(new Body(in)); }

    @Operation(summary = "Đăng xuất")
    @PostMapping("/logout")
    public Res logout() { return service.logout(); }

    @Operation(summary = "Thông tin người đang đăng nhập")
    @GetMapping("/me")
    public Res me() { return service.info(); }

    @Operation(summary = "Đổi mật khẩu")
    @PostMapping("/change-password")
    public Res changePassword(@RequestBody Map<String, Object> in) { return service.changePassword(new Body(in)); }
}
