package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Đơn xin hoãn bảo vệ của một sinh viên ở một buổi bảo vệ (Phụ lục 20.1, mục 6c). */
@Entity
@Table(name = "don_hoan_bao_ve")
public class DonHoanBaoVe {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_don") @JsonProperty("ma_don")
    public Long maDon;
    @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "ly_do") @JsonProperty("ly_do")
    public String lyDo;
    @Column(name = "trang_thai") @JsonProperty("trang_thai")
    public String trangThai = "CHO_DUYET";
    @Column(name = "ly_do_tu_choi") @JsonProperty("ly_do_tu_choi")
    public String lyDoTuChoi;
    @Column(name = "ngay_nop") @JsonProperty("ngay_nop")
    public LocalDateTime ngayNop = LocalDateTime.now();
}
