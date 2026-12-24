package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface HoiDongRepo extends JpaRepository<HoiDong, Long> {
    /** Xếp hội đồng lần lượt: hai người xếp cùng lúc thì cả hai đều không thấy lịch của nhau nên trùng. Tự nhả khi xong giao dịch. */
    @Query(value = "select cast(pg_advisory_xact_lock(7001) as text)", nativeQuery = true) String khoaXepLich();
    List<HoiDong> findByMaDotOrderByMaHdDesc(String maDot);
    List<HoiDong> findByMaBoMon(String maBoMon);
    List<HoiDong> findByCaHopGreaterThanEqualAndCaHopLessThan(java.time.LocalDateTime tu, java.time.LocalDateTime den);
}
