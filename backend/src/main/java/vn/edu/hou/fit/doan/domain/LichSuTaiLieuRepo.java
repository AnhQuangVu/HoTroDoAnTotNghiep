package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface LichSuTaiLieuRepo extends JpaRepository<LichSuTaiLieu, Long> {
    List<LichSuTaiLieu> findByMaDeTaiAndLoaiTaiLieu(Long maDeTai, String loai);
}
