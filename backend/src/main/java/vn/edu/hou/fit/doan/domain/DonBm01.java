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
@Table(name = "don_bm01")
public class DonBm01 {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_bm01") @JsonProperty("ma_bm01")
    public Long maBm01;
    @Column(name = "ma_dot") @JsonProperty("ma_dot")
    public String maDot;
    @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "ma_gvhd_du_kien") @JsonProperty("ma_gvhd_du_kien")
    public String maGvhdDuKien;
    @Column(name = "ly_do") @JsonProperty("ly_do")
    public String lyDo;
    @Column(name = "trang_thai") @JsonProperty("trang_thai")
    public String trangThai = "CHO_DUYET";
}
