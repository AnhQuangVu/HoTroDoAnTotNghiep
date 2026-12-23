package vn.edu.hou.fit.doan.tracuu;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.ApiException;
import vn.edu.hou.fit.doan.common.Body;
import vn.edu.hou.fit.doan.common.Res;

/** Kiểm tra trùng tên đề tài (7.1). */
@Tag(name = "7. Hỗ trợ tra cứu")
@RestController
@RequestMapping("/api")
public class TrungTenController {
    private final SimilarityService similarity;

    public TrungTenController(SimilarityService similarity) { this.similarity = similarity; }

    @Operation(summary = "Kiểm tra trùng đề tài")
    @PostMapping("/topics/check-similarity")
    @Transactional
    public Res similarity(@RequestBody Map<String, Object> body) {
        Body in = new Body(body);
        String title = in.str("ten_de_tai");
        if (title.isEmpty()) throw ApiException.sai("Vui lòng nhập tên đề tài để kiểm tra.");
        return Res.data(similarity.check(title, in.str("muc_tieu")));
    }
}
