package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ThanhVienHoiDongRepo extends JpaRepository<ThanhVienHoiDong, ThanhVienHoiDong.Khoa> {
    List<ThanhVienHoiDong> findByMaHd(Long maHd);
    List<ThanhVienHoiDong> findByMaGv(String maGv);
}
