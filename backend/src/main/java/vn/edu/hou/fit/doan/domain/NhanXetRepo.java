package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NhanXetRepo extends JpaRepository<NhanXet, Long> {
    List<NhanXet> findByMaDeTai(Long maDeTai);
    Optional<NhanXet> findByMaDeTaiAndLoaiPhieu(Long maDeTai, String loai);
}
