package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NopSanPhamDotRepo extends JpaRepository<NopSanPhamDot, Long> {
    Optional<NopSanPhamDot> findFirstByMaDeTaiAndMocTienDoOrderByMaNopDesc(Long maDeTai, String mocTienDo);
    List<NopSanPhamDot> findByMaDeTaiIn(Collection<Long> maDeTai);
    boolean existsByMaDeTaiAndMocTienDo(Long maDeTai, String mocTienDo);
}
