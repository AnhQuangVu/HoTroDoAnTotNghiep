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
@Table(name = "phien_dang_nhap")
public class PhienDangNhap {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_phien") @JsonProperty("ma_phien")
    public Long maPhien;
    @Column(name = "ma_nd") @JsonProperty("ma_nd")
    public String maNd;
    @JsonIgnore @Column(name = "refresh_token_hash") @JsonProperty("refresh_token_hash")
    public String refreshTokenHash;
    @Column(name = "dia_chi_ip") @JsonProperty("dia_chi_ip")
    public String diaChiIp;
    @Column(name = "thiet_bi") @JsonProperty("thiet_bi")
    public String thietBi;
    @Column(name = "ngay_tao") @JsonProperty("ngay_tao")
    public LocalDateTime ngayTao = LocalDateTime.now();
    @Column(name = "het_han") @JsonProperty("het_han")
    public LocalDateTime hetHan;
    @Column(name = "da_thu_hoi") @JsonProperty("da_thu_hoi")
    public Boolean daThuHoi = false;
}
