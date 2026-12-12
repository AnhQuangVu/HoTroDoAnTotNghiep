package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface PhienDangNhapRepo extends JpaRepository<PhienDangNhap, Long> {
    List<PhienDangNhap> findByMaNd(String maNd);
    Optional<PhienDangNhap> findByRefreshTokenHash(String h);
}
