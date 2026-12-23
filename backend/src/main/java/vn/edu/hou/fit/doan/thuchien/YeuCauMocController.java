package vn.edu.hou.fit.doan.thuchien;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** Danh mục yêu cầu theo mốc (FR-04.1); sinh viên xem trên màn hình Thực hiện đề tài. */
@Tag(name = "3. Quản lý thực hiện đề tài")
@RestController
@RequestMapping("/api/topics/{id}/requirements")
public class YeuCauMocController {
    private final YeuCauMocRepo repo;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public YeuCauMocController(YeuCauMocRepo repo, TopicRules rules, AuditService audit, Me me) {
        this.repo = repo;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    @Operation(summary = "GVHD ghi yêu cầu cho một mốc")
    @PostMapping
    @Transactional
    public Res save(@PathVariable long id, @RequestBody Map<String, Object> body) {
        me.require("GV");
        if (!me.id().equals(rules.topic(id).nhom().maGvhd)) throw ApiException.cam("Chỉ GVHD mới được ghi yêu cầu cho đề tài này.");
        Body in = new Body(body);
        String moc = in.str("moc"), content = in.str("noi_dung");
        if (!List.of("DE_CUONG", "TIEN_DO_1", "TIEN_DO_2", "BAO_CAO").contains(moc)) throw ApiException.sai("Mốc không hợp lệ.");
        if (content.isEmpty()) throw ApiException.sai("Vui lòng nhập nội dung yêu cầu.");
        YeuCauMoc y = repo.findByMaDeTaiAndMoc(id, moc).orElseGet(YeuCauMoc::new);
        y.maDeTai = id;
        y.moc = moc;
        y.noiDung = content;
        repo.save(y);
        audit.log("GHI_YEU_CAU_MOC", "yeu_cau_moc", id, null, Map.of("moc", moc));
        return Res.ok("Đã ghi yêu cầu của mốc.");
    }
}
