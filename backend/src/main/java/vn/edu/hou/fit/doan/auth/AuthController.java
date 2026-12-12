package vn.edu.hou.fit.doan.auth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) { this.service = service; }

    @PostMapping("/login")
    public Res login(@RequestBody Map<String, Object> in) { return service.login(new Body(in)); }

    @PostMapping("/refresh")
    public Res refresh(@RequestBody Map<String, Object> in) { return service.refresh(new Body(in)); }

    @PostMapping("/switch-role")
    public Res switchRole(@RequestBody Map<String, Object> in) { return service.switchRole(new Body(in)); }

    @PostMapping("/logout")
    public Res logout() { return service.logout(); }

    @GetMapping("/me")
    public Res me() { return service.info(); }

    @PostMapping("/change-password")
    public Res changePassword(@RequestBody Map<String, Object> in) { return service.changePassword(new Body(in)); }
}
