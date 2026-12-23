package vn.edu.hou.fit.doan.dangky;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;
import vn.edu.hou.fit.doan.quantri.QuanTriService;

@Tag(name = "2. Quản lý đăng ký đề tài")
@RestController
@RequestMapping("/api/admin")
public class DotDoAnController {
    private final DotDoAnService s;
    private final QuanTriService quanTri;

    public DotDoAnController(DotDoAnService s, QuanTriService quanTri) {
        this.s = s;
        this.quanTri = quanTri;
    }

    /** Một địa chỉ cho hai việc: có cau_hinh_trong_so_json thì sửa trọng số (phân hệ 1.0), không thì sửa mốc hạn (2.2). */
    @Operation(summary = "Cập nhật đợt đồ án")
    @PostMapping("/cohort")
    public Res cohort(@RequestBody Map<String, Object> in) {
        Body body = new Body(in);
        return body.has("cau_hinh_trong_so_json") ? quanTri.updateWeights(body) : s.updateDeadlines(body);
    }

    @Operation(summary = "Mở đợt đồ án mới")
    @PostMapping("/cohorts")
    public Res newCohort(@RequestBody Map<String, Object> in) { return s.createCohort(new Body(in)); }
}
