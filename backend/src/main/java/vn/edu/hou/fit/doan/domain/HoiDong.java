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
@Table(name = "hoi_dong")
public class HoiDong {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Column(name = "ma_dot") @JsonProperty("ma_dot")
    public String maDot;
    @Column(name = "ma_bo_mon") @JsonProperty("ma_bo_mon")
    public String maBoMon;
    @Column(name = "ten_hd") @JsonProperty("ten_hd")
    public String tenHd;
    @Column(name = "loai_hd") @JsonProperty("loai_hd")
    public String loaiHd;
    @Column(name = "ca_hop") @JsonProperty("ca_hop")
    public LocalDateTime caHop;
    @Column(name = "phong_hoc") @JsonProperty("phong_hoc")
    public String phongHoc;
    @Column(name = "trang_thai") @JsonProperty("trang_thai")
    public String trangThai = "DANG_LAP";
}
