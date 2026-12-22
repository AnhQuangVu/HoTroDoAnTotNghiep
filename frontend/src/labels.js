// Đổi mã trong cơ sở dữ liệu thành chữ dễ đọc, kèm màu của nhãn trạng thái.
export const ROLE_NAMES = { ADMIN: 'Quản trị viên', BCN: 'Ban Chủ nhiệm Khoa', GVU: 'Giáo vụ Khoa', TBM: 'Trưởng bộ môn', GV: 'Giảng viên', SV: 'Sinh viên' }

const BADGES = {
  CHO_GV: ['Chờ giảng viên', 'amber'], CHO_DUYET: ['Chờ duyệt', 'amber'], CHO_GVHD: ['Chờ GVHD', 'amber'], CHO_KHOA: ['Chờ Khoa', 'amber'],
  CHO_SUA_DE_CUONG: ['Chờ sửa đề cương', 'amber'], MOI_DANG_KY: ['Mới đăng ký', 'blue'], DA_PHAN_GVHD: ['Đã phân GVHD', 'blue'],
  DANG_THUC_HIEN: ['Đang thực hiện', 'blue'], DU_DK_BC1: ['Đủ điều kiện BC1', 'blue'], DA_CHAM_BC1: ['Đã chấm BC1', 'purple'],
  DU_DK_BC2: ['Đủ điều kiện BC2', 'blue'], DA_CHAM_BC2: ['Đã chấm BC2', 'purple'], DU_DK_BAO_VE: ['Đủ điều kiện bảo vệ', 'green'],
  DA_BAO_VE_CHO_SUA: ['Đã bảo vệ, chờ sửa', 'amber'], CHO_BAO_VE_LAI: ['Chờ bảo vệ lần 2', 'amber'], HOAN_THANH_LUU_CHIEU: ['Hoàn thành', 'green'],
  CHO_PHE_DUYET: ['Chờ phê duyệt', 'amber'], YEU_CAU_SUA: ['Yêu cầu sửa', 'red'], CHO_XEP_PHONG: ['Chờ xếp phòng', 'blue'], DA_DUYET_CHO_CONG_BO: ['Đã duyệt, chờ công bố', 'blue'],
  DA_CONG_BO: ['Đã công bố', 'green'], DA_NHAP_BIEN_BAN: ['Đã có biên bản', 'purple'], DA_DOI_CHIEU_BAN_CUNG: ['Đã đối chiếu', 'green'],
  CHO_KHOA_DUYET: ['Chờ Khoa duyệt đề tài', 'amber'], KHONG_DU_DK: ['Không đủ điều kiện', 'red'], KHONG_DAT: ['Không đạt', 'red'],
  CHO_RA_SOAT: ['Chờ rà soát', 'amber'], DU_DK: ['Đủ điều kiện', 'blue'], DAT: ['Đạt', 'green'],
  BM07_GVHD: ['Nhận xét hướng dẫn', 'slate'], BM08_GVPB: ['Nhận xét phản biện', 'slate'], TUAN_BM04: ['Tiến độ tuần', 'slate'],
  BC1: ['Báo cáo giữa kỳ (BC1)', 'blue'], BC2: ['Báo cáo chuyên môn (BC2)', 'purple'],
  BAO_VE: ['Bảo vệ', 'blue'], CHO_BAO_VE: ['Chờ bảo vệ', 'amber'], DA_DUYET: ['Đã duyệt', 'green'], DONG_Y: ['Đồng ý', 'green'], TU_CHOI: ['Từ chối', 'red'],
  CHO_PHAN_CONG: ['Chờ phân công', 'amber'], DA_PHAN_CONG: ['Đã phân công', 'green'],
  DATN: ['Đồ án (ĐATN)', 'blue'], KLTN: ['Khóa luận (KLTN)', 'purple'],
}

const AUDIT_LABELS = {
  DANG_NHAP: 'Đăng nhập', DANG_XUAT: 'Đăng xuất', DOI_MAT_KHAU: 'Đổi mật khẩu',
  TAO_TAI_KHOAN: 'Tạo tài khoản', NHAP_TAI_KHOAN: 'Nhập danh sách tài khoản', CAP_NHAT_TAI_KHOAN: 'Cập nhật hồ sơ',
  PHAN_VAI_TRO: 'Phân vai trò', KHOA_MO_TAI_KHOAN: 'Khóa/Mở tài khoản', DAT_LAI_MAT_KHAU: 'Đặt lại mật khẩu',
  TAO_DOT_MOI: 'Mở đợt đồ án mới', CAP_NHAT_MOC_HAN: 'Cập nhật mốc hạn', CAU_HINH_THAM_SO_JSON: 'Cấu hình tham số đợt',
  DANG_KY_HOC_PHAN: 'Đăng ký làm ĐA/KLTN', DOI_CHIEU_DIEU_KIEN: 'Đối chiếu 4 điều kiện', RA_SOAT_DIEU_KIEN: 'Rà soát điều kiện',
  DUYET_DANH_SACH_SV: 'Duyệt SV đủ điều kiện', NOP_DON_BM01: 'Nộp đơn điều chỉnh', DUYET_DON_BM01: 'Duyệt đơn điều chỉnh',
  NHAP_DANH_SACH_DANG_KY: 'Nhập danh sách đăng ký', GUI_TAI_KHOAN_SV: 'Gửi tài khoản cho sinh viên', DOI_NHOM_TRUONG: 'Đổi nhóm trưởng',
  LAP_NHOM: 'Lập nhóm & nguyện vọng', LAP_NHOM_SV: 'Lập nhóm sinh viên', THEM_THANH_VIEN: 'Thêm thành viên nhóm', GO_THANH_VIEN: 'Gỡ thành viên nhóm',
  DE_XUAT_DINH_MUC: 'Đề xuất định mức GVHD', DUYET_DINH_MUC: 'Duyệt định mức GVHD',
  PHAN_CONG_GVHD_UC09A: 'Phân công GVHD', DUYET_PHAN_CONG_GVHD: 'Duyệt phân công GVHD',
  DANG_KY_BM03: 'Đăng ký đề tài & đề cương', DUYET_DE_CUONG: 'Duyệt đề cương', NOP_LAI_DE_CUONG: 'Nộp lại đề cương',
  PHE_DUYET_DE_TAI: 'Phê duyệt đề tài', YEU_CAU_DOI_TEN: 'Xin đổi tên đề tài', DUYET_DOI_TEN: 'Duyệt đổi tên đề tài',
  NOP_TIEN_DO: 'Nộp sản phẩm tiến độ', GHI_YEU_CAU_MOC: 'Ghi yêu cầu theo mốc', XAC_NHAN_GATE: 'Đánh giá / Xác nhận tiến độ',
  GHI_SO_THEO_DOI: 'Ghi sổ theo dõi', KY_NHAN_BC: 'Giáo vụ ký nhận BC',
  DANG_KY_BAO_VE: 'Đăng ký bảo vệ', CHO_PHEP_BAO_VE: 'Cho phép bảo vệ', NOP_HO_SO_BM09: 'Nộp hồ sơ bảo vệ',
  XAC_NHAN_HO_SO_BM09: 'Xác nhận hồ sơ bảo vệ', PHAN_CONG_GVPB: 'Phân công phản biện', DUYET_GVPB: 'Duyệt phản biện',
  GOP_Y_PHAN_BIEN: 'Góp ý phản biện', TRA_LOI_PHAN_BIEN: 'Nộp bản sửa phản biện', LAP_PHIEU_NHAN_XET: 'Lập phiếu nhận xét & chấm điểm',
  LAP_HOI_DONG: 'Lập hội đồng', SUA_THANH_VIEN_HD: 'Đổi thành viên hội đồng', PHE_DUYET_HOI_DONG: 'Phê duyệt hội đồng',
  XEP_PHONG_HD: 'Xếp phòng hội đồng', CONG_BO_LICH_HD: 'Công bố lịch hội đồng', HOAN_BAO_VE: 'Hoãn bảo vệ',
  CHAM_DIEM_CA_NHAN: 'Chấm điểm cá nhân HĐ', NHAP_DIEM_BIEN_BAN: 'Thư ký nhập điểm & biên bản',
  KY_CHOT_BIEN_BAN: 'Ký xác nhận biên bản hội đồng', DOI_CHIEU_BIEN_BAN: 'Đối chiếu biên bản cứng',
  NOP_CHINH_SUA_BM11: 'Nộp bản chỉnh sửa sau bảo vệ', KY_XAC_NHAN_BM11: 'Ký xác nhận chỉnh sửa',
  KY_BANG_DIEM: 'Ký duyệt bảng điểm', KHOA_SO_HOC_PHAN: 'Khóa sổ học phần',
  CHUYEN_VAI_TRO: 'Chuyển vai trò', LAP_HOI_DONG_UC10A: 'Lập hội đồng',
  PHE_DUYET_HOI_DONG_UC10B: 'Phê duyệt hội đồng', XEP_PHONG_CONG_BO: 'Xếp phòng & công bố lịch',
}

export const badge = (v) => BADGES[v]
export const text = (v) => {
  if (v in ROLE_NAMES) return ROLE_NAMES[v]
  if (v in AUDIT_LABELS) return AUDIT_LABELS[v]
  if (typeof v === 'string' && /^[A-Z0-9]+(_[A-Z0-9]+){1,}$/.test(v)) {
    const cleaned = v.replace(/_UC\d+[A-Z]?$/, '')
    if (cleaned in AUDIT_LABELS) return AUDIT_LABELS[cleaned]
  }
  return v
}

// 2026-09-07 → 07/09/2026
export const date = (v) => {
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}:\d{2}))?/.exec(v)
  return m ? `${m[3]}/${m[2]}/${m[1]}${m[4] ? ' ' + m[4] : ''}` : v
}
