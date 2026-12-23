package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NhatKyRepo extends JpaRepository<NhatKy, Long> {
    List<NhatKy> findTop120ByOrderByMaLogDesc();
    List<NhatKy> findTop400ByHanhDongInOrderByMaLogDesc(java.util.Collection<String> hanhDong);
    List<NhatKy> findTop400ByHanhDongOrderByMaLogDesc(String hanhDong);
    Optional<NhatKy> findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc(String hd, String id);
    boolean existsByHanhDongAndMaBanGhiEndingWith(String hanhDong, String duoi);
    List<NhatKy> findByThoiGianGreaterThanEqualOrderByMaLogDesc(java.time.LocalDateTime tu);
}
