package vn.edu.hou.fit.doan.diem;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-15 và QT-16: xác nhận chỉnh sửa BM-11, lưu chiểu và khóa sổ điểm. */
@Service
@Transactional
public class DiemService {
    private final XacNhanChinhSuaRepo corrections;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final PhanBoDeTaiRepo slots;
    private final ThanhVienHoiDongRepo seats;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public DiemService(XacNhanChinhSuaRepo corrections, LichSuTaiLieuRepo history, DiemHocPhanRepo scores, PhanBoDeTaiRepo slots,
                       ThanhVienHoiDongRepo seats, TopicRules rules, AuditService audit, Me me) {
        this.corrections = corrections;
        this.history = history;
        this.scores = scores;
        this.slots = slots;
        this.seats = seats;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    public Res submitBm11(long id, Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập giải trình chỉnh sửa và tải tệp lưu chiểu.
        //  - Thành công: Đã nộp bản chỉnh sửa sau bảo vệ BM-11.
        throw new UnsupportedOperationException("TODO: submitBm11");
    }

    public Res sign(long id, Body in) {
        // Vai trò được phép: GV, GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Không tìm thấy hồ sơ BM-11.
        //  - Chỉ giảng viên hướng dẫn của đề tài mới được ký xác nhận này.
        //  - Chỉ Thư ký của hội đồng chấm đề tài này mới được ký xác nhận.
        //  - Không đúng vai trò xác nhận.
        //  - Thành công: Đã ghi nhận xác nhận BM-11.
        throw new UnsupportedOperationException("TODO: sign");
    }

    public Res lock(long id) {
        // Vai trò được phép: GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chưa thể khóa sổ: cần đủ 3 xác nhận — giảng viên hướng dẫn, Thư ký hội đồng và Giáo vụ đã nhận 2 quyển lưu chiểu.
        //  - Đề tài chưa ở trạng thái chờ khóa sổ hoặc đã được khóa sổ.
        //  - Chưa thể khóa sổ: còn sinh viên thiếu điểm thành phần (A11, A12, A13, A14 hoặc A22).
        //  - Thành công: Đã khóa sổ học phần và lưu chiểu đề tài.
        throw new UnsupportedOperationException("TODO: lock");
    }
}
