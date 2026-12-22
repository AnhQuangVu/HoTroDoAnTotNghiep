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
@Table(name = "nguoi_dung")
public class NguoiDung {
    @Id @Column(name = "ma_nd") @JsonProperty("ma_nd")
    public String maNd;
    @Column(name = "ho_ten") @JsonProperty("ho_ten")
    public String hoTen;
    @Column(name = "email") @JsonProperty("email")
    public String email;
    @JsonIgnore @Column(name = "mat_khau_hash") @JsonProperty("mat_khau_hash")
    public String matKhauHash;
    @Column(name = "ma_bo_mon") @JsonProperty("ma_bo_mon")
    public String maBoMon;
    @Column(name = "hoc_vi") @JsonProperty("hoc_vi")
    public String hocVi;
    @Column(name = "he_dao_tao") @JsonProperty("he_dao_tao")
    public String heDaoTao;
    @Column(name = "lop_hanh_chinh") @JsonProperty("lop_hanh_chinh")
    public String lopHanhChinh;
    @Column(name = "so_tc_tich_luy") @JsonProperty("so_tc_tich_luy")
    public Integer soTcTichLuy;
    @Column(name = "mon_bat_buoc_ok") @JsonProperty("mon_bat_buoc_ok")
    public Boolean monBatBuocOk;
    @Column(name = "consent_nd13") @JsonProperty("consent_nd13")
    public Boolean consentNd13 = false;
    @Column(name = "ngay_xac_nhan_nd13") @JsonProperty("ngay_xac_nhan_nd13")
    public LocalDateTime ngayXacNhanNd13;
    @Column(name = "phai_doi_mat_khau") @JsonProperty("phai_doi_mat_khau")
    public Boolean phaiDoiMatKhau = false;
    @Column(name = "hoc_phi_ok") @JsonProperty("hoc_phi_ok")
    public Boolean hocPhiOk = true;
    @Column(name = "ky_luat_ok") @JsonProperty("ky_luat_ok")
    public Boolean kyLuatOk = true;
    @Column(name = "suc_khoe_ok") @JsonProperty("suc_khoe_ok")
    public Boolean sucKhoeOk = true;
    @Column(name = "dk_ma_dot") @JsonProperty("dk_ma_dot")
    public String dkMaDot;
    @Column(name = "dk_loai_hoc_phan") @JsonProperty("dk_loai_hoc_phan")
    public String dkLoaiHocPhan;
    @Column(name = "dk_trang_thai") @JsonProperty("dk_trang_thai")
    public String dkTrangThai;
    @Column(name = "dk_ghi_chu") @JsonProperty("dk_ghi_chu")
    public String dkGhiChu;
    @Column(name = "ngay_sinh") @JsonProperty("ngay_sinh")
    public LocalDate ngaySinh;
    @Column(name = "so_dien_thoai") @JsonProperty("so_dien_thoai")
    public String soDienThoai;
    @Column(name = "chuyen_nganh") @JsonProperty("chuyen_nganh")
    public String chuyenNganh;
    @Column(name = "dk_mon_chua_hoc") @JsonProperty("dk_mon_chua_hoc")
    public String dkMonChuaHoc;
    @Column(name = "dk_mon_dang_ky") @JsonProperty("dk_mon_dang_ky")
    public String dkMonDangKy;
    @Column(name = "dk_so_truong") @JsonProperty("dk_so_truong")
    public String dkSoTruong;
    @Column(name = "dk_ma_nhom") @JsonProperty("dk_ma_nhom")
    public String dkMaNhom;
    @Column(name = "dk_gvhd_nguyen_vong") @JsonProperty("dk_gvhd_nguyen_vong")
    public String dkGvhdNguyenVong;
    @Column(name = "dk_ten_de_tai") @JsonProperty("dk_ten_de_tai")
    public String dkTenDeTai;
    @Column(name = "trang_thai_khoa") @JsonProperty("trang_thai_khoa")
    public Boolean trangThaiKhoa = false;
}
