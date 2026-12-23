package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DotDoAnRepo extends JpaRepository<DotDoAn, String> {
    List<DotDoAn> findAllByOrderByNgayBatDauDesc();

    /** Đợt hiện tại: đợt đã bắt đầu gần đây nhất; chưa đợt nào bắt đầu thì lấy đợt sớm nhất. */
    default Optional<DotDoAn> hienTai() {
        List<DotDoAn> all = findAllByOrderByNgayBatDauDesc();
        var today = java.time.LocalDate.now();
        return all.stream().filter(d -> !d.ngayBatDau.isAfter(today)).findFirst()
                .or(() -> all.isEmpty() ? Optional.empty() : Optional.of(all.get(all.size() - 1)));
    }
}
