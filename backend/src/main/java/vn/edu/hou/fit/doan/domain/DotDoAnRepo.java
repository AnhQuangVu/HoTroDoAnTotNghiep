package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DotDoAnRepo extends JpaRepository<DotDoAn, String> {
    List<DotDoAn> findAllByOrderByNgayBatDauDesc();
    Optional<DotDoAn> findFirstByOrderByNgayBatDauDesc();
}
