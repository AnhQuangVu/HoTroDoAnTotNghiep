package vn.edu.hou.fit.doan.dangky;

import java.text.Normalizer;
import java.util.*;
import org.springframework.stereotype.Service;
import vn.edu.hou.fit.doan.domain.*;

/**
 * Cảnh báo trùng tên đề tài bằng độ tương đồng Jaccard trên tập từ khóa.
 * Chỉ gợi ý cho người duyệt, không tự quyết định. Bản dùng vector pgvector chưa cài đặt.
 */
@Service
public class SimilarityService {
    private static final Set<String> STOPWORDS = Set.of(
            "xay", "dung", "he", "thong", "quan", "ly", "va", "cho", "cua", "tren",
            "nen", "tang", "ung", "bang", "phat", "trien", "nghien", "cuu",
            "ho", "tro", "thiet", "ke", "website", "web", "phan", "mem", "khoa", "cntt");

    private final DeTaiRepo topics;
    private final NhomSvRepo groups;

    public SimilarityService(DeTaiRepo topics, NhomSvRepo groups) {
        this.topics = topics;
        this.groups = groups;
    }



    public Map<String, Object> check(String title) {
        throw new UnsupportedOperationException("TODO: check");
    }
}
