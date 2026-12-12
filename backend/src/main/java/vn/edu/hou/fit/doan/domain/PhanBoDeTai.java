package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "phan_bo_de_tai_hoi_dong")
@IdClass(PhanBoDeTai.Khoa.class)
public class PhanBoDeTai {
    @Id @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Id @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "thu_tu_bao_cao") @JsonProperty("thu_tu_bao_cao")
    public Integer thuTuBaoCao;
    @Column(name = "ket_luan_hd") @JsonProperty("ket_luan_hd")
    public String ketLuanHd;

    public static class Khoa implements Serializable {
        public Long maHd;
        public Long maDeTai;
        public Khoa() {}
        public Khoa(Long maHd, Long maDeTai) { this.maHd = maHd; this.maDeTai = maDeTai; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maHd, k.maHd) && Objects.equals(maDeTai, k.maDeTai); }
        @Override public int hashCode() { return Objects.hash(maHd, maDeTai); }
    }
}
