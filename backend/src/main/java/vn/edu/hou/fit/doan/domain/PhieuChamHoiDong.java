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
@Table(name = "phieu_cham_hoi_dong")
public class PhieuChamHoiDong {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_phieu") @JsonProperty("ma_phieu")
    public Long maPhieu;
    @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Column(name = "ma_gv") @JsonProperty("ma_gv")
    public String maGv;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "diem_ca_nhan") @JsonProperty("diem_ca_nhan")
    public BigDecimal diemCaNhan;
    @Column(name = "nhan_xet_rieng") @JsonProperty("nhan_xet_rieng")
    public String nhanXetRieng;
}
