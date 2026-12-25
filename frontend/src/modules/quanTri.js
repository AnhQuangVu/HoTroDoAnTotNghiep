import { ROLE_NAMES } from '../labels.js'
import { overlapLimits } from '../overlap.js'
import { label, departments, F, Opt, Sel, fixed, without, empty, cohortTable } from './chung.js'

const users = (s) => (s.nguoi_dung || []).map(label)
const roleList = fixed(['ADMIN', 'BCN', 'GVU', 'TBM', 'GV', 'SV'].map((r) => [r, ROLE_NAMES[r] || r]))

// ô chưa sửa không được gửi lên, nên phải ghép với giá trị đang dùng
const rulesNow = (s) => ({
  min_group_members: s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3,
  max_group_members: s.dot_do_an?.cau_hinh_trong_so_json?.max_group_members ?? 5,
  pass_score: s.dot_do_an?.cau_hinh_trong_so_json?.pass_score ?? 4.0,
  max_pdf_mb: s.dot_do_an?.cau_hinh_trong_so_json?.max_pdf_mb ?? 50,
  max_zip_mb: s.dot_do_an?.cau_hinh_trong_so_json?.max_zip_mb ?? 200,
  ...overlapLimits(s),
})
const WEIGHTS = ['a11', 'a12', 'a13', 'a14', 'a22']

// dữ liệu trong nhật ký là đối tượng lồng nhau: viết gọn thành một dòng để đọc trong bảng
const logText = (x) => (x == null || x === '' ? '' : Array.isArray(x) ? x.map(logText).join(', ')
  : typeof x === 'object' ? Object.entries(x).map(([k, v]) => `${LOG_KEYS[k] || k}: ${logText(v)}`).join('; ') : String(x))
const LOG_KEYS = { ly_do: 'Lý do', diem: 'Điểm', so_sv: 'Số sinh viên', loai_hd: 'Loại hội đồng', trang_thai: 'Trạng thái', ten_de_tai: 'Đề tài', thanh_vien: 'Thành viên', vang_thanh_vien: 'Thành viên vắng', a12: 'Điểm đề cương' }

export const quanTri = {
  name: 'Quản trị hệ thống',
  tables: [
    { title: 'Tài khoản', kind: 'user', roles: ['ADMIN'], rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Vai trò', (r) => r.roles.join(', ')], ['Bộ môn', 'ma_bo_mon'], ['Khóa', 'trang_thai_khoa']] },
    { ...cohortTable, roles: ['ADMIN'] },
    { title: 'Nhật ký hệ thống', roles: ['ADMIN'], rows: (s) => s.nhat_ky_he_thong, cols: [['Thời gian', 'thoi_gian'], ['Người dùng', 'ma_nd'], ['Hành động', 'hanh_dong'], ['Bản ghi', 'ma_ban_ghi'], ['Trước khi sửa', (r) => logText(r.du_lieu_cu_json)], ['Nội dung', (r) => logText(r.du_lieu_moi_json)]] },
  ],
  actions: [
    {
      title: 'Cấu hình quy định đợt',
      roles: ['ADMIN'],
      path: () => '/admin/cohort',
      grid: true,
      submitLabel: 'Lưu cấu hình',
      initial: rulesNow,
      validate: (given, s) => {
        const v = { ...rulesNow(s), ...given }
        if (Number(v.min_group_members) > Number(v.max_group_members)) return 'Số thành viên tối thiểu không được lớn hơn số thành viên tối đa.'
        return Number(v.trung_can_xem) >= Number(v.trung_cao) ? 'Mức “Cần xem lại” phải nhỏ hơn mức “Trùng cao”.' : ''
      },
      fields: [
        F('min_group_members', 'Số thành viên tối thiểu mỗi nhóm (1 đến 10)', { type: 'number', min: 1, max: 10 }),
        F('max_group_members', 'Số thành viên tối đa mỗi nhóm (1 đến 10)', { type: 'number', min: 1, max: 10 }),
        F('pass_score', 'Điểm tổng kết tối thiểu để Đạt (0 đến 10)', { type: 'number', min: 0, max: 10 }),
        F('max_pdf_mb', 'Dung lượng báo cáo, slide tối đa (MB, tối đa 200)', { type: 'number', min: 1, max: 200 }),
        F('max_zip_mb', 'Dung lượng mã nguồn .zip tối đa (MB, tối đa 200)', { type: 'number', min: 1, max: 200 }),
        F('trung_can_xem', 'Trùng đề tài: “Cần xem lại” từ (%, 1 đến 100)', { type: 'number', min: 1, max: 100 }),
        F('trung_cao', 'Trùng đề tài: “Trùng cao” từ (%, 1 đến 100)', { type: 'number', min: 1, max: 100 }),
      ],
      body: (v, s) => ({ cau_hinh_trong_so_json: Object.fromEntries(Object.entries({ ...rulesNow(s), ...v }).map(([k, x]) => [k, Number(x)])) }),
    },
    {
      title: 'Cấu hình trọng số điểm',
      roles: ['ADMIN'],
      path: () => '/admin/cohort',
      grid: true,
      submitLabel: 'Lưu trọng số',
      initial: (s) => s.dot_do_an?.cau_hinh_trong_so_json,
      warn: (s, v) => {
        const cur = s.dot_do_an?.cau_hinh_trong_so_json || {}
        const sum = WEIGHTS.reduce((acc, k) => acc + Number(v[k] ?? cur[k] ?? 0), 0)
        return Math.abs(sum - 1) > 0.0001 ? `Tổng trọng số hiện tại: ${(sum * 100).toFixed(1)}% (cần đúng 100% hay 1.00).` : ''
      },
      validate: (v, s) => {
        const cur = s.dot_do_an?.cau_hinh_trong_so_json || {}
        const sum = WEIGHTS.reduce((acc, k) => acc + Number(v[k] ?? cur[k] ?? 0), 0)
        return Math.abs(sum - 1) > 0.0001 ? `Tổng 5 trọng số đang là ${sum.toFixed(2)}, phải bằng đúng 1.00 (100%).` : ''
      },
      fields: [
        ['a11', 'A11 – Quá trình hướng dẫn (0 đến 1)'],
        ['a12', 'A12 – Điểm người hướng dẫn (0 đến 1)'],
        ['a13', 'A13 – Báo cáo giữa kỳ (BC1) (0 đến 1)'],
        ['a14', 'A14 – Báo cáo chuyên môn (BC2) (0 đến 1)'],
        ['a22', 'A22 – Bảo vệ (phản biện và hội đồng) (0 đến 1)'],
      ].map(([k, lbl]) => F(k, lbl, { type: 'number', min: 0, max: 1 })),
      body: (v, s) => ({ cau_hinh_trong_so_json: Object.fromEntries(WEIGHTS.map((k) => [k, Number(v[k] ?? s.dot_do_an?.cau_hinh_trong_so_json?.[k])])) }),
    },
    { title: 'Tạo tài khoản', roles: ['ADMIN'], submitLabel: 'Tạo tài khoản', path: () => '/admin/users', fields: [F('ma_nd', 'Mã người dùng'), F('ho_ten', 'Họ tên'), F('email', 'Email', { type: 'email' }), Opt('password', 'Mật khẩu (để trống: tự sinh mật khẩu tạm)', { type: 'password' }), Sel('role', 'Vai trò (1 tài khoản = 1 vai trò)', roleList), Opt('ma_bo_mon', 'Bộ môn (chọn với SV, GV, TBM)', { type: 'select', options: departments })], body: (v) => ({ ...v, roles: [v.role] }) },
    { title: 'Nhập tài khoản từ danh sách', submitLabel: 'Nhập tài khoản', roles: ['ADMIN'], confirm: 'Mỗi tài khoản được cấp một mật khẩu tạm riêng, hiện một lần ngay sau khi nhập.', path: () => '/admin/users-import', fields: [F('csv', 'Mỗi dòng: mã, họ tên, email, 1 vai trò, mã bộ môn', { type: 'textarea', excel: { header: ['Mã', 'Họ tên', 'Email', 'Vai trò', 'Mã bộ môn'], sample: ['22A1001D0999', 'Nguyễn Văn A', 'a.nv@sv.edu.vn', 'SV', 'CNPM'] } })], body: (v) => ({ rows: v.csv.split('\n').filter((l) => l.trim()).map((l) => { const [ma_nd = '', ho_ten = '', email = '', roles = 'SV', ma_bo_mon = ''] = l.split(',').map((x) => x.trim()); return { ma_nd, ho_ten, email, roles, ma_bo_mon } }) }) },
    { title: 'Cập nhật hồ sơ', submitLabel: 'Lưu hồ sơ', initial: (s, v) => s.nguoi_dung?.find((u) => u.ma_nd === v.id), roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/update`, fields: [Sel('id', 'Tài khoản', users), Opt('ho_ten', 'Họ tên'), Opt('email', 'Email'), Opt('ma_bo_mon', 'Bộ môn', { type: 'select', options: departments })], body: (v) => Object.fromEntries(Object.entries(v).filter(([k, x]) => k !== 'id' && x)) },
    { title: 'Phân quyền người dùng', submitLabel: 'Lưu quyền', initial: (s, v) => ({ role: s.nguoi_dung?.find((u) => u.ma_nd === v.id)?.roles?.[0] || '' }), roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/roles`, fields: [Sel('id', 'Tài khoản', users), Sel('role', 'Vai trò (mỗi tài khoản 1 vai trò)', roleList)], body: (v) => ({ roles: [v.role] }) },
    { title: 'Khóa hoặc mở khóa tài khoản', submitLabel: (s, v) => (s.nguoi_dung?.find((u) => u.ma_nd === v.id)?.trang_thai_khoa ? 'Mở khóa' : 'Khóa tài khoản'), confirm: 'Nếu tài khoản đang mở: người dùng bị đăng xuất và không đăng nhập được cho tới khi mở khóa.', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/toggle-lock`, fields: [Sel('id', 'Tài khoản', users)], body: empty },
    { title: 'Đặt lại mật khẩu', submitLabel: 'Đặt lại mật khẩu', confirm: 'Mật khẩu cũ mất hiệu lực ngay. Hãy chép mật khẩu mới để gửi cho người dùng.', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/reset-password`, fields: [Sel('id', 'Tài khoản', users), Opt('new_password', 'Mật khẩu mới (để trống: sinh ngẫu nhiên)', { type: 'password' })], body: without('id') },
  ],
}
