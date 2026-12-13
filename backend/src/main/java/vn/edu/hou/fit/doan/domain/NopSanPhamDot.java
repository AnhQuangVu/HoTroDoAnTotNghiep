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
@Table(name = "nop_san_pham_dot")
public class NopSanPhamDot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_nop") @JsonProperty("ma_nop")
    public Long maNop;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "moc_tien_do") @JsonProperty("moc_tien_do")
    public String mocTienDo;
    @Column(name = "tuan_thu") @JsonProperty("tuan_thu")
    public Integer tuanThu;
    @Column(name = "tep_bao_cao_url") @JsonProperty("tep_bao_cao_url")
    public String tepBaoCaoUrl;
    @Column(name = "tep_source_url") @JsonProperty("tep_source_url")
    public String tepSourceUrl;
    @Column(name = "nhan_xet_gvhd") @JsonProperty("nhan_xet_gvhd")
    public String nhanXetGvhd;
    @Column(name = "danh_gia") @JsonProperty("danh_gia")
    public String danhGia;
    @Column(name = "gvhd_xac_nhan_gate") @JsonProperty("gvhd_xac_nhan_gate")
    public Boolean gvhdXacNhanGate = false;
    @Column(name = "ngay_nop") @JsonProperty("ngay_nop")
    public LocalDateTime ngayNop = LocalDateTime.now();
}
