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
@org.hibernate.annotations.DynamicUpdate // hai người ký cùng lúc không ghi đè chữ ký của nhau
@Table(name = "xac_nhan_chinh_sua_bm11")
public class XacNhanChinhSua {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_bm11") @JsonProperty("ma_bm11")
    public Long maBm11;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "noi_dung_da_sua") @JsonProperty("noi_dung_da_sua")
    public String noiDungDaSua;
    @Column(name = "tep_bao_cao_luu_chieu_url") @JsonProperty("tep_bao_cao_luu_chieu_url")
    public String tepBaoCaoLuuChieuUrl;
    @Column(name = "xac_nhan_gvhd") @JsonProperty("xac_nhan_gvhd")
    public Boolean xacNhanGvhd = false;
    @Column(name = "xac_nhan_thu_ky_hd") @JsonProperty("xac_nhan_thu_ky_hd")
    public Boolean xacNhanThuKyHd = false;
    @Column(name = "giao_vu_nhan_luu_chieu") @JsonProperty("giao_vu_nhan_luu_chieu")
    public Boolean giaoVuNhanLuuChieu = false;
    /** Lý do yêu cầu sửa tiếp; có giá trị nghĩa là đang chờ sinh viên nộp lại. */
    @Column(name = "yeu_cau_sua_tiep") @JsonProperty("yeu_cau_sua_tiep")
    public String yeuCauSuaTiep;
}
