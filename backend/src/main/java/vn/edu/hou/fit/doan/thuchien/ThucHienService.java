package vn.edu.hou.fit.doan.thuchien;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-06, QT-08, QT-09: sổ tiến độ BM-04, điểm báo cáo BC1 và BC2. */
@Service
@Transactional
public class ThucHienService {
    private final NopSanPhamDotRepo submissions;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public ThucHienService(NopSanPhamDotRepo submissions, TopicRules rules, AuditService audit, Me me) {
        this.submissions = submissions;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res submitProgress(long id, Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng tải lên tệp báo cáo.
        //  - Tuần thực hiện phải từ 1 đến 15.
        //  - Cần hoàn thành báo cáo giữa kỳ (BC1) trước khi nộp BC2.
        throw new UnsupportedOperationException("TODO: submitProgress");
    }

    /**
     * Sổ tiến độ hằng tuần: giảng viên hướng dẫn xác nhận đúng tiến độ hay chưa (kèm điểm A11 nếu có).
     * BC1 và BC2: chỉ chấm điểm thành phần A13, A14, không có kết luận đạt hay không đạt.
     */
    public Res review(long id, Body in) {
        // Vai trò được phép: GV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chỉ GVHD mới được ghi tiến độ và điểm của đề tài.
        //  - Mốc đánh giá không hợp lệ.
        //  - Đề cương chưa được duyệt nên chưa thể xét tiến độ.
        //  - Cần chấm báo cáo giữa kỳ (BC1) trước khi chấm BC2.
        //  - Đề tài đã qua giai đoạn báo cáo, không thể xét tiến độ nữa.
        //  - Vui lòng nhập điểm cho tất cả thành viên (thang 0–10).
        throw new UnsupportedOperationException("TODO: review");
    }

    public Res gvuSignBc(long id, Body in) {
        // Vai trò được phép: GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chỉ ký nhận báo cáo lần 1 hoặc lần 2.
        //  - Đề tài chưa hoàn thành báo cáo này nên chưa thể ký nhận.
        //  - Thành công: Giáo vụ đã xác nhận danh sách.
        throw new UnsupportedOperationException("TODO: gvuSignBc");
    }
}
