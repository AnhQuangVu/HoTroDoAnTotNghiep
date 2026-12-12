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
@Table(name = "ho_so_bao_ve_bm09")
public class HoSoBaoVe {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_hs") @JsonProperty("ma_hs")
    public Long maHs;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "bm02_url") @JsonProperty("bm02_url")
    public String bm02Url;
    @Column(name = "bao_cao_url") @JsonProperty("bao_cao_url")
    public String baoCaoUrl;
    @Column(name = "tom_tat_url") @JsonProperty("tom_tat_url")
    public String tomTatUrl;
    @Column(name = "slide_url") @JsonProperty("slide_url")
    public String slideUrl;
    @Column(name = "source_code_url") @JsonProperty("source_code_url")
    public String sourceCodeUrl;
    @Column(name = "du_dieu_kien_ho_so") @JsonProperty("du_dieu_kien_ho_so")
    public Boolean duDieuKienHoSo = false;
}
