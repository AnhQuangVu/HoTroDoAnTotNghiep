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
@Table(name = "nguyen_vong_gvhd")
public class NguyenVong {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_nv") @JsonProperty("ma_nv")
    public Long maNv;
    @Column(name = "ma_nhom") @JsonProperty("ma_nhom")
    public Long maNhom;
    @Column(name = "ma_gv") @JsonProperty("ma_gv")
    public String maGv;
    @Column(name = "thu_tu_uu_tien") @JsonProperty("thu_tu_uu_tien")
    public Integer thuTuUuTien = 1;
    @Column(name = "trang_thai") @JsonProperty("trang_thai")
    public String trangThai = "CHO_XET";
    @Column(name = "ghi_chu") @JsonProperty("ghi_chu")
    public String ghiChu;
    @Column(name = "ngay_dang_ky") @JsonProperty("ngay_dang_ky")
    public LocalDateTime ngayDangKy = LocalDateTime.now();
}
