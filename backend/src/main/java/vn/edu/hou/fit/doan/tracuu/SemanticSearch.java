package vn.edu.hou.fit.doan.tracuu;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Tìm đề tài gần nghĩa bằng vector trong PostgreSQL (pgvector, FR-09.1). Không có dịch vụ AI thì trả về rỗng. */
@Component
public class SemanticSearch {
    private static final int DIMENSIONS = 1536; // khớp cột de_tai.embedding VECTOR(1536)
    private static final int BATCH = 200;

    private final AiClient ai;
    private final JdbcTemplate db;

    public SemanticSearch(AiClient ai, JdbcTemplate db) {
        this.ai = ai;
        this.db = db;
    }

    private Optional<String> vector(String text) {
        return ai.embed(text).filter(v -> v.size() == DIMENSIONS).map(Object::toString);
    }

    public List<Map<String, Object>> closest(String title) {
        var query = vector(title);
        if (query.isEmpty()) return List.of();
        for (var row : db.queryForList("SELECT ma_de_tai, concat_ws('. ', ten_de_tai, muc_tieu) AS noi_dung FROM de_tai WHERE embedding IS NULL LIMIT " + BATCH)) {
            var v = vector((String) row.get("noi_dung"));
            if (v.isEmpty()) break;
            db.update("UPDATE de_tai SET embedding = CAST(? AS vector) WHERE ma_de_tai = ?", v.get(), row.get("ma_de_tai"));
        }
        return db.queryForList("""
                SELECT d.ma_de_tai, d.ten_de_tai, n.ma_dot,
                       ROUND((100 * (1 - (d.embedding <=> CAST(? AS vector))))::numeric, 2) AS similarity
                FROM de_tai d JOIN nhom_sv n ON n.ma_nhom = d.ma_nhom
                WHERE d.embedding IS NOT NULL
                ORDER BY d.embedding <=> CAST(? AS vector) LIMIT 3""", query.get(), query.get());
    }
}
