// 7 phân hệ: bảng dữ liệu (lấy từ /api/state) và thao tác (mỗi thao tác gọi một API).
// roles: vai trò được thấy thao tác; máy chủ vẫn là nơi kiểm tra quyền.

import { rank } from './rows.js'

const person = (s, id) => s.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id || ''
const topic = (s, id) => s.de_tai?.find((t) => String(t.ma_de_tai) === String(id))
const topicName = (s, id) => topic(s, id)?.ten_de_tai || id
const students = (s, id) => s.nhom_sv?.find((g) => g.ma_nhom === topic(s, id)?.ma_nhom)?.thanh_vien.map((m) => m.ma_sv) || []

// Trưởng bộ môn chỉ lập hội đồng cho đề tài của bộ môn mình.
const inMyDepartment = (s, t) => {
  const dept = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon
  return !dept || s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_bo_mon === dept
}
const label = (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd})`]
const users = (s) => (s.nguoi_dung || []).map(label)
const withRole = (role) => (s) => (s.nguoi_dung || []).filter((u) => u.roles.includes(role)).map(label)
const lecturers = withRole('GV')
const departments = (s) => (s.bo_mon || []).map((b) => [b.ma_bo_mon, b.ten_bo_mon])
const groups = (s) => (s.nhom_sv || []).map((g) => [String(g.ma_nhom), g.ten_nhom])
const topics = (s) => (s.de_tai || []).map((t) => [String(t.ma_de_tai), t.ten_de_tai])
const councils = (s) => (s.hoi_dong || []).map((h) => [String(h.ma_hd), `${h.ten_hd} (${h.loai_hd})`])
const councilTopics = (s, v) => (s.phan_bo_de_tai_hoi_dong || []).filter((p) => String(p.ma_hd) === v.hd).map((p) => [String(p.ma_de_tai), topicName(s, p.ma_de_tai)])

const F = (name, text, more = {}) => ({ name, label: text, required: true, ...more })
const Opt = (name, text, more = {}) => F(name, text, { required: false, ...more })
const Sel = (name, text, options, more = {}) => F(name, text, { type: 'select', options, ...more })
const num = (name, text) => F(name, text, { type: 'number' })
const fixed = (list) => () => list
const roleList = fixed(['ADMIN', 'BCN', 'GVU', 'TBM', 'GV', 'SV'].map((r) => [r, r]))
const pickTopic = Sel('id', 'Đề tài', topics)
const approve = (text = 'Quyết định', more = {}) => F('approve', text, { type: 'bool', ...more })
// bỏ khóa chỉ dùng để dựng đường dẫn khỏi nội dung gửi đi
const without = (...keys) => (v) => Object.fromEntries(Object.entries(v).filter(([k]) => !keys.includes(k)))
const empty = () => ({})
// gom các ô "tiền tố:mã" thành đối tượng {mã: giá trị}
const collect = (v, prefix) => Object.fromEntries(Object.entries(v).filter(([k]) => k.startsWith(prefix)).map(([k, x]) => [k.slice(prefix.length), x]))
const perStudent = (s, id, prefix, text) => students(s, id).map((sv) => num(prefix + sv, `${text}: ${person(s, sv)}`))

const DEADLINES = [['han_nop_don_bm01', 'Nộp đơn BM-01'], ['han_dang_ky_nhom', 'Đăng ký nhóm'], ['han_nop_de_cuong', 'Nộp đề cương'], ['han_doi_de_tai', 'Đổi đề tài'], ['han_nop_bc1', 'Nộp BC1'], ['han_nop_bc2', 'Nộp BC2'], ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'], ['han_bao_ve', 'Bảo vệ'], ['han_chinh_sua_bm11', 'Chỉnh sửa BM-11']]

const topicTable = { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['GVHD', (r) => r.gvhd], ['Trạng thái', 'trang_thai_de_tai']] }

export const MODULES = [
  {
    name: 'Quản trị hệ thống',
    tables: [
      { title: 'Tài khoản', kind: 'user', roles: ['ADMIN'], rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Vai trò', (r) => r.roles.join(', ')], ['Bộ môn', 'ma_bo_mon'], ['Khóa', 'trang_thai_khoa']] },
      { title: 'Đợt đồ án', roles: ['ADMIN', 'BCN', 'GVU', 'TBM'], rows: (s) => s.dot, cols: [['Mã đợt', 'ma_dot'], ['Năm học', 'nam_hoc'], ['Bắt đầu', 'ngay_bat_dau'], ['Kết thúc', 'ngay_ket_thuc'], ['Hiện tại', 'la_dot_hien_tai'], ['Số nhóm', (r) => r.thong_ke.so_nhom], ['Số đề tài', (r) => r.thong_ke.so_de_tai]] },
      { title: 'Nhật ký hệ thống', roles: ['ADMIN'], rows: (s) => s.nhat_ky_he_thong, cols: [['Thời gian', 'thoi_gian'], ['Người dùng', 'ma_nd'], ['Hành động', 'hanh_dong'], ['Bản ghi', 'ma_ban_ghi']] },
    ],
    actions: [
      { title: 'Mở đợt đồ án mới', roles: ['GVU'], path: () => '/admin/cohorts', fields: [F('nam_hoc', 'Năm học (ví dụ 2026-2027)'), F('ngay_bat_dau', 'Ngày bắt đầu', { type: 'date' }), F('ngay_ket_thuc', 'Ngày kết thúc', { type: 'date' })] },
      { title: 'Đặt mốc hạn của đợt hiện tại', roles: ['GVU'], path: () => '/admin/cohort', fields: DEADLINES.map(([n, l]) => Opt(n, l, { type: 'date' })) },
      { title: 'Cấu hình trọng số điểm', roles: ['ADMIN'], path: () => '/admin/cohort', fields: ['a11', 'a12', 'a13', 'a14', 'a22'].map((k) => num(k, `Trọng số ${k.toUpperCase()} (0 đến 1)`)), body: (v) => ({ cau_hinh_trong_so_json: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, Number(x)])) }) },
      { title: 'Tạo tài khoản', roles: ['ADMIN'], path: () => '/admin/users', fields: [F('ma_nd', 'Mã người dùng'), F('ho_ten', 'Họ tên'), F('email', 'Email', { type: 'email' }), Opt('password', 'Mật khẩu (để trống: mặc định)', { type: 'password' }), Opt('roles', 'Vai trò', { type: 'multi', options: roleList }), Opt('ma_bo_mon', 'Bộ môn', { type: 'select', options: departments })] },
      { title: 'Nhập tài khoản từ danh sách', roles: ['ADMIN'], path: () => '/admin/users-import', fields: [F('csv', 'Mỗi dòng: mã, họ tên, email, vai trò, mã bộ môn', { type: 'textarea' })], body: (v) => ({ rows: v.csv.split('\n').filter((l) => l.trim()).map((l) => { const [ma_nd = '', ho_ten = '', email = '', roles = 'SV', ma_bo_mon = ''] = l.split(',').map((x) => x.trim()); return { ma_nd, ho_ten, email, roles, ma_bo_mon } }) }) },
      { title: 'Cập nhật hồ sơ', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/update`, fields: [Sel('id', 'Tài khoản', users), Opt('ho_ten', 'Họ tên'), Opt('email', 'Email'), Opt('ma_bo_mon', 'Bộ môn', { type: 'select', options: departments })], body: (v) => Object.fromEntries(Object.entries(v).filter(([k, x]) => k !== 'id' && x)) },
      { title: 'Phân vai trò', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/roles`, fields: [Sel('id', 'Tài khoản', users), Opt('roles', 'Vai trò', { type: 'multi', options: roleList })], body: without('id') },
      { title: 'Khóa hoặc mở khóa tài khoản', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/toggle-lock`, fields: [Sel('id', 'Tài khoản', users)], body: empty },
      { title: 'Đặt lại mật khẩu', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/reset-password`, fields: [Sel('id', 'Tài khoản', users), Opt('new_password', 'Mật khẩu mới (để trống: sinh ngẫu nhiên)', { type: 'password' })], body: without('id') },
    ],
  },
  {
    name: 'Đăng ký đề tài',
    tables: [
      { title: 'Đơn BM-01', kind: 'bm01', rows: (s) => s.don_bm01, cols: [['Sinh viên', 'ma_sv'], ['GVHD dự kiến', 'ma_gvhd_du_kien'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai']] },
      { title: 'Nhóm sinh viên', kind: 'group', rows: (s) => s.nhom_sv, cols: [['Tên nhóm', 'ten_nhom'], ['Thành viên', (r) => r.thanh_vien.map((m) => m.ma_sv).join(', ')], ['Nguyện vọng', (r) => r.nguyen_vong.map((n) => n.ma_gv).join(', ')], ['GVHD', 'ma_gvhd'], ['GVHD chờ duyệt', 'ma_gvhd_de_xuat'], ['Trạng thái', 'trang_thai_nhom']] },
      { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['Loại', 'loai_hoc_phan'], ['Trùng (%)', 'ty_le_trung_ai'], ['Trạng thái', 'trang_thai_de_tai']] },
      { title: 'Yêu cầu đổi tên đề tài', kind: 'rename', rows: (s) => s.yeu_cau_doi_de_tai, cols: [['Tên cũ', 'ten_cu'], ['Tên mới', 'ten_moi'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai']] },
    ],
    actions: [
      { title: 'Nộp đơn đăng ký BM-01', roles: ['SV'], path: () => '/bm01', fields: [F('ly_do', 'Lý do', { type: 'textarea' }), Opt('ma_gvhd_du_kien', 'Giảng viên dự kiến', { type: 'select', options: lecturers })] },
      { title: 'Duyệt đơn BM-01', roles: ['GV', 'BCN'], path: (v) => `/bm01/${v.id}/decide`, fields: [Sel('id', 'Đơn', (s) => (s.don_bm01 || []).map((d) => [String(d.ma_bm01), `${person(s, d.ma_sv)} (${d.trang_thai})`])), approve()], body: without('id') },
      { title: 'Lập nhóm và đăng ký nguyện vọng', roles: ['SV'], path: () => '/groups', fields: [F('ten_nhom', 'Tên nhóm'), Opt('members', 'Thành viên cùng nhóm', { type: 'multi', options: (s) => (s.sv_chua_co_nhom || []).map(label) }), Sel('ma_bo_mon', 'Bộ môn', departments), Sel('nv1', 'Nguyện vọng 1', lecturers), Opt('nv2', 'Nguyện vọng 2', { type: 'select', options: lecturers })] },
      { title: 'Rời nhóm hoặc gỡ thành viên', roles: ['SV', 'BCN'], path: (v) => `/groups/${v.id}/remove-member`, fields: (s) => [Sel('id', 'Nhóm', groups), ...(s.activeRole === 'BCN' ? [Sel('ma_sv', 'Sinh viên', withRole('SV'))] : [])], body: without('id') },
      { title: 'Định mức hướng dẫn của bộ môn', roles: ['TBM', 'BCN'], path: () => '/quota', fields: [Sel('ma_bo_mon', 'Bộ môn', departments), num('value', 'Số nhóm tối đa mỗi giảng viên')] },
      { title: 'Phân công giảng viên hướng dẫn', roles: ['TBM'], path: (v) => `/groups/${v.id}/assign-gvhd`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_gvhd', 'Giảng viên', lecturers), Opt('ly_do', 'Lý do (khi đổi người hướng dẫn)')], body: without('id') },
      { title: 'Duyệt phân công GVHD', roles: ['BCN'], path: (v) => `/groups/${v.id}/decide-gvhd`, fields: [Sel('id', 'Nhóm', (s) => (s.nhom_sv || []).filter((g) => g.ma_gvhd_de_xuat).map((g) => [String(g.ma_nhom), `${g.ten_nhom} (${person(s, g.ma_gvhd_de_xuat)})`])), approve('Quyết định', { yes: 'Duyệt', no: 'Trả lại' })], body: without('id') },
      { title: 'Kiểm tra trùng đề tài', check: true, roles: ['SV', 'GV', 'BCN'], path: () => '/topics/check-similarity', fields: [F('ten_de_tai', 'Tên đề tài')] },
      { title: 'Đăng ký đề tài và nộp đề cương', roles: ['SV'], path: () => '/topics', fields: [F('ten_de_tai', 'Tên đề tài'), Sel('loai_hoc_phan', 'Loại', fixed([['DATN', 'Đồ án'], ['KLTN', 'Khóa luận']])), F('de_cuong_bm03_url', 'Đề cương BM-03')] },
      { title: 'Duyệt đề cương', roles: ['GV'], path: (v) => `/topics/${v.id}/approve-outline`, fields: (s, v) => [pickTopic, approve('Quyết định', { no: 'Yêu cầu sửa' }), ...(v.approve === '1' ? perStudent(s, v.id, 'a12:', 'Điểm đề cương') : [Opt('ly_do', 'Lý do cần sửa', { type: 'textarea' })])], body: (v) => ({ approve: v.approve, ly_do: v.ly_do, a12_scores: collect(v, 'a12:') }) },
      { title: 'Nộp lại đề cương', roles: ['SV'], path: (v) => `/topics/${v.id}/resubmit-outline`, fields: [pickTopic, F('de_cuong_bm03_url', 'Đề cương mới')], body: without('id') },
      { title: 'Xin đổi tên đề tài', roles: ['SV'], path: (v) => `/topics/${v.id}/rename`, fields: [pickTopic, F('ten_moi', 'Tên mới'), F('ly_do', 'Lý do', { type: 'textarea' })], body: without('id') },
      { title: 'Duyệt đổi tên đề tài', roles: ['GV', 'BCN'], path: (v) => `/renames/${v.id}/decide`, fields: [Sel('id', 'Yêu cầu', (s) => (s.yeu_cau_doi_de_tai || []).map((y) => [String(y.ma_yc), `${y.ten_moi} (${y.trang_thai})`])), approve()], body: without('id') },
    ],
  },
  {
    name: 'Thực hiện đề tài',
    tables: [
      topicTable,
      { title: 'Sản phẩm đã nộp', rows: (s) => s.nop_san_pham_dot, cols: [['Đề tài', 'ma_de_tai'], ['Mốc', 'moc_tien_do'], ['Tuần', 'tuan_thu'], ['Báo cáo', 'tep_bao_cao_url'], ['Nhận xét', 'nhan_xet_gvhd'], ['Xác nhận', 'gvhd_xac_nhan_gate']] },
    ],
    actions: [
      { title: 'Nộp tiến độ, BC1, BC2', roles: ['SV'], path: (v) => `/topics/${v.id}/progress`, fields: [pickTopic, Sel('moc_tien_do', 'Mốc', fixed([['TUAN_BM04', 'Tiến độ tuần'], ['BC1', 'Báo cáo giữa kỳ (BC1)'], ['BC2', 'Báo cáo chuyên môn (BC2)']])), num('tuan_thu', 'Tuần thứ'), F('tep_bao_cao_url', 'Báo cáo'), Opt('tep_source_url', 'Mã nguồn')], body: without('id') },
      { title: 'Xác nhận tiến độ, chấm BC1 và BC2', roles: ['GV'], path: (v) => `/topics/${v.id}/gate`, fields: (s, v) => [pickTopic, Sel('moc', 'Mốc', fixed([['TUAN_BM04', 'Tiến độ tuần'], ['BC1', 'BC1'], ['BC2', 'BC2']])), ...(v.moc === 'TUAN_BM04' ? [approve('Tiến độ', { yes: 'Đúng tiến độ', no: 'Chưa đúng tiến độ' })] : []), ...perStudent(s, v.id, 'd:', 'Điểm'), Opt('nhan_xet', 'Nhận xét', { type: 'textarea' })], body: (v) => ({ moc: v.moc, approve: v.approve, nhan_xet: v.nhan_xet, scores: collect(v, 'd:') }) },
      { title: 'Giáo vụ ký nhận hồ sơ báo cáo', roles: ['GVU'], path: (v) => `/topics/${v.id}/gvu-bc`, fields: [pickTopic, Sel('bc', 'Đợt báo cáo', fixed([['1', 'BC1'], ['2', 'BC2']]))], body: without('id') },
    ],
  },
  {
    name: 'Xét bảo vệ',
    tables: [
      topicTable,
      { title: 'Hồ sơ bảo vệ BM-09', rows: (s) => s.ho_so_bao_ve_bm09, cols: [['Đề tài', 'ma_de_tai'], ['Báo cáo', 'bao_cao_url'], ['Mã nguồn', 'source_code_url'], ['Đủ điều kiện', 'du_dieu_kien_ho_so']] },
      { title: 'Phiếu nhận xét BM-07, BM-08', rows: (s) => s.nhan_xet_bm07_bm08, cols: [['Đề tài', 'ma_de_tai'], ['Loại phiếu', 'loai_phieu'], ['Nội dung', 'noi_dung_nhan_xet'], ['Cho bảo vệ', 'ket_luan_cho_bao_ve']] },
    ],
    actions: [
      { title: 'Đăng ký bảo vệ', roles: ['SV'], path: (v) => `/topics/${v.id}/register-defense`, fields: [pickTopic], body: empty },
      { title: 'Giảng viên cho phép bảo vệ', roles: ['GV'], path: (v) => `/topics/${v.id}/defense-permit`, fields: [pickTopic, approve()], body: without('id') },
      { title: 'Nộp hồ sơ bảo vệ BM-09', roles: ['SV'], path: (v) => `/topics/${v.id}/bm09`, fields: [pickTopic, Opt('bm02_url', 'Phiếu BM-02'), F('bao_cao_url', 'Báo cáo'), Opt('tom_tat_url', 'Bản tóm tắt'), Opt('slide_url', 'Slide'), F('source_code_url', 'Mã nguồn')], body: without('id') },
      { title: 'Giáo vụ xác nhận hồ sơ', roles: ['GVU'], path: (v) => `/topics/${v.id}/bm09/verify`, fields: [pickTopic], body: empty },
      { title: 'Phân công phản biện', roles: ['TBM', 'BCN'], path: (v) => `/topics/${v.id}/gvpb`, fields: [pickTopic, Sel('ma_gv', 'Giảng viên phản biện', lecturers)], body: without('id') },
      { title: 'Lập phiếu nhận xét và chấm điểm', roles: ['GV'], path: (v) => `/topics/${v.id}/reviews`, fields: (s, v) => [pickTopic, Sel('loai_phieu', 'Loại phiếu', fixed([['BM07_GVHD', 'BM-07 (hướng dẫn)'], ['BM08_GVPB', 'BM-08 (phản biện)']])), F('noi_dung_nhan_xet', 'Nhận xét', { type: 'textarea' }), Opt('cau_hoi', 'Câu hỏi phản biện (mỗi dòng một câu)', { type: 'textarea' }), approve('Kết luận', { yes: 'Cho bảo vệ', no: 'Không cho bảo vệ' }), ...(v.loai_phieu === 'BM07_GVHD' ? [...perStudent(s, v.id, 'a11:', 'A11'), ...perStudent(s, v.id, 'a22:', 'A22')] : v.loai_phieu ? perStudent(s, v.id, 'pb:', 'Điểm phản biện') : [])], body: (v, s) => ({ loai_phieu: v.loai_phieu, noi_dung_nhan_xet: v.noi_dung_nhan_xet, ket_luan_cho_bao_ve: v.approve, cau_hoi_phan_bien: (v.cau_hoi || '').split('\n').filter(Boolean), diem_hd: Object.fromEntries(students(s, v.id).map((sv) => [sv, { a11: v['a11:' + sv], a22: v['a22:' + sv] }])), diem_pb: collect(v, 'pb:') }) },
    ],
  },
  {
    name: 'Hội đồng',
    tables: [
      { title: 'Danh sách hội đồng', kind: 'council', rows: (s) => s.hoi_dong, cols: [['Tên', 'ten_hd'], ['Loại', 'loai_hd'], ['Ca họp', 'ca_hop'], ['Phòng', 'phong_hoc'], ['Thành viên', (r) => r.members], ['Trạng thái', 'trang_thai']] },
      { title: 'Đề tài trong hội đồng', kind: 'slot', rows: (s) => s.phan_bo_de_tai_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Thứ tự', 'thu_tu_bao_cao']] },
      { title: 'Biên bản', rows: (s) => s.bien_ban_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Yêu cầu chỉnh sửa', 'yeu_cau_chinh_sua'], ['Đã đối chiếu', 'giao_vu_doi_chieu_ban_cung']] },
    ],
    actions: [
      { title: 'Lập hội đồng', roles: ['TBM'], path: () => '/councils', fields: [F('ten_hd', 'Tên hội đồng'), Sel('loai_hd', 'Loại', fixed([['BAO_VE', 'Bảo vệ'], ['BC1', 'BC1'], ['BC2', 'BC2']])), F('ca_hop', 'Ngày giờ họp', { type: 'datetime-local' }), Opt('de_tai_ids', 'Đề tài đủ điều kiện (chọn loại hội đồng trước)', { type: 'multi', options: (s, v) => (s.de_tai || []).filter((t) => rank(t) === { BC1: 2, BC2: 3, BAO_VE: 5 }[v.loai_hd] && inMyDepartment(s, t)).map((t) => [String(t.ma_de_tai), t.ten_de_tai]) }), Sel('chu_tich', 'Chủ tịch', lecturers), Sel('thu_ky', 'Thư ký', lecturers), Sel('uy_vien', 'Ủy viên 1', lecturers), Opt('uv2', 'Ủy viên 2', { type: 'select', options: lecturers }), Opt('uv3', 'Ủy viên 3', { type: 'select', options: lecturers })], body: (v) => ({ ten_hd: v.ten_hd, loai_hd: v.loai_hd, ca_hop: v.ca_hop, de_tai_ids: v.de_tai_ids, thanh_vien: [['CHU_TICH', v.chu_tich], ['THU_KY', v.thu_ky], ['UY_VIEN', v.uy_vien], ['UY_VIEN', v.uv2], ['UY_VIEN', v.uv3]].filter(([, gv]) => gv).map(([vai_tro_hd, ma_gv]) => ({ ma_gv, vai_tro_hd })) }) },
      { title: 'Phê duyệt hội đồng', roles: ['BCN'], path: (v) => `/councils/${v.id}/decide`, fields: [Sel('id', 'Hội đồng', councils), approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa' })], body: without('id') },
      { title: 'Công bố lịch hội đồng', roles: ['GVU'], path: (v) => `/councils/${v.id}/publish`, fields: [Sel('id', 'Hội đồng', councils)], body: without('id') },
      { title: 'Xếp phòng', roles: ['GVU'], path: (v) => `/councils/${v.id}/room`, fields: [Sel('id', 'Hội đồng', councils), F('phong_hoc', 'Phòng học')], body: without('id') },
      {
        title: 'Thư ký nhập điểm và biên bản',
        roles: ['GV'],
        path: (v) => `/councils/${v.hd}/topics/${v.topic}/scores`,
        fields: (s, v) => {
          const board = s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.thanh_vien || []
          const present = students(s, v.topic).filter((sv) => !v.vang?.includes(sv))
          return [
            Sel('hd', 'Hội đồng', councils),
            Sel('topic', 'Đề tài', councilTopics),
            Opt('vang', 'Sinh viên vắng bảo vệ', { type: 'multi', options: () => students(s, v.topic).map((sv) => [sv, person(s, sv)]) }),
            ...present.flatMap((sv) => board.map((m) => num(`d:${sv}|${m.ma_gv}`, `${person(s, sv)}, điểm của ${person(s, m.ma_gv)}`))),
            Opt('noi_dung_hoi_dap', 'Nội dung hỏi đáp', { type: 'textarea' }),
            Opt('yeu_cau_chinh_sua', 'Yêu cầu chỉnh sửa', { type: 'textarea' }),
          ]
        },
        body: (v) => {
          const scores = {}
          Object.entries(collect(v, 'd:')).forEach(([k, x]) => { const [sv, gv] = k.split('|'); (scores[sv] ||= {})[gv] = x })
          return { scores, vang_bao_ve: Object.fromEntries((v.vang || []).map((sv) => [sv, true])), noi_dung_hoi_dap: v.noi_dung_hoi_dap, yeu_cau_chinh_sua: v.yeu_cau_chinh_sua }
        },
      },
      { title: 'Giáo vụ đối chiếu biên bản', roles: ['GVU'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/verify-hardcopy`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics)], body: empty },
      { title: 'Hoãn bảo vệ', roles: ['BCN'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/postpone`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), F('ly_do', 'Lý do')], body: without('hd', 'topic') },
    ],
  },
  {
    name: 'Điểm',
    tables: [
      topicTable,
      { title: 'Điểm học phần', rows: (s) => s.diem_hoc_phan_sv, cols: [['Đề tài', 'ma_de_tai'], ['Sinh viên', 'ma_sv'], ['A11', 'a11_5'], ['A12', 'a12_10'], ['A13', 'a13_15'], ['A14', 'a14_15'], ['A22', 'a22_55'], ['Tổng kết', 'diem_tong_ket'], ['Khóa sổ', 'da_khoa_so_hoc_phan']] },
      { title: 'Chỉnh sửa sau bảo vệ BM-11', kind: 'bm11', rows: (s) => s.xac_nhan_chinh_sua_bm11, cols: [['Đề tài', 'ma_de_tai'], ['Nội dung đã sửa', 'noi_dung_da_sua'], ['GVHD', 'xac_nhan_gvhd'], ['Thư ký', 'xac_nhan_thu_ky_hd'], ['Giáo vụ', 'giao_vu_nhan_luu_chieu']] },
    ],
    actions: [
      { title: 'Nộp bản chỉnh sửa BM-11', roles: ['SV'], path: (v) => `/topics/${v.id}/bm11`, fields: [pickTopic, F('noi_dung_da_sua', 'Giải trình chỉnh sửa', { type: 'textarea' }), F('tep_bao_cao_luu_chieu_url', 'Bản lưu chiểu')], body: without('id') },
      { title: 'Ký xác nhận BM-11', roles: ['GV', 'GVU'], path: (v) => `/bm11/${v.id}/sign`, fields: (s) => [Sel('id', 'Hồ sơ', () => (s.xac_nhan_chinh_sua_bm11 || []).map((x) => [String(x.ma_bm11), topicName(s, x.ma_de_tai)])), Sel('who', 'Ký với tư cách', fixed(s.activeRole === 'GVU' ? [['gvu', 'Giáo vụ nhận lưu chiểu']] : [['gvhd', 'Giảng viên hướng dẫn'], ['tk', 'Thư ký hội đồng']]))], body: without('id') },
      { title: 'Khóa sổ học phần', roles: ['GVU'], path: (v) => `/topics/${v.id}/lock-grades`, fields: [pickTopic], body: empty },
    ],
  },
  {
    name: 'Hỗ trợ tra cứu',
    tables: [
      { title: 'Kho đề tài đã hoàn thành', search: true, rows: (s) => s.archive, cols: [['Tên đề tài', 'ten_de_tai'], ['Năm học', 'nam_hoc'], ['Loại', 'loai_hoc_phan'], ['Giảng viên hướng dẫn', 'gvhd']] },
      { title: 'Người dùng', rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Học vị', 'hoc_vi'], ['Lớp', 'lop_hanh_chinh']] },
      { title: 'Lịch sử tài liệu', rows: (s) => s.lich_su_tai_lieu, cols: [['Đề tài', 'ma_de_tai'], ['Loại', 'loai_tai_lieu'], ['Phiên bản', 'phien_ban'], ['Tệp', 'tep_url']] },
    ],
    actions: [],
  },
]
