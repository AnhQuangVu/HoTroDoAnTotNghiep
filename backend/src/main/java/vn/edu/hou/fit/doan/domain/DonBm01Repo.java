package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DonBm01Repo extends JpaRepository<DonBm01, Long> {
    List<DonBm01> findByMaDotOrderByMaBm01Desc(String maDot);
    Optional<DonBm01> findByMaDotAndMaSv(String maDot, String maSv);
    boolean existsByMaDotAndMaSvAndTrangThaiNot(String maDot, String maSv, String trangThai);
    boolean existsByMaDotAndMaSvAndTrangThai(String maDot, String maSv, String trangThai);
}
