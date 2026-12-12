package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface BienBanHoiDongRepo extends JpaRepository<BienBanHoiDong, Long> {
    Optional<BienBanHoiDong> findByMaHdAndMaDeTai(Long maHd, Long maDeTai);
}
