package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface YeuCauDoiDeTaiRepo extends JpaRepository<YeuCauDoiDeTai, Long> {
    List<YeuCauDoiDeTai> findByMaDeTaiIn(Collection<Long> maDeTai);
    boolean existsByMaDeTaiAndTrangThaiIn(Long maDeTai, List<String> tt);
}
