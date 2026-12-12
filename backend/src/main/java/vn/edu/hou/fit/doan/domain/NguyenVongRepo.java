package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NguyenVongRepo extends JpaRepository<NguyenVong, Long> {
    List<NguyenVong> findByMaNhom(Long maNhom);
    List<NguyenVong> findAllByOrderByThuTuUuTienAsc();
}
