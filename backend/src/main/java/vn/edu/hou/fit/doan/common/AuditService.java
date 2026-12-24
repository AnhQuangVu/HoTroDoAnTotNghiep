package vn.edu.hou.fit.doan.common;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.domain.NhatKy;
import vn.edu.hou.fit.doan.domain.NhatKyRepo;

/** Nhật ký kiểm toán: chỉ thêm, không sửa, không xóa. */
@Service
public class AuditService {
    private final NhatKyRepo repo;
    private final Me me;

    public AuditService(NhatKyRepo repo, Me me) {
        this.repo = repo;
        this.me = me;
    }

    public void log(String action, String table, Object recordId, Map<String, Object> oldData, Map<String, Object> newData) {
        logAs(me.id(), action, table, recordId, oldData, newData);
    }

    public void logAs(String userId, String action, String table, Object recordId, Map<String, Object> oldData, Map<String, Object> newData) {
        NhatKy n = new NhatKy();
        n.maNd = userId;
        n.hanhDong = action;
        n.bangTacDong = table;
        n.maBanGhi = recordId == null ? null : String.valueOf(recordId);
        n.duLieuCuJson = oldData;
        n.duLieuMoiJson = newData;
        n.diaChiIp = me.ip();
        repo.save(n);
    }

    /** Lý do của lần trả lại gần nhất nếu người nhận chưa làm lại (chưa có việc "xong" nào sau đó), không thì null. */
    public String lyDoDangCho(String tra, String maTra, String xong, String maXong) {
        NhatKy n = repo.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc(tra, maTra).orElse(null);
        if (n == null || repo.findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc(xong, maXong).map(x -> x.maLog > n.maLog).orElse(false)) return null;
        return String.valueOf(n.duLieuMoiJson.get("ly_do"));
    }

    /** Ghi lại thao tác bị chặn; giao dịch riêng để không bị hủy cùng lỗi trả về. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logBlocked(String action, String table, Object recordId) {
        log(action, table, recordId, null, Map.of("attempted_by", me.id()));
    }
}
