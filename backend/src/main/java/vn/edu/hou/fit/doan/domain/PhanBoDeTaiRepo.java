package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface PhanBoDeTaiRepo extends JpaRepository<PhanBoDeTai, PhanBoDeTai.Khoa> {
    List<PhanBoDeTai> findByMaDeTai(Long maDeTai);
    List<PhanBoDeTai> findByMaDeTaiIn(Collection<Long> maDeTai);
    List<PhanBoDeTai> findByMaHd(Long maHd);
    Optional<PhanBoDeTai> findByMaHdAndMaDeTai(Long maHd, Long maDeTai);
}
