package vn.edu.hou.fit.doan.tracuu;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "7. Hỗ trợ tra cứu")
@RestController
@RequestMapping("/api")
public class TraCuuController {
    private final StateService state;
    private final ThongBaoService notices;

    public TraCuuController(StateService state, ThongBaoService notices) {
        this.state = state;
        this.notices = notices;
    }

    @Operation(summary = "Dữ liệu theo vai trò")
    @GetMapping("/state")
    public Res state() { return Res.data(state.state()); }

    @Operation(summary = "Kho đề tài đã hoàn thành")
    @GetMapping("/archive")
    public Res archive() { return Res.data(state.archive()); }

    @Operation(summary = "Nhật ký hệ thống cũ hơn mốc đã xem")
    @GetMapping("/admin/logs")
    public Res logs(@RequestParam long truoc) { return Res.data(state.olderLogs(truoc)); }

    @Operation(summary = "Bảng điểm đã khóa sổ của một đợt")
    @GetMapping("/grades")
    public Res grades(@RequestParam("ma_dot") String maDot) { return Res.data(state.lockedGrades(maDot)); }

    @Operation(summary = "Danh sách đợt đồ án")
    @GetMapping("/cohorts")
    public Res cohorts() { return Res.data(state.cohortList()); }

    @Operation(summary = "30 thông báo sự kiện gần nhất liên quan đến người đăng nhập")
    @GetMapping("/notifications")
    public Res notifications() { return Res.data(notices.list()); }
}
