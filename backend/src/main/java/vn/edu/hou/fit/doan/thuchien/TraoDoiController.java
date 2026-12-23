package vn.edu.hou.fit.doan.thuchien;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

@Tag(name = "3. Quản lý thực hiện đề tài")
@RestController
@RequestMapping("/api/topics/{id}/comments")
public class TraoDoiController {
    private final TopicRules rules;
    private final ThanhVienNhomRepo members;
    private final TraoDoiRepo comments;
    private final NguoiDungRepo users;
    private final AuditService audit;
    private final Me me;

    public TraoDoiController(TopicRules rules, ThanhVienNhomRepo members, TraoDoiRepo comments, NguoiDungRepo users,
                             AuditService audit, Me me) {
        this.rules = rules;
        this.members = members;
        this.comments = comments;
        this.users = users;
        this.audit = audit;
        this.me = me;
    }

    /** Chỉ người trong cuộc: thành viên nhóm, giảng viên hướng dẫn, giảng viên phản biện. */
    private void participant(long id) {
        TopicRules.Topic t = rules.topic(id);
        boolean ok = me.is("SV") ? members.findByMaNhomAndMaSv(t.dt().maNhom, me.id()).isPresent()
                : me.is("GV") && (me.id().equals(t.nhom().maGvhd) || me.id().equals(t.dt().maGvpb));
        if (!ok) throw ApiException.cam("Chỉ sinh viên trong nhóm, giảng viên hướng dẫn và phản biện được trao đổi ở đề tài này.");
    }

    @Operation(summary = "Xem trao đổi của đề tài")
    @GetMapping
    public Res list(@PathVariable long id) {
        participant(id);
        List<Map<String, Object>> out = new ArrayList<>();
        List<TraoDoi> latest = new ArrayList<>(comments.findTop200ByMaDeTaiOrderByMaTdDesc(id));
        Collections.reverse(latest); // lấy tin mới nhất nhưng hiển thị từ cũ đến mới
        for (TraoDoi c : latest) {
            out.add(Map.of("ma_td", c.maTd, "ma_nd", c.maNd, "noi_dung", c.noiDung, "thoi_gian", c.thoiGian,
                    "ho_ten", users.findById(c.maNd).map(u -> u.hoTen).orElse(c.maNd)));
        }
        return Res.data(out);
    }

    @Operation(summary = "Gửi một tin trao đổi")
    @PostMapping
    @Transactional
    public Res send(@PathVariable long id, @RequestBody Map<String, String> body) {
        participant(id);
        String text = Objects.toString(body.get("noi_dung"), "").trim();
        if (text.isEmpty() || text.length() > 1000) throw ApiException.sai("Nội dung trao đổi từ 1 đến 1000 ký tự.");
        TraoDoi c = new TraoDoi();
        c.maDeTai = id;
        c.maNd = me.id();
        c.noiDung = text;
        comments.save(c);
        audit.log("TRAO_DOI", "de_tai", id, null, Map.of("ma_td", c.maTd));
        return Res.ok("Đã gửi.");
    }
}
