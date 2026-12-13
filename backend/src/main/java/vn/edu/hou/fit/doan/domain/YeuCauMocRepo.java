package vn.edu.hou.fit.doan.domain;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YeuCauMocRepo extends JpaRepository<YeuCauMoc, Long> {
    Optional<YeuCauMoc> findByMaDeTaiAndMoc(Long maDeTai, String moc);
}
