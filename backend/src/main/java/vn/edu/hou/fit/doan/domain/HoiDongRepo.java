package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface HoiDongRepo extends JpaRepository<HoiDong, Long> {
    List<HoiDong> findByMaDotOrderByMaHdDesc(String maDot);
    List<HoiDong> findByCaHopAndPhongHoc(java.time.LocalDateTime ca, String phong);
    List<HoiDong> findByMaBoMon(String maBoMon);
    List<HoiDong> findByCaHop(java.time.LocalDateTime ca);
}
