package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface PhieuChamHoiDongRepo extends JpaRepository<PhieuChamHoiDong, Long> {
    Optional<PhieuChamHoiDong> findByMaHdAndMaGvAndMaDeTaiAndMaSv(Long maHd, String gv, Long maDeTai, String sv);
    boolean existsByMaHdAndMaDeTai(Long maHd, Long maDeTai);
    List<PhieuChamHoiDong> findByMaHd(Long maHd);
    List<PhieuChamHoiDong> findByMaHdAndMaDeTai(Long maHd, Long maDeTai);
}
