// Việc đang chờ chính người đăng nhập, kèm hạn của đợt (FR-09.4: nhắc hạn trên màn hình).
// Dùng lại điều kiện của nút trên từng dòng (rows.js), thêm điều kiện "chưa làm".
import { daysUntil } from './due.jsx'
import { ROW_ACTIONS } from './rows.js'

const groupOf = (s, t) => s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)
const topicName = (s, id) => s.de_tai?.find((t) => t.ma_de_tai === id)?.ten_de_tai || ''
const submitted = (s, t, moc) => s.nop_san_pham_dot?.some((n) => n.ma_de_tai === t.ma_de_tai && n.moc_tien_do === moc)
const reviewed = (s, t, type) => s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && n.loai_phieu === type)
const scored = (s, p) => s.bien_ban_hoi_dong?.some((b) => b.ma_hd === p.ma_hd && b.ma_de_tai === p.ma_de_tai)

// [phân hệ, thao tác, việc, dữ liệu, điều kiện chưa làm, cột hạn]
const RULES = [
  ['Đăng ký đề tài', 'Rà soát điều kiện tham gia', 'Rà soát điều kiện tham gia', 'nguoi_dung', (s, u) => u.dk_trang_thai === 'CHO_RA_SOAT', null],
  ['Đăng ký đề tài', 'Phê duyệt đề tài', 'Phê duyệt đề tài', 'de_tai', null, 'han_nop_de_cuong'],
  ['Đăng ký đề tài', 'Duyệt đơn xin điều chỉnh đăng ký', 'Duyệt đơn xin điều chỉnh', 'don_bm01', null, 'han_nop_don_bm01'],
  ['Đăng ký đề tài', 'Phân công giảng viên hướng dẫn', 'Phân công giảng viên hướng dẫn', 'nhom_sv', (s, g) => !g.ma_gvhd && !g.ma_gvhd_de_xuat, 'han_dang_ky_nhom'],
  ['Đăng ký đề tài', 'Duyệt phân công GVHD', 'Duyệt phân công GVHD', 'nhom_sv', null, 'han_dang_ky_nhom'],
  ['Đăng ký đề tài', 'Duyệt đề cương', 'Duyệt đề cương', 'de_tai', null, 'han_nop_de_cuong'],
  ['Đăng ký đề tài', 'Nộp lại đề cương', 'Sửa và nộp lại đề cương', 'de_tai', null, 'han_nop_de_cuong'],
  ['Đăng ký đề tài', 'Duyệt đổi tên đề tài', 'Duyệt đổi tên đề tài', 'yeu_cau_doi_de_tai', null, 'han_doi_de_tai'],
  ['Thực hiện đề tài', 'Xác nhận tiến độ, xét dự BC1 và BC2', 'Xét cho dự BC1', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DANG_THUC_HIEN', 'han_nop_bc1'],
  ['Thực hiện đề tài', 'Xác nhận tiến độ, xét dự BC1 và BC2', 'Xét cho dự BC2', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DA_CHAM_BC1', 'han_nop_bc2'],
  ['Thực hiện đề tài', 'Nộp tiến độ, BC1, BC2', 'Nộp báo cáo giữa kỳ (BC1)', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DU_DK_BC1' && !submitted(s, t, 'BC1'), 'han_nop_bc1'],
  ['Thực hiện đề tài', 'Nộp tiến độ, BC1, BC2', 'Nộp báo cáo chuyên môn (BC2)', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DU_DK_BC2' && !submitted(s, t, 'BC2'), 'han_nop_bc2'],
  ['Xét bảo vệ', 'Đăng ký bảo vệ', 'Đăng ký bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Giảng viên cho phép bảo vệ', 'Xét cho phép bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Nộp hồ sơ đăng ký bảo vệ', 'Nộp hồ sơ đăng ký bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Giáo vụ xác nhận hồ sơ', 'Xác nhận hồ sơ bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Phân công phản biện', 'Phân công phản biện', 'de_tai', (s, t) => !t.ma_gvpb && !(s.activeRole === 'TBM' && t.ma_gvpb_de_xuat), 'han_bao_ve'],
  ['Xét bảo vệ', 'Lập phiếu nhận xét và chấm điểm', 'Viết phiếu nhận xét', 'de_tai', (s, t) => !reviewed(s, t, t.ma_gvpb === s.currentUserId ? 'BM08_GVPB' : 'BM07_GVHD'), 'han_bao_ve'],
  ['Hội đồng', 'Phê duyệt hội đồng', 'Phê duyệt hội đồng', 'hoi_dong', null, 'han_bao_ve'],
  ['Hội đồng', 'Xếp phòng', 'Xếp phòng', 'hoi_dong', (s, h) => h.trang_thai === 'CHO_XEP_PHONG', 'han_bao_ve'],
  ['Hội đồng', 'Công bố lịch hội đồng', 'Công bố lịch hội đồng', 'hoi_dong', (s, h) => h.trang_thai === 'DA_DUYET_CHO_CONG_BO', 'han_bao_ve'],
  ['Hội đồng', 'Thư ký nhập điểm và biên bản', 'Nhập điểm và biên bản', 'phan_bo_de_tai_hoi_dong', (s, p) => !scored(s, p), 'han_bao_ve'],
  ['Hội đồng', 'Chủ tịch ký chốt biên bản', 'Ký chốt biên bản', 'phan_bo_de_tai_hoi_dong', null, 'han_bao_ve'],
  ['Hội đồng', 'Giáo vụ đối chiếu biên bản', 'Đối chiếu biên bản', 'phan_bo_de_tai_hoi_dong', null, 'han_bao_ve'],
  ['Điểm', 'Nộp bản chỉnh sửa sau bảo vệ', 'Nộp bản chỉnh sửa sau bảo vệ', 'de_tai', (s, t) => !s.xac_nhan_chinh_sua_bm11?.some((x) => x.ma_de_tai === t.ma_de_tai), 'han_chinh_sua_bm11'],
  ['Điểm', 'Ký xác nhận chỉnh sửa sau bảo vệ', 'Ký xác nhận chỉnh sửa sau bảo vệ', 'xac_nhan_chinh_sua_bm11', null, 'han_chinh_sua_bm11'],
  ['Điểm', 'Khóa sổ học phần', 'Khóa sổ học phần', 'de_tai', null, null],
]

// allowed(thao tác): vai trò hiện tại có quyền làm thao tác đó không.
export function tasks(state, allowed) {
  if (!state.de_tai) return []
  const out = []
  for (const [module, action, title, key, pending, deadline] of RULES) {
    if (!allowed(action)) continue
    for (const row of state[key] || []) {
      if (!ROW_ACTIONS[action].when(row, state) || (pending && !pending(state, row))) continue
      const t = key === 'de_tai' ? row : null
      const about = t?.ten_de_tai || row.ho_ten || row.ten_nhom || row.ten_hd || row.ten_moi || topicName(state, row.ma_de_tai) || groupOf(state, row)?.ten_nhom || row.ma_sv
      const due = deadline && state.dot_do_an?.[deadline]
      const preset = ROW_ACTIONS[action].preset(row)
      if (action === 'Nộp tiến độ, BC1, BC2') preset.moc_tien_do = deadline === 'han_nop_bc1' ? 'BC1' : 'BC2'
      out.push({ key: JSON.stringify([title, preset]), module, action, title, about, due, days: daysUntil(due), preset })
    }
  }
  // sinh viên chưa có nhóm hoặc chưa đăng ký đề tài: chưa có dòng nào để gắn việc
  if (state.activeRole === 'SV' && state.dot_do_an && !state.de_tai.length) {
    const me = state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)
    const registration = me?.dk_ma_dot === state.dot_do_an.ma_dot ? me.dk_trang_thai : null
    const group = state.nhom_sv?.[0]
    const next = group?.ma_gvhd ? ['Đăng ký đề tài và nộp đề cương', 'han_nop_de_cuong']
      : !group && registration === 'DA_DUYET' ? ['Lập nhóm và đăng ký nguyện vọng', 'han_dang_ky_nhom']
      : !group && !['CHO_RA_SOAT', 'DU_DK'].includes(registration) ? ['Đăng ký làm đồ án, khóa luận', null] : null
    if (next && allowed(next[0])) {
      const [title, deadline] = next
      const due = deadline ? state.dot_do_an[deadline] : null
      out.push({ key: title, module: 'Đăng ký đề tài', action: title, title, due, days: daysUntil(due) })
    }
  }
  return out.sort((a, b) => (a.days ?? 1e9) - (b.days ?? 1e9))
}
