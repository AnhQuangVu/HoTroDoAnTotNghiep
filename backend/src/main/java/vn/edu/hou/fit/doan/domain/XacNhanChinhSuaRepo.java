package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface XacNhanChinhSuaRepo extends JpaRepository<XacNhanChinhSua, Long> {
    Optional<XacNhanChinhSua> findByMaDeTai(Long maDeTai);
}
