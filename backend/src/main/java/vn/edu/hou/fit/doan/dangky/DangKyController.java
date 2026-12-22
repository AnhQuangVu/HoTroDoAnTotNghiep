package vn.edu.hou.fit.doan.dangky;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "3. Đăng ký đề tài (QT-01 đến QT-05)")
@RestController
@RequestMapping("/api")
public class DangKyController {
    private final DangKyService s;
    private final NhapDangKyService nhap;

    public DangKyController(DangKyService s, NhapDangKyService nhap) {
        this.s = s;
        this.nhap = nhap;
    }

    @Operation(summary = "Giáo vụ nhập danh sách đăng ký từ tệp Excel của form, tạo tài khoản sinh viên")
    @PostMapping("/course-registration/import")
    public Res importForm(@RequestBody Map<String, Object> in) { return nhap.importForm(new Body(in)); }

    @Operation(summary = "Giáo vụ gửi tài khoản cho sinh viên qua email")
    @PostMapping("/course-registration/send-accounts")
    public Res sendAccounts(@RequestBody(required = false) Map<String, Object> in) { return nhap.sendAccounts(new Body(in)); }

    @Operation(summary = "Nộp đơn đặc cách BM-01")
    @PostMapping("/bm01")
    public Res bm01(@RequestBody Map<String, Object> in) { return s.submitBm01(new Body(in)); }

    @Operation(summary = "Cho ý kiến đơn BM-01")
    @PostMapping("/bm01/{id}/decide")
    public Res decideBm01(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideBm01(id, new Body(in)); }

    @Operation(summary = "Giáo vụ lập nhóm hàng loạt theo mã nhóm khai trên form")
    @PostMapping("/groups/from-form")
    public Res groupsFromForm(@RequestBody Map<String, Object> in) { return s.createGroupsFromForm(new Body(in)); }

    @Operation(summary = "Giáo vụ đổi nhóm trưởng")
    @PostMapping("/groups/{id}/leader")
    public Res leader(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.changeLeader(id, new Body(in)); }

    @Operation(summary = "Giáo vụ lập nhóm sinh viên")
    @PostMapping("/groups")
    public Res group(@RequestBody Map<String, Object> in) { return s.createGroup(new Body(in)); }

    @Operation(summary = "Cập nhật định mức hướng dẫn")
    @PostMapping("/quota")
    public Res quota(@RequestBody Map<String, Object> in) { return s.updateQuota(new Body(in)); }

    @Operation(summary = "Phân công giảng viên hướng dẫn")
    @PostMapping("/groups/{id}/assign-gvhd")
    public Res gvhd(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.assignGvhd(id, new Body(in)); }

    @Operation(summary = "Duyệt phân công giảng viên hướng dẫn")
    @PostMapping("/groups/{id}/decide-gvhd")
    public Res decideGvhd(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideGvhd(id, new Body(in)); }

    @Operation(summary = "Xóa thành viên khỏi nhóm")
    @PostMapping("/groups/{id}/remove-member")
    public Res remove(@PathVariable long id, @RequestBody(required = false) Map<String, Object> in) { return s.removeMember(id, new Body(in)); }

    @Operation(summary = "Thêm thành viên vào nhóm")
    @PostMapping("/groups/{id}/add-member")
    public Res addMember(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.addMember(id, new Body(in)); }

    @Operation(summary = "Kiểm tra trùng đề tài")
    @PostMapping("/topics/check-similarity")
    public Res similarity(@RequestBody Map<String, Object> in) { return s.checkSimilarity(new Body(in)); }

    @Operation(summary = "Đăng ký đề tài")
    @PostMapping("/topics")
    public Res register(@RequestBody Map<String, Object> in) { return s.registerTopic(new Body(in)); }

    @Operation(summary = "Duyệt đề cương BM-03")
    @PostMapping("/topics/{id}/approve-outline")
    public Res approve(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.approveOutline(id, new Body(in)); }

    @Operation(summary = "Ban Chủ nhiệm Khoa phê duyệt đề tài (QT-04)")
    @PostMapping("/topics/{id}/approve-topic")
    public Res approveTopic(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.approveTopic(id, new Body(in)); }

    @Operation(summary = "Giáo vụ rà soát điều kiện")
    @PostMapping("/course-registration/{sv}/review")
    public Res reviewCourse(@PathVariable String sv, @RequestBody Map<String, Object> in) { return s.reviewCourse(sv, new Body(in)); }

    @Operation(summary = "Ban Chủ nhiệm Khoa duyệt danh sách hoặc từng sinh viên đủ điều kiện")
    @PostMapping("/course-registration/approve")
    public Res approveList(@RequestBody(required = false) Map<String, Object> in) {
        return in == null || in.isEmpty() ? s.approveEligibleList() : s.approveEligibleOne(new Body(in));
    }

    @Operation(summary = "Giáo vụ ghi nhận sức khỏe, kỷ luật, học phí")
    @PostMapping("/students/{sv}/conditions")
    public Res conditions(@PathVariable String sv, @RequestBody Map<String, Object> in) { return s.updateConditions(sv, new Body(in)); }

    @Operation(summary = "Nộp lại đề cương")
    @PostMapping("/topics/{id}/resubmit-outline")
    public Res resubmit(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.resubmitOutline(id, new Body(in)); }

    @Operation(summary = "Xin đổi tên đề tài")
    @PostMapping("/topics/{id}/rename")
    public Res rename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.requestRename(id, new Body(in)); }

    @Operation(summary = "Duyệt đổi tên đề tài")
    @PostMapping("/renames/{id}/decide")
    public Res decideRename(@PathVariable long id, @RequestBody Map<String, Object> in) { return s.decideRename(id, new Body(in)); }

    @PostMapping("/course-registration/auto-check")
    public Res autoCheck(@RequestBody Map<String, Object> in) { return s.autoCheck(new Body(in)); }
}
