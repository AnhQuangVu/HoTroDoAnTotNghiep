package vn.edu.hou.fit.doan.tracuu;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemanticSearchTest {
    @Test
    void themSoKhongChoDuCot() {
        var v = SemanticSearch.pad(List.of(0.5, -0.25));
        assertEquals(1536, v.size());
        assertEquals(List.of(0.5, -0.25, 0.0), v.subList(0, 3));
    }
}
