package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DeTaiRepo extends JpaRepository<DeTai, Long> {
    Optional<DeTai> findByMaNhom(Long maNhom);
}
