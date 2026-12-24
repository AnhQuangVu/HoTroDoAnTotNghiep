package vn.edu.hou.fit.doan.xetbaove;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "4. Quản lý xét bảo vệ")
@RestController
@RequestMapping("/api/topics/{id}")
public class XetBaoVeController {
    private final XetBaoVeService s;

    public XetBaoVeController(XetBaoVeService s) { this.s = s; }

    @Operation(summary = "Đăng ký bảo vệ")
    @PostMapping("/register-defense")
    public Res register(@PathVariable long id) { return s.register(id); }

    @Operation(summary = "Duyệt đơn đăng ký bảo vệ")
    @PostMapping("/defense-permit")
    public Res permit(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.permit(id, new Body(in)); }

    @Operation(summary = "Nộp hồ sơ bảo vệ BM-09")
    @PostMapping("/bm09")
    public Res bm09(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.submitBm09(id, new Body(in)); }

    @Operation(summary = "Kiểm tra hồ sơ BM-09")
    @PostMapping("/bm09/verify")
    public Res verify(@PathVariable long id, @RequestBody(required = false) Map<String, Object> in) { return s.verifyBm09(id, new Body(in)); }

    @Operation(summary = "Kết luận không đủ điều kiện bảo vệ")
    @PostMapping("/ineligible")
    public Res ineligible(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.concludeIneligible(id, new Body(in)); }

    @Operation(summary = "Phân công giảng viên phản biện")
    @PostMapping("/gvpb")
    public Res gvpb(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignGvpb(id, new Body(in)); }

    @Operation(summary = "Giảng viên phản biện góp ý cần sửa")
    @PostMapping("/pb-feedback")
    public Res feedback(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.reviewerFeedback(id, new Body(in)); }

    @Operation(summary = "Sinh viên trả lời góp ý, nộp bản sửa")
    @PostMapping("/pb-response")
    public Res response(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.reviewerResponse(id, new Body(in)); }

    @Operation(summary = "Nhận xét BM-07, BM-08")
    @PostMapping("/reviews")
    public Res review(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.saveReview(id, new Body(in)); }
}
