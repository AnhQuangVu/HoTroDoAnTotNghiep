package vn.edu.hou.fit.doan.hoidong;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

/** QT-07 và QT-14: lập, duyệt, xếp phòng hội đồng; nhập điểm và biên bản bảo vệ. */
@Service
@Transactional
public class HoiDongService {
    private final HoiDongRepo councils;
    private final ThanhVienHoiDongRepo seats;
    private final PhanBoDeTaiRepo slots;
    private final PhieuChamHoiDongRepo sheets;
    private final BienBanHoiDongRepo minutes;
    private final NhanXetRepo reviews;
    private final DiemPhanBienRepo reviewScores;
    private final NguoiDungRepo users;
    private final TopicRules rules;
    private final AuditService audit;
    private final Me me;

    public HoiDongService(HoiDongRepo councils, ThanhVienHoiDongRepo seats, PhanBoDeTaiRepo slots, PhieuChamHoiDongRepo sheets,
                          BienBanHoiDongRepo minutes, NhanXetRepo reviews, DiemPhanBienRepo reviewScores, NguoiDungRepo users,
                          TopicRules rules, AuditService audit, Me me) {
        this.councils = councils;
        this.seats = seats;
        this.slots = slots;
        this.sheets = sheets;
        this.minutes = minutes;
        this.reviews = reviews;
        this.reviewScores = reviewScores;
        this.users = users;
        this.rules = rules;
        this.audit = audit;
        this.me = me;
    }


    public Res create(Body in) {
        // Vai trò được phép: GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng chọn ngày giờ họp.
        //  - Danh sách đề tài không hợp lệ.
        //  - Vui lòng nhập tên hội đồng và chọn ít nhất 1 đề tài.
        //  - Hội đồng phải có số thành viên lẻ và tối thiểu 3 giảng viên.
        //  - Loại hội đồng không hợp lệ.
        //  - Một giảng viên không thể giữ hai vị trí trong cùng hội đồng.
        //  - Thành viên hội đồng phải là giảng viên.
        //  - Vị trí trong hội đồng không hợp lệ.
        //  - Hội đồng cần đúng 01 Chủ tịch và 01 Thư ký.
        //  -  chưa ở giai đoạn phù hợp để xếp vào hội đồng này.
        //  -  có giảng viên hướng dẫn trong hội đồng. Hãy bỏ giảng viên đó khỏi hội đồng hoặc bỏ đề tài ra.
        //  -  đã thuộc một hội đồng khác.
        throw new UnsupportedOperationException("TODO: create");
    }

    public Res decide(long id, Body in) {
        // Vai trò được phép: BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Hội đồng này không ở trạng thái chờ phê duyệt.
        throw new UnsupportedOperationException("TODO: decide");
    }

    public Res assignRoom(long id, Body in) {
        // Vai trò được phép: GVU, TBM
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Lịch báo cáo chuyên môn (BC2) do Trưởng bộ môn phụ trách xếp.
        //  - Chỉ Giáo vụ xếp lịch cho hội đồng này.
        //  - Hội đồng chưa được Ban Chủ nhiệm phê duyệt nên chưa xếp phòng được.
        //  -  đã được sử dụng trong ca họp này.
        //  - Thành công: Đã xếp phòng và công bố lịch hội đồng.
        throw new UnsupportedOperationException("TODO: assignRoom");
    }

    /** Thư ký nhập điểm từng thành viên: {scores:{ma_sv:{ma_gv:điểm}}, vang_bao_ve:{ma_sv:true}}. */
    public Res submitScores(long maHd, long maDeTai, Body in) {
        // Vai trò được phép: GV
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Không tìm thấy hội đồng bảo vệ.
        //  - Hội đồng chưa công bố lịch hoặc biên bản đã được đối chiếu nên không nhập/sửa điểm được.
        //  - Chỉ Thư ký hội đồng mới được nhập điểm và lập biên bản.
        //  - Đề tài này không thuộc hội đồng đang chọn.
        //  - Vui lòng nhập đủ điểm của từng thành viên hội đồng cho mọi sinh viên có mặt (thang 0–10).
        //  - Thành công: Đã lưu phiếu chấm hội đồng, biên bản và cập nhật điểm A22.
        throw new UnsupportedOperationException("TODO: submitScores");
    }


    public Res verifyMinutes(long maHd, long maDeTai) {
        // Vai trò được phép: GVU
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Thư ký hội đồng chưa lập biên bản cho đề tài này.
        //  - Thành công: Đã đối chiếu biên bản bản cứng.
        throw new UnsupportedOperationException("TODO: verifyMinutes");
    }

    /** Hoãn bảo vệ: rút đề tài khỏi hội đồng khi chưa có điểm, biên bản. */
    public Res postpone(long maHd, long maDeTai, Body in) {
        // Vai trò được phép: BCN
        // Quy tắc kiểm tra và thông báo theo báo cáo:
        //  - Vui lòng ghi rõ lý do hoãn bảo vệ.
        //  - Đề tài không thuộc hội đồng này.
        //  - Hội đồng đã nhập điểm/biên bản cho đề tài này, không thể hoãn.
        //  - Thành công: Đã rút đề tài khỏi hội đồng. Đề tài quay lại danh sách chờ xếp hội đồng.
        throw new UnsupportedOperationException("TODO: postpone");
    }
}
