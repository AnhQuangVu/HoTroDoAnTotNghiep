package vn.edu.hou.fit.doan.tracuu;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Me;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "7. Hỗ trợ tra cứu")
@RestController
@RequestMapping("/api/admin/reminders")
public class ReminderController {
    private final ReminderService s;
    private final Me me;

    public ReminderController(ReminderService s, Me me) {
        this.s = s;
        this.me = me;
    }

    @Operation(summary = "Xem danh sách người sắp đến hạn hoặc trễ hạn")
    @GetMapping
    public Res preview() {
        me.require("ADMIN", "GVU");
        var list = s.previewUpcoming();
        return Res.data(Map.of("can_nhac", list.size(), "smtp", s.configured(), "danh_sach", list));
    }

    @Operation(summary = "Gửi email nhắc các hạn sắp tới hoặc đã trễ")
    @PostMapping
    public Res send() {
        me.require("ADMIN", "GVU");
        var r = s.sendUpcoming();
        String message = !s.configured() ? "Chưa cấu hình máy chủ thư (SMTP): có " + r.total() + " người cần nhắc nhưng chưa gửi được."
                : "Có " + r.total() + " người cần nhắc, đã gửi " + r.sent() + " thư.";
        return Res.ok(Map.of("can_nhac", r.total(), "da_gui", r.sent(), "smtp", s.configured(), "danh_sach", r.items()), message);
    }
}
