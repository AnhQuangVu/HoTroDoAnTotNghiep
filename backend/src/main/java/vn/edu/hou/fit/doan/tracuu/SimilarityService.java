package vn.edu.hou.fit.doan.tracuu;

import java.text.Normalizer;
import java.util.*;
import org.springframework.stereotype.Service;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Phân hệ 7 Hỗ trợ tra cứu, chức năng 7.1: kiểm tra trùng tên đề tài.
 * Cảnh báo trùng tên đề tài bằng độ tương đồng Jaccard trên tập từ khóa.
 * Có cấu hình AI thì kèm thêm danh sách đề tài gần nghĩa. Chỉ gợi ý cho người duyệt, không tự quyết định.
 */
@Service
public class SimilarityService {
    private static final Set<String> STOPWORDS = Set.of(
            "xay", "dung", "he", "thong", "quan", "ly", "va", "cho", "cua", "tren",
            "nen", "tang", "ung", "bang", "phat", "trien", "nghien", "cuu",
            "ho", "tro", "thiet", "ke", "website", "web", "phan", "mem", "khoa", "cntt");

    private final DeTaiRepo topics;
    private final NhomSvRepo groups;

    private final SemanticSearch semantic;
    private final DotDoAnRepo cohorts;

    public SimilarityService(DeTaiRepo topics, NhomSvRepo groups, SemanticSearch semantic, DotDoAnRepo cohorts) {
        this.cohorts = cohorts;
        this.semantic = semantic;
        this.topics = topics;
        this.groups = groups;
    }

    static Set<String> tokenize(String text) {
        String s = Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd').replaceAll("[^a-z0-9\\s]", " ");
        Set<String> out = new LinkedHashSet<>();
        for (String w : s.trim().split("\\s+")) if (w.length() >= 2 && !STOPWORDS.contains(w)) out.add(w);
        return out;
    }

    static double jaccard(String a, String b) {
        Set<String> x = tokenize(a), y = tokenize(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        Set<String> union = new HashSet<>(x);
        union.addAll(y);
        return Math.round(inter.size() * 10000.0 / union.size()) / 100.0;
    }

    /** So tên và mục tiêu (FR-09.1); mức trùng là giá trị cao hơn của hai phép so. */
    /** Tỷ lệ trùng lớn nhất với các đề tài khác, dùng khi nhóm nộp lại đề cương. */
    public double titleOverlap(String title, String goal, long self) {
        double max = 0;
        for (DeTai t : topics.findAll()) {
            if (t.maDeTai == self) continue;
            max = Math.max(max, jaccard(title, t.tenDeTai));
            if (!goal.isBlank() && t.mucTieu != null) max = Math.max(max, jaccard(goal, t.mucTieu));
        }
        return max;
    }

    /** Mức "Cần xem lại" do Quản trị viên đặt cho đợt hiện tại; đề tài giống từ mức này mới được liệt kê. */
    private double mucCanXem() {
        Object v = cohorts.hienTai().map(d -> d.cauHinhTrongSoJson.get("trung_can_xem")).orElse(null);
        return v instanceof Number n ? n.doubleValue() : 15;
    }

    public Map<String, Object> check(String title, String goal, long self) {
        double from = mucCanXem();
        List<Map<String, Object>> matches = new ArrayList<>();
        double max = 0;
        for (DeTai t : topics.findAll()) {
            if (t.maDeTai == self) continue; // kiểm tra lại tên của chính đề tài đó
            double pct = jaccard(title, t.tenDeTai);
            if (!goal.isBlank() && t.mucTieu != null) pct = Math.max(pct, jaccard(goal, t.mucTieu));
            max = Math.max(max, pct);
            if (pct >= from) {
                NhomSv g = groups.findById(t.maNhom).orElseThrow();
                matches.add(Map.of("ma_de_tai", t.maDeTai, "ten_de_tai", t.tenDeTai, "ma_dot", g.maDot, "similarity", pct));
            }
        }
        matches.sort((p, q) -> Double.compare((double) q.get("similarity"), (double) p.get("similarity")));
        var near = semantic.closest(goal.isBlank() ? title : title + ". " + goal, self);
        return Map.of("max_similarity", max, "matches", matches.stream().limit(5).toList(), "ngu_nghia", near.orElse(List.of()), "ai", near.isPresent());
    }
}
