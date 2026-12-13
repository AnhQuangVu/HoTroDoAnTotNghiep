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
  BAO_VE: ['Bảo vệ', 'blue'], CHO_BAO_VE: ['Chờ bảo vệ', 'amber'], DA_DUYET: ['Đã duyệt', 'green'], DONG_Y: ['Đồng ý', 'green'], TU_CHOI: ['Từ chối', 'red'],
}

export const badge = (v) => BADGES[v]
export const text = (v) => (v in ROLE_NAMES ? ROLE_NAMES[v] : v)

// 2026-09-07 → 07/09/2026
export const date = (v) => {
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}:\d{2}))?/.exec(v)
  return m ? `${m[3]}/${m[2]}/${m[1]}${m[4] ? ' ' + m[4] : ''}` : v
}
