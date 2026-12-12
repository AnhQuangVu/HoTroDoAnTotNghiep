package vn.edu.hou.fit.doan.xetbaove;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-10 đến QT-13: đăng ký bảo vệ, hồ sơ BM-09, phản biện, phiếu BM-07 và BM-08. */
@Service
@Transactional
public class XetBaoVeService {
    private final HoSoBaoVeRepo dossiers;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final NguoiDungRepo users;
    private final PhanBoDeTaiRepo slots;
    private final HoiDongRepo councils;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public XetBaoVeService(HoSoBaoVeRepo dossiers, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users,
                           PhanBoDeTaiRepo slots, HoiDongRepo councils, TopicRules rules, AuditService audit, Me me) {
        this.dossiers = dossiers;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.users = users;
        this.slots = slots;
        this.councils = councils;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    private boolean verified(long topic) { return dossiers.findByMaDeTai(topic).map(h -> h.duDieuKienHoSo).orElse(false); }



    public Res register(long id) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Thành công: Đã gửi đăng ký bảo vệ, chờ giảng viên hướng dẫn cho phép.
        throw new UnsupportedOperationException("TODO: register");
    }

    public Res permit(long id, Body in) {
        // Vai trò được phép: GV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chỉ giảng viên hướng dẫn mới cho phép đăng ký bảo vệ.
        //  - Không có đăng ký bảo vệ đang chờ cho phép.
        throw new UnsupportedOperationException("TODO: permit");
    }

    public Res submitBm09(long id, Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Cần được giảng viên hướng dẫn cho phép đăng ký bảo vệ trước khi nộp hồ sơ.
        //  - Vui lòng nộp tối thiểu Báo cáo toàn văn và Mã nguồn.
        //  - Thành công: Đã nộp bộ hồ sơ bảo vệ BM-09 (chờ Giáo vụ kiểm tra).
        throw new UnsupportedOperationException("TODO: submitBm09");
    }

    public Res verifyBm09(long id) {
        // Vai trò được phép: GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Sinh viên chưa nộp hồ sơ bảo vệ.
        //  - Chỉ xác nhận hồ sơ khi đề tài đã xong báo cáo chuyên môn và chưa được xếp vào giai đoạn bảo vệ.
        //  - Thành công: Đã xác nhận hồ sơ đủ, chuyển phân công phản biện.
        throw new UnsupportedOperationException("TODO: verifyBm09");
    }

    public Res assignGvpb(long id, Body in) {
        // Vai trò được phép: TBM, BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng chọn giảng viên phản biện.
        //  - Giảng viên hướng dẫn không được làm phản biện cho chính đề tài của nhóm mình. Hãy chọn giảng viên khác.
        //  - Tài khoản được chọn không phải giảng viên.
        //  - Chỉ phân công phản biện sau khi Giáo vụ xác nhận hồ sơ bảo vệ đã đủ.
        //  - Bạn chỉ đề xuất phản biện cho đề tài thuộc bộ môn của mình.
        //  - Thành công: Đã đề xuất giảng viên phản biện.
        //  - Thành công: Đã phê duyệt giảng viên phản biện.
        throw new UnsupportedOperationException("TODO: assignGvpb");
    }

    public Res saveReview(long id, Body in) {
        // Vai trò được phép: GV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập nội dung nhận xét.
        //  - Phiếu phản biện BM-08 phải có tối thiểu 02 câu hỏi phản biện.
        //  - Chỉ giảng viên hướng dẫn mới ghi được phiếu BM-07.
        //  - Chỉ giảng viên phản biện được phân công mới ghi được phiếu BM-08.
        //  - Đề tài chưa hoàn thành BC2 nên chưa thể ghi phiếu nhận xét.
        //  - Đề tài đã bảo vệ, không thể sửa phiếu nhận xét.
        //  - Hồ sơ bảo vệ chưa được Giáo vụ xác nhận nên chưa thể ghi phiếu nhận xét.
        //  - Đề tài đã được xếp vào hội đồng bảo vệ, không đổi kết luận được nữa.
        //  - Phiếu BM-07 phải có điểm A11 và A22 của tất cả sinh viên (thang 0–10).
        //  - Vui lòng nhập điểm phản biện cho tất cả sinh viên (thang 0–10).
        throw new UnsupportedOperationException("TODO: saveReview");
    }
}
