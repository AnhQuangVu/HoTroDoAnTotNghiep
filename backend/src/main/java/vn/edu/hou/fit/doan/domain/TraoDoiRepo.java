package vn.edu.hou.fit.doan.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TraoDoiRepo extends JpaRepository<TraoDoi, Long> {
    List<TraoDoi> findTop200ByMaDeTaiOrderByMaTdDesc(Long maDeTai);
}
