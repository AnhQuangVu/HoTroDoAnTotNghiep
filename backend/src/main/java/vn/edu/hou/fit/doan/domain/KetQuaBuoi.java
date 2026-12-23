package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.math.BigDecimal;

/** Kết quả của một sinh viên ở một buổi bảo vệ, không đổi khi có buổi sau. */
@Entity
@Table(name = "ket_qua_tung_buoi")
public class KetQuaBuoi {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_kq") @JsonProperty("ma_kq")
    public Long maKq;
    @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "diem_a22") @JsonProperty("diem_a22")
    public BigDecimal diemA22;
    @Column(name = "vang") @JsonProperty("vang")
    public Boolean vang = false;
    @Column(name = "danh_khong_dat") @JsonProperty("danh_khong_dat")
    public Boolean danhKhongDat = false;
    @Column(name = "ket_qua") @JsonProperty("ket_qua")
    public String ketQua;
}
