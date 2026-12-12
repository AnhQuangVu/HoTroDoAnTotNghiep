package vn.edu.hou.fit.doan.dangky;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-01 đến QT-05: đơn xét riêng, nhóm và người hướng dẫn, đề tài, đề cương, đổi tên. */
@Service
@Transactional
public class DangKyService {
    private final DonBm01Repo petitions;
    private final NhomSvRepo groups;
    private final ThanhVienNhomRepo members;
    private final NguyenVongRepo wishes;
    private final BoMonRepo departments;
    private final NguoiDungRepo users;
    private final DeTaiRepo topics;
    private final LichSuTaiLieuRepo history;
    private final DiemHocPhanRepo scores;
    private final YeuCauDoiDeTaiRepo renames;
    private final SimilarityService similarity;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public DangKyService(DonBm01Repo petitions, NhomSvRepo groups, ThanhVienNhomRepo members, NguyenVongRepo wishes,
                         BoMonRepo departments, NguoiDungRepo users, DeTaiRepo topics, LichSuTaiLieuRepo history,
                         DiemHocPhanRepo scores, YeuCauDoiDeTaiRepo renames, SimilarityService similarity,
                         TopicRules rules, AuditService audit, Me me) {
        this.petitions = petitions;
        this.groups = groups;
        this.members = members;
        this.wishes = wishes;
        this.departments = departments;
        this.users = users;
        this.topics = topics;
        this.history = history;
        this.scores = scores;
        this.renames = renames;
        this.similarity = similarity;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }

    // ---------- QT-01 ----------
    public Res submitBm01(Body in) {
        // Vai trò được phép: SV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập lý do nộp đơn đặc cách.
        //  - Bạn đã nộp đơn BM-01 trong đợt này rồi.
        throw new UnsupportedOperationException("TODO: submitBm01");
    }

    public Res decideBm01(long id, Body in) {
        // Vai trò được phép: GV, BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Đơn này không chờ ý kiến của bạn.
        throw new UnsupportedOperationException("TODO: decideBm01");
    }

    // ---------- QT-02 ----------
    public Res createGroup(Body in) {
        // Vai trò được phép: SV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Mỗi nhóm có từ 1 đến tối đa 5 sinh viên.
        //  - Danh sách thành viên có tài khoản không phải sinh viên.
        //  -  đã thuộc một nhóm khác trong đợt này.
        throw new UnsupportedOperationException("TODO: createGroup");
    }


    public Res updateQuota(Body in) {
        // Vai trò được phép: TBM, BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Định mức hướng dẫn phải từ 2 đến 3 nhóm mỗi giảng viên.
        //  - Thành công: Đã cập nhật định mức hướng dẫn.
        throw new UnsupportedOperationException("TODO: updateQuota");
    }

    public Res assignGvhd(long maNhom, Body in) {
        // Vai trò được phép: BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng chọn giảng viên hướng dẫn.
        //  - Không tìm thấy nhóm sinh viên.
        //  - Đề tài đã vào giai đoạn phản biện/bảo vệ, không thể đổi người hướng dẫn.
        //  - Đổi người hướng dẫn khi nhóm đã có đề tài cần ghi rõ lý do.
        //  - Giảng viên này đang được chỉ định phản biện đề tài của nhóm, không thể làm người hướng dẫn.
        //  - Không tìm thấy giảng viên.
        //  - Tài khoản được chọn không phải giảng viên.
        throw new UnsupportedOperationException("TODO: assignGvhd");
    }

    /** Rút hoặc gỡ thành viên khi đề cương chưa được duyệt. */
    public Res removeMember(long maNhom, Body in) {
        // Vai trò được phép: SV, BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Sinh viên này không thuộc nhóm.
        //  - Không thể rút nhóm trưởng. Hãy nhờ Ban Chủ nhiệm xử lý.
        //  - Đề cương đã được duyệt, không thể thay đổi thành viên nhóm.
        throw new UnsupportedOperationException("TODO: removeMember");
    }

    // ---------- QT-03, QT-04 ----------
    public Res checkSimilarity(Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập tên đề tài để kiểm tra.
        throw new UnsupportedOperationException("TODO: checkSimilarity");
    }

    public Res registerTopic(Body in) {
        // Vai trò được phép: SV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập tên đề tài và tải lên tệp đề cương BM-03.
        //  - Bạn chưa thuộc nhóm nào trong đợt này.
        //  - Nhóm phải được phân công GVHD trước khi đăng ký đề tài (QT-02 → QT-03).
        //  - Nhóm này đã đăng ký đề tài rồi.
        throw new UnsupportedOperationException("TODO: registerTopic");
    }


    public Res approveOutline(long id, Body in) {
        // Vai trò được phép: GV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Chỉ GVHD của đề tài mới được duyệt đề cương.
        //  - Đề cương này không ở trạng thái chờ duyệt.
        //  - Vui lòng nhập điểm đề cương cho tất cả thành viên (thang 0–10).
        //  - Vui lòng ghi rõ nội dung cần sinh viên chỉnh sửa.
        //  - Thành công: Đã duyệt đề cương và ghi nhận điểm A12.
        //  - Thành công: Đã gửi yêu cầu chỉnh sửa đề cương.
        throw new UnsupportedOperationException("TODO: approveOutline");
    }

    public Res resubmitOutline(long id, Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Đề cương hiện không có yêu cầu chỉnh sửa.
        //  - Vui lòng tải lên bản đề cương đã chỉnh sửa.
        //  - Thành công: Đã nộp lại đề cương, chờ giảng viên hướng dẫn duyệt.
        throw new UnsupportedOperationException("TODO: resubmitOutline");
    }

    // ---------- QT-05: GVHD cho ý kiến rồi Khoa xác nhận, theo mẫu đơn ----------
    public Res requestRename(long id, Body in) {
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng nhập tên mới và lý do.
        //  - Đã có một yêu cầu đổi tên đang chờ duyệt.
        throw new UnsupportedOperationException("TODO: requestRename");
    }

    public Res decideRename(long id, Body in) {
        // Vai trò được phép: GV, BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Không tìm thấy yêu cầu đổi tên.
        //  - Yêu cầu này không chờ ý kiến của bạn.
        //  - Yêu cầu này chưa đến bước Khoa duyệt hoặc đã được xử lý.
        throw new UnsupportedOperationException("TODO: decideRename");
    }
}
