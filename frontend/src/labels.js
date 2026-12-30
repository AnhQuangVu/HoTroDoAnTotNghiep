// bỏ dấu và hoa thường, để tìm kiếm và so tên
export const fold = (x) => String(x ?? '').normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase()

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
  HET_DE_TAI: ['Không còn đề tài', 'slate'], CHO_KHOA_DUYET: ['Chờ Khoa duyệt đề tài', 'amber'], KHONG_DU_DK: ['Không đủ điều kiện', 'red'], KHONG_DAT: ['Không đạt', 'red'],
  CHO_RA_SOAT: ['Chờ rà soát', 'amber'], THOI_LAM: ['Thôi làm đồ án', 'slate'], DA_KHEP: ['Không cần xét nữa', 'slate'], HOI_DONG_HOAN: ['Buổi họp đã hoãn', 'slate'], DU_DK: ['Đủ điều kiện', 'blue'], DAT: ['Đạt', 'green'],
  BM07_GVHD: ['Nhận xét hướng dẫn', 'slate'], BM08_GVPB: ['Nhận xét phản biện', 'slate'], TUAN_BM04: ['Tiến độ tuần', 'slate'],
  BC1: ['Báo cáo giữa kỳ (BC1)', 'blue'], BC2: ['Báo cáo chuyên môn (BC2)', 'purple'],
  BAO_VE: ['Bảo vệ', 'blue'], CHO_BAO_VE: ['Chờ bảo vệ', 'amber'], DA_DUYET: ['Đã duyệt', 'green'], DONG_Y: ['Đồng ý', 'green'], TU_CHOI: ['Từ chối', 'red'],
  CHO_PHAN_CONG: ['Chờ phân công', 'amber'], DA_PHAN_CONG: ['Đã phân công', 'green'],
  DATN: ['Đồ án (ĐATN)', 'blue'], KLTN: ['Khóa luận (KLTN)', 'purple'],
}

const AUDIT_LABELS = {
  CHAN_SUA_SAU_KHOA_SO: 'Chặn sửa điểm sau khóa sổ', GV_Y_KIEN_BM01: 'Giảng viên cho ý kiến đơn xét riêng', DUYET_BM01: 'Duyệt đơn xét riêng',
  TU_CHOI_BM01: 'Từ chối đơn xét riêng', TBM_PHAN_CONG_GVHD: 'Đề xuất giảng viên hướng dẫn', BCN_KHONG_DUYET_GVHD: 'Trả lại đề xuất giảng viên hướng dẫn',
  RUT_KHOI_NHOM: 'Rời nhóm hoặc gỡ thành viên', THEM_THANH_VIEN_NHOM: 'Thêm thành viên nhóm', DUYET_BM03_CHAM_A12: 'Duyệt đề cương', CHAM_DIEM_DE_CUONG: 'Chấm điểm đề cương',
  TU_CHOI_YEU_CAU_SUA_BM03: 'Yêu cầu sửa đề cương', BCN_DUYET_SV: 'Duyệt sinh viên đủ điều kiện', BCN_DUYET_DS_DU_DIEU_KIEN: 'Duyệt tất cả đủ điều kiện',
  DOI_CHIEU_TU_DONG: 'Đối chiếu tự động 4 điều kiện', NOP_LAI_DE_CUONG_BM03: 'Nộp lại đề cương', GHI_PHIEU_CHAM_CA_NHAN: 'Ghi phiếu chấm cá nhân',
  NHAP_DIEM_HOI_DONG: 'Nhập điểm hội đồng và biên bản', CHU_TICH_KY_BIEN_BAN: 'Chủ tịch ký biên bản', DOI_CHIEU_BAN_CUNG: 'Đối chiếu biên bản bản cứng',
  NOP_BM11_QT15: 'Nộp bản chỉnh sửa sau bảo vệ', NHAN_LUU_CHIEU: 'Nhận quyển lưu chiểu', KY_BM11_GVHD: 'Người hướng dẫn ký bản chỉnh sửa',
  KY_BM11_TK: 'Thư ký ký bản chỉnh sửa', BCN_KY_BANG_DIEM: 'Ký duyệt bảng điểm', THAY_DOI_THANH_VIEN_HOI_DONG: 'Đổi thành viên hội đồng', KHEP_DON_XET_RIENG: 'Đơn xét riêng không cần xét nữa', HOAN_HOP_HOI_DONG: 'Hoãn phần họp của một đề tài', XAC_NHAN_LAI_BAN_SUA: 'Bản chỉnh sửa phải ký lại',
  YEU_CAU_SUA_HOI_DONG: 'Yêu cầu sửa hội đồng', XEP_PHONG: 'Xếp phòng hội đồng', CONG_BO_LICH_HOI_DONG: 'Công bố lịch hội đồng',
  NHAP_NGUOI_DUNG: 'Nhập danh sách tài khoản', CAP_VAI_TRO_RBAC: 'Phân quyền người dùng', KHOA_TAI_KHOAN: 'Khóa tài khoản',
  MO_KHOA_TAI_KHOAN: 'Mở khóa tài khoản', CAP_NHAT_NGUOI_DUNG: 'Cập nhật hồ sơ', CHAN_SUA_TRONG_SO_SAU_KHOA_SO: 'Chặn sửa trọng số sau khóa sổ',
  XIN_DOI_TEN_DE_TAI: 'Đề nghị đổi tên đề tài', GVHD_DUYET_DOI_TEN: 'Người hướng dẫn duyệt đổi tên', KHOA_DUYET_DOI_TEN: 'Khoa duyệt đổi tên đề tài',
  NOP_SAN_PHAM_DOT: 'Nộp bài tiến độ, BC1, BC2', XAC_NHAN_TIEN_DO_TUAN: 'Xác nhận tiến độ tuần', XET_DIEU_KIEN_BC1: 'Xét điều kiện sinh viên tham gia BC1',
  XET_DIEU_KIEN_BC2: 'Xét điều kiện sinh viên tham gia BC2', KY_NHAN_DK_BC1: 'Tiếp nhận hồ sơ báo cáo BC1', KY_NHAN_DK_BC2: 'Tiếp nhận hồ sơ báo cáo BC2',
  TRAO_DOI: 'Trao đổi trong đề tài', GVPB_DUNG_TRO_LY: 'Dùng trợ lý phản biện', GVPB_YEU_CAU_SUA: 'Góp ý phản biện',
  SV_NOP_BAN_SUA_PHAN_BIEN: 'Nộp bản sửa phản biện', GHI_NHAN_DIEU_KIEN_BAO_VE: 'Ghi nhận sức khỏe, kỷ luật, học phí', NOP_PHIEU_TT_DK_BV_QT10: 'Đăng ký bảo vệ',
  GVHD_CHO_DANG_KY_BV: 'Cho phép bảo vệ', NOP_BM09_QT13: 'Nộp hồ sơ bảo vệ', XAC_NHAN_BM09_CHUYEN_QT07: 'Xác nhận hồ sơ bảo vệ',
  TBM_DE_XUAT_GVPB: 'Đề xuất phản biện', BCN_PHE_DUYET_GVPB: 'Duyệt phân công phản biện', BCN_KHONG_DUYET_GVPB: 'Trả lại đề xuất phản biện',
  NOP_BM07: 'Lập phiếu nhận xét hướng dẫn', NOP_BM08: 'Lập phiếu nhận xét phản biện',
  DANG_NHAP: 'Đăng nhập', DANG_XUAT: 'Đăng xuất', DOI_MAT_KHAU: 'Đổi mật khẩu',
  TAO_TAI_KHOAN: 'Tạo tài khoản', NHAP_TAI_KHOAN: 'Nhập danh sách tài khoản', CAP_NHAT_TAI_KHOAN: 'Cập nhật hồ sơ',
  PHAN_VAI_TRO: 'Phân quyền người dùng', KHOA_MO_TAI_KHOAN: 'Khóa hoặc mở khóa tài khoản', DAT_LAI_MAT_KHAU: 'Đặt lại mật khẩu',
  TAO_DOT_MOI: 'Mở đợt đồ án mới', CAP_NHAT_MOC_HAN: 'Cập nhật mốc hạn', CAU_HINH_THAM_SO_JSON: 'Cấu hình tham số đợt',
  DANG_KY_HOC_PHAN: 'Đăng ký làm ĐA/KLTN', DOI_CHIEU_DIEU_KIEN: 'Đối chiếu 4 điều kiện', RA_SOAT_DIEU_KIEN: 'Rà soát điều kiện',
  DUYET_DANH_SACH_SV: 'Duyệt SV đủ điều kiện', NOP_DON_BM01: 'Nộp đơn xét riêng', DUYET_DON_BM01: 'Duyệt đơn xét riêng',
  NHAP_DANH_SACH_DANG_KY: 'Nhập danh sách đăng ký', GUI_TAI_KHOAN_SV: 'Gửi tài khoản cho sinh viên', DOI_NHOM_TRUONG: 'Đổi nhóm trưởng',
  LAP_NHOM: 'Lập nhóm & nguyện vọng', LAP_NHOM_SV: 'Lập nhóm sinh viên', THEM_THANH_VIEN: 'Thêm thành viên nhóm', GO_THANH_VIEN: 'Gỡ thành viên nhóm',
  DE_XUAT_DINH_MUC: 'Đề xuất định mức GVHD', DUYET_DINH_MUC: 'Duyệt định mức GVHD', KHONG_DUYET_DINH_MUC: 'Trả lại định mức GVHD',
  GUI_EMAIL_NHAC_SV: 'Gửi email nhắc sinh viên', YEU_CAU_SUA_TIEP_BM11: 'Yêu cầu sửa tiếp sau bảo vệ',
  GVHD_KHONG_CHO_DANG_KY_BV: 'Chưa duyệt đơn đăng ký bảo vệ', KHOA_KHONG_DUYET_DOI_TEN: 'Không duyệt đổi tên đề tài',
  PHAN_CONG_GVHD_UC09A: 'Phân công GVHD', DUYET_PHAN_CONG_GVHD: 'Duyệt phân công GVHD',
  DANG_KY_BM03: 'Đăng ký đề tài & đề cương', DUYET_DE_CUONG: 'Duyệt đề cương', NOP_LAI_DE_CUONG: 'Nộp lại đề cương',
  PHE_DUYET_DE_TAI: 'Phê duyệt đề tài', YEU_CAU_DOI_TEN: 'Đề nghị đổi tên đề tài', DUYET_DOI_TEN: 'Duyệt đổi tên đề tài',
  NOP_TIEN_DO: 'Nộp sản phẩm tiến độ', GHI_YEU_CAU_MOC: 'Ghi yêu cầu theo mốc', XAC_NHAN_GATE: 'Đánh giá / Xác nhận tiến độ',
  GHI_SO_THEO_DOI: 'Ghi sổ theo dõi', KY_NHAN_BC: 'Giáo vụ ký nhận BC',
  DANG_KY_BAO_VE: 'Đăng ký bảo vệ', CHO_PHEP_BAO_VE: 'Cho phép bảo vệ', NOP_HO_SO_BM09: 'Nộp hồ sơ bảo vệ',
  XAC_NHAN_HO_SO_BM09: 'Xác nhận hồ sơ bảo vệ', PHAN_CONG_GVPB: 'Phân công phản biện', DUYET_GVPB: 'Duyệt phản biện',
  GOP_Y_PHAN_BIEN: 'Góp ý phản biện', TRA_LOI_PHAN_BIEN: 'Nộp bản sửa phản biện', LAP_PHIEU_NHAN_XET: 'Lập phiếu nhận xét & chấm điểm',
  LAP_HOI_DONG: 'Lập hội đồng', SUA_THANH_VIEN_HD: 'Đổi thành viên hội đồng', PHE_DUYET_HOI_DONG: 'Phê duyệt hội đồng',
  XEP_PHONG_HD: 'Xếp phòng hội đồng', CONG_BO_LICH_HD: 'Công bố lịch hội đồng', HOAN_BAO_VE: 'Hoãn bảo vệ',
  NOP_DON_HOAN_BAO_VE: 'Nộp đơn xin hoãn bảo vệ', DUYET_DON_HOAN_BAO_VE: 'Đồng ý đơn xin hoãn bảo vệ', TU_CHOI_DON_HOAN_BAO_VE: 'Từ chối đơn xin hoãn bảo vệ',
  CHAM_DIEM_CA_NHAN: 'Chấm điểm cá nhân HĐ', NHAP_DIEM_BIEN_BAN: 'Nhập điểm và lập biên bản hội đồng',
  KY_CHOT_BIEN_BAN: 'Ký xác nhận biên bản hội đồng', DOI_CHIEU_BIEN_BAN: 'Đối chiếu biên bản cứng',
  NOP_CHINH_SUA_BM11: 'Nộp bản chỉnh sửa sau bảo vệ', KY_XAC_NHAN_BM11: 'Ký xác nhận chỉnh sửa',
  KY_BANG_DIEM: 'Ký duyệt bảng điểm', KHOA_SO_HOC_PHAN: 'Khóa sổ học phần',
  KET_LUAN_KHONG_DU_DK: 'Kết luận không đủ điều kiện bảo vệ', KET_LUAN_KHONG_CHO_BAO_VE: 'Kết luận không cho bảo vệ',
  YEU_CAU_BO_SUNG_HO_SO: 'Yêu cầu bổ sung hồ sơ bảo vệ', YEU_CAU_BO_SUNG_BC1: 'Yêu cầu bổ sung báo cáo BC1', YEU_CAU_BO_SUNG_BC2: 'Yêu cầu bổ sung báo cáo BC2',
  GHI_NHAN_SAI_LECH: 'Ghi nhận sai lệch biên bản giấy', GIAI_THE_NHOM: 'Giải thể nhóm', RUT_DE_TAI_DUNG: 'Rút đề tài đã dừng khỏi buổi họp', THOI_LAM_DO_AN: 'Ghi nhận thôi làm đồ án',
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
