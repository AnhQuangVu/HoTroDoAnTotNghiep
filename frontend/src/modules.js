// 7 phân hệ: bảng dữ liệu (lấy từ /api/state) và thao tác (mỗi thao tác gọi một API).
// roles: vai trò được thấy thao tác; máy chủ vẫn là nơi kiểm tra quyền.

import { rank, FINAL } from './rows.js'
import { date, ROLE_NAMES } from './labels.js'
import { saveXlsx } from './exports.js'

const person = (s, id) => s.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id || ''
const topic = (s, id) => s.de_tai?.find((t) => String(t.ma_de_tai) === String(id))
const topicName = (s, id) => topic(s, id)?.ten_de_tai || id
const students = (s, id) => s.nhom_sv?.find((g) => g.ma_nhom === topic(s, id)?.ma_nhom)?.thanh_vien.map((m) => m.ma_sv) || []

// Trưởng bộ môn chỉ lập hội đồng cho đề tài của bộ môn mình.
// còn sinh viên chưa đạt ở lần bảo vệ thứ nhất; máy chủ kiểm tra tiếp hạn 45 ngày
const canRetake = (s, t) => ['CHO_BAO_VE_LAI', 'DA_BAO_VE_CHO_SUA'].includes(t.trang_thai_de_tai)
  && !!s.diem_hoc_phan_sv?.some((d) => d.ma_de_tai === t.ma_de_tai && d.ket_qua_bao_ve === 'KHONG_DAT')
const inMyDepartment = (s, t) => {
  const dept = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon
  return !dept || s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_bo_mon === dept
}
const label = (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd})`]
const users = (s) => (s.nguoi_dung || []).map(label)
const withRole = (role) => (s) => (s.nguoi_dung || []).filter((u) => u.roles.includes(role)).map(label)
const lecturers = (s) => {
  const list = (s.nguoi_dung || []).filter((u) => u.roles.includes('GV'))
  const dup = new Set(list.filter((u, i) => list.some((x, j) => i !== j && x.ho_ten === u.ho_ten)).map((u) => u.ho_ten))
  return list.map((u) => {
    const nm = dup.has(u.ho_ten) ? `${u.ho_ten} (${u.ma_nd})` : u.ho_ten
    return [u.ma_nd, u.ma_bo_mon ? `${nm} · ${u.ma_bo_mon}` : nm]
  })
}
const lecturersWithLoad = (s) => {
  const dot = s.dot_do_an?.ma_dot
  const curGroups = (s.nhom_sv || []).filter((g) => !dot || g.ma_dot === dot)
  return lecturers(s).map(([id, text]) => {
    const u = s.nguoi_dung?.find((x) => x.ma_nd === id)
    const bm = s.bo_mon?.find((b) => b.ma_bo_mon === u?.ma_bo_mon)
    const taken = curGroups.filter((g) => g.ma_gvhd === id).length
    return [id, bm ? `${text} (${taken}/${bm.dinh_muc_duyet} nhóm)` : `${text} (${taken} nhóm)`]
  })
}
const departments = (s) => (s.bo_mon || []).map((b) => [b.ma_bo_mon, b.ten_bo_mon])
const groups = (s) => (s.nhom_sv || []).map((g) => [String(g.ma_nhom), g.ten_nhom])
const topics = (s) => (s.de_tai || []).map((t) => [String(t.ma_de_tai), t.ten_de_tai])
const myTopics = (s) => (s.de_tai || [])
  .filter((t) => s.activeRole !== 'GV' || s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_gvhd === s.currentUserId)
  .map((t) => [String(t.ma_de_tai), t.ten_de_tai])
const councils = (s) => (s.hoi_dong || []).map((h) => [String(h.ma_hd), `${h.ten_hd} (${h.loai_hd})`])
const councilTopics = (s, v) => (s.phan_bo_de_tai_hoi_dong || []).filter((p) => String(p.ma_hd) === v.hd).map((p) => [String(p.ma_de_tai), topicName(s, p.ma_de_tai)])

const candidates = (s) => (s.nguoi_dung || []).filter((u) => u.dk_trang_thai)
const yesNo = { yes: 'Đạt yêu cầu', no: 'Không đạt yêu cầu' }
// sinh viên có mặt và giảng viên được chấm đề tài đang chọn (không gồm người hướng dẫn)
const board = (s, v) => {
  const gvhd = s.nhom_sv?.find((g) => g.ma_nhom === topic(s, v.topic)?.ma_nhom)?.ma_gvhd
  return s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.thanh_vien.filter((m) => m.ma_gv !== gvhd) || []
}
const isDefense = (s, v) => s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.loai_hd === 'BAO_VE'
const studentList = (s, id) => students(s, id).map((sv) => [sv, person(s, sv)])

// bảng điểm đã khóa sổ, xuất ra tệp .xlsx có định dạng (chức năng 6.12)
function exportGrades(s) {
  const head = ['Mã sinh viên', 'Họ tên', 'Đề tài', 'A11', 'A12', 'A13', 'A14', 'A22', 'Tổng kết']
  const rows = (s.diem_hoc_phan_sv || []).filter((d) => d.da_khoa_so_hoc_phan).map((d) => [d.ma_sv, person(s, d.ma_sv), topicName(s, d.ma_de_tai),
    d.a11_5, d.a12_10, d.a13_15, d.a14_15, d.a22_55, d.diem_tong_ket])
  if (!rows.length) return window.alert('Chưa có điểm nào đã khóa sổ.')
  return saveXlsx(`bang-diem-${s.dot_do_an?.ma_dot || 'dot'}`, [head, ...rows], 'Bảng điểm học phần đã khóa sổ')
    .catch((e) => window.alert(e.message))
}

// sinh viên được làm đồ án (Khoa đã duyệt danh sách hoặc duyệt đơn điều chỉnh) mà chưa có nhóm
const ungrouped = (s) => {
  const grouped = new Set((s.nhom_sv || []).flatMap((g) => g.thanh_vien.map((m) => m.ma_sv)))
  const petition = new Set((s.don_bm01 || []).filter((d) => d.trang_thai === 'DA_DUYET').map((d) => d.ma_sv))
  return (s.nguoi_dung || []).filter((u) => u.roles.includes('SV') && !grouped.has(u.ma_nd) && (u.dk_trang_thai === 'DA_DUYET' || petition.has(u.ma_nd)))
}
const ungroupedLabel = (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd}) · ${[u.dk_loai_hoc_phan === 'KLTN' ? 'Khóa luận' : 'Đồ án', u.dk_ma_nhom ? 'mã nhóm ' + u.dk_ma_nhom : 'chưa có nhóm',
  u.dk_gvhd_nguyen_vong && 'muốn ' + u.dk_gvhd_nguyen_vong].filter(Boolean).join(', ')}`]
const groupMembers = (s, v) => (s.nhom_sv?.find((g) => String(g.ma_nhom) === String(v.id))?.thanh_vien || []).map((m) => [m.ma_sv, person(s, m.ma_sv)])
const groupSize = (s) => [s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3, s.dot_do_an?.cau_hinh_trong_so_json?.max_group_members ?? 5]

// loại học phần và tên đề tài dự kiến sinh viên đã khai trên form đăng ký
const fromForm = (s) => {
  const me = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)
  return { loai_hoc_phan: me?.dk_loai_hoc_phan || '', ten_de_tai: me?.dk_ten_de_tai || '' }
}

const F = (name, text, more = {}) => ({ name, label: text, required: true, ...more })
const Opt = (name, text, more = {}) => F(name, text, { required: false, ...more })
const Sel = (name, text, options, more = {}) => F(name, text, { type: 'select', options, ...more })
const num = (name, text) => F(name, text, { type: 'number' })
const fixed = (list) => () => list
const roleList = fixed(['ADMIN', 'BCN', 'GVU', 'TBM', 'GV', 'SV'].map((r) => [r, ROLE_NAMES[r] || r]))
const pickTopic = Sel('id', 'Đề tài', topics)
const approve = (text = 'Quyết định', more = {}) => F('approve', text, { type: 'bool', ...more })
// bỏ khóa chỉ dùng để dựng đường dẫn khỏi nội dung gửi đi
const without = (...keys) => (v) => Object.fromEntries(Object.entries(v).filter(([k]) => !keys.includes(k)))
const empty = () => ({})
const sameTime = (h, at) => !!at && h.trang_thai !== 'YEU_CAU_SUA' && h.ca_hop?.slice(0, 16) === at.slice(0, 16)
// gom các ô "tiền tố:mã" thành đối tượng {mã: giá trị}
const collect = (v, prefix) => Object.fromEntries(Object.entries(v).filter(([k]) => k.startsWith(prefix)).map(([k, x]) => [k.slice(prefix.length), x]))
const pickMyTopic = Sel('id', 'Đề tài', myTopics)
const perStudent = (s, id, prefix, text) => students(s, id).map((sv) => F(prefix + sv, `${text} (0–10): ${person(s, sv)}`, { type: 'number', min: 0, max: 10 }))

const councilSeats = (s, id) => {
  const h = s.hoi_dong?.find((x) => String(x.ma_hd) === String(id))
  if (!h) return {}
  const uvs = h.thanh_vien.filter((m) => m.vai_tro_hd === 'UY_VIEN').map((m) => m.ma_gv)
  return {
    chu_tich: h.thanh_vien.find((m) => m.vai_tro_hd === 'CHU_TICH')?.ma_gv || '',
    thu_ky: h.thanh_vien.find((m) => m.vai_tro_hd === 'THU_KY')?.ma_gv || '',
    uy_vien: uvs[0] || '',
    uv2: uvs[1] || '',
    uv3: uvs[2] || '',
  }
}

const DEADLINES = [['han_nop_don_bm01', 'Nộp đơn xin điều chỉnh'], ['han_dang_ky_nhom', 'Đăng ký nhóm'], ['han_nop_de_cuong', 'Nộp đề cương'], ['han_nop_bc1', 'Nộp BC1'], ['han_doi_de_tai', 'Đổi đề tài'], ['han_nop_bc2', 'Nộp BC2'], ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'], ['han_bao_ve', 'Bảo vệ'], ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ']]

const topicTable = { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['GVHD', (r) => r.gvhd], ['Trạng thái', 'trang_thai_de_tai']] }

const addDays = (iso, days) => {
  const [y, m, d] = iso.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d + days))
  return dt.toISOString().slice(0, 10)
}

export const MODULES = [
  {
    name: 'Quản trị hệ thống',
    tables: [
      { title: 'Tài khoản', kind: 'user', roles: ['ADMIN'], rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Vai trò', (r) => r.roles.join(', ')], ['Bộ môn', 'ma_bo_mon'], ['Khóa', 'trang_thai_khoa']] },
      { title: 'Đợt đồ án', roles: ['ADMIN', 'BCN', 'GVU', 'TBM'], rows: (s) => s.dot, cols: [['Mã đợt', 'ma_dot'], ['Năm học', 'nam_hoc'], ['Bắt đầu', 'ngay_bat_dau'], ['Kết thúc', 'ngay_ket_thuc'], ['Hiện tại', 'la_dot_hien_tai'], ['Số nhóm', (r) => r.thong_ke.so_nhom], ['Số đề tài', (r) => r.thong_ke.so_de_tai]] },
      { title: 'Nhật ký hệ thống', roles: ['ADMIN'], rows: (s) => s.nhat_ky_he_thong, cols: [['Thời gian', 'thoi_gian'], ['Người dùng', 'ma_nd'], ['Hành động', 'hanh_dong'], ['Bản ghi', 'ma_ban_ghi']] },
    ],
    actions: [
      {
        title: 'Mở đợt đồ án mới',
        roles: ['GVU'],
        path: () => '/admin/cohorts',
        onChange: (name, val, v) => (name === 'ngay_bat_dau' && val ? { ...v, ngay_ket_thuc: addDays(val, 133) } : v),
        validate: (v) => (v.ngay_bat_dau && v.ngay_ket_thuc && v.ngay_ket_thuc <= v.ngay_bat_dau ? 'Ngày kết thúc phải sau ngày bắt đầu.' : ''),
        confirmSubmit: (v) => `Xác nhận mở đợt đồ án mới năm học ${v.nam_hoc} (${date(v.ngay_bat_dau)} đến ${date(v.ngay_ket_thuc)})? Đợt mới sẽ trở thành đợt hiện tại.`,
        fields: [F('nam_hoc', 'Năm học (ví dụ 2026-2027)'), F('ngay_bat_dau', 'Ngày bắt đầu', { type: 'date' }), F('ngay_ket_thuc', 'Ngày kết thúc', { type: 'date' })],
      },
      { title: 'Gửi email nhắc hạn và cảnh báo chậm', custom: 'reminders', roles: ['ADMIN', 'GVU'], path: () => '/admin/reminders', fields: [], body: empty },
      {
        title: 'Đặt mốc hạn của đợt hiện tại',
        roles: ['GVU'],
        path: () => '/admin/cohort',
        initial: (s) => s.dot_do_an,
        onChange: (name, val, v) => {
          if (name !== 'han_nop_don_bm01' || !/^\d{4}-\d{2}-\d{2}$/.test(val || '')) return v
          return {
            ...v,
            han_dang_ky_nhom: addDays(val, 7),
            han_nop_de_cuong: addDays(val, 21),
            han_nop_bc1: addDays(val, 42),
            han_doi_de_tai: addDays(val, 49),
            han_nop_bc2: addDays(val, 63),
            han_nop_ho_so_bv: addDays(val, 91),
            han_bao_ve: addDays(val, 98),
            han_chinh_sua_bm11: addDays(val, 112),
          }
        },
        validate: (v, s) => {
          const d = s.dot_do_an || {}
          const g = (k) => (v[k] !== undefined ? v[k] : d[k]) || ''
          for (const [k, label] of DEADLINES) {
            const x = g(k)
            if (x && ((d.ngay_bat_dau && x < d.ngay_bat_dau) || (d.ngay_ket_thuc && x > d.ngay_ket_thuc))) {
              return `Mốc “${label}” phải nằm trong khoảng ${date(d.ngay_bat_dau)} đến ${date(d.ngay_ket_thuc)}.`
            }
          }
          const pairs = [
            ['han_nop_don_bm01', 'Nộp đơn xin điều chỉnh', 'han_dang_ky_nhom', 'Đăng ký nhóm'],
            ['han_dang_ky_nhom', 'Đăng ký nhóm', 'han_nop_de_cuong', 'Nộp đề cương'],
            ['han_nop_de_cuong', 'Nộp đề cương', 'han_nop_bc1', 'Nộp BC1'],
            ['han_nop_bc1', 'Nộp BC1', 'han_nop_bc2', 'Nộp BC2'],
            ['han_nop_bc2', 'Nộp BC2', 'han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'],
            ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ', 'han_bao_ve', 'Bảo vệ'],
            ['han_bao_ve', 'Bảo vệ', 'han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ'],
            ['han_nop_de_cuong', 'Nộp đề cương', 'han_doi_de_tai', 'Đổi đề tài'],
            ['han_doi_de_tai', 'Đổi đề tài', 'han_nop_bc2', 'Nộp BC2'],
          ]
          for (const [k1, l1, k2, l2] of pairs) {
            if (g(k1) && g(k2) && g(k2) < g(k1)) return `Mốc “${l2}” không được sớm hơn mốc “${l1}”.`
          }
          return ''
        },
        grid: true,
        confirmSubmit: (_v, s) => `Xác nhận cập nhật các mốc hạn cho đợt ${s?.dot_do_an?.ma_dot || 'hiện tại'}?`,
        fields: (s) => DEADLINES.map(([n, l]) => Opt(n, l, { type: 'date', min: s.dot_do_an?.ngay_bat_dau })),
      },
      {
        title: 'Cấu hình quy định đợt',
        roles: ['ADMIN'],
        path: () => '/admin/cohort',
        grid: true,
        submitLabel: 'Lưu cấu hình',
        initial: (s) => ({
          min_group_members: s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3,
          max_group_members: s.dot_do_an?.cau_hinh_trong_so_json?.max_group_members ?? 5,
          pass_score: s.dot_do_an?.cau_hinh_trong_so_json?.pass_score ?? 4.0,
          max_pdf_mb: s.dot_do_an?.cau_hinh_trong_so_json?.max_pdf_mb ?? 50,
          max_zip_mb: s.dot_do_an?.cau_hinh_trong_so_json?.max_zip_mb ?? 200,
        }),
        validate: (v) => (Number(v.min_group_members) > Number(v.max_group_members) ? 'Số thành viên tối thiểu không được lớn hơn số thành viên tối đa.' : ''),
        fields: [
          F('min_group_members', 'Số thành viên tối thiểu mỗi nhóm (1 đến 10)', { type: 'number', min: 1, max: 10 }),
          F('max_group_members', 'Số thành viên tối đa mỗi nhóm (1 đến 10)', { type: 'number', min: 1, max: 10 }),
          F('pass_score', 'Điểm tổng kết tối thiểu để Đạt (0 đến 10)', { type: 'number', min: 0, max: 10 }),
          F('max_pdf_mb', 'Dung lượng báo cáo, slide tối đa (MB, tối đa 200)', { type: 'number', min: 1, max: 200 }),
          F('max_zip_mb', 'Dung lượng mã nguồn .zip tối đa (MB, tối đa 200)', { type: 'number', min: 1, max: 200 }),
        ],
        body: (v) => ({
          cau_hinh_trong_so_json: {
            min_group_members: Number(v.min_group_members),
            max_group_members: Number(v.max_group_members),
            pass_score: Number(v.pass_score),
            max_pdf_mb: Number(v.max_pdf_mb),
            max_zip_mb: Number(v.max_zip_mb),
          },
        }),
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
          const sum = ['a11', 'a12', 'a13', 'a14', 'a22'].reduce((acc, k) => acc + Number(v[k] ?? cur[k] ?? 0), 0)
          return Math.abs(sum - 1) > 0.0001 ? `Tổng trọng số hiện tại: ${(sum * 100).toFixed(1)}% (cần đúng 100% hay 1.00).` : ''
        },
        validate: (v, s) => {
          const cur = s.dot_do_an?.cau_hinh_trong_so_json || {}
          const sum = ['a11', 'a12', 'a13', 'a14', 'a22'].reduce((acc, k) => acc + Number(v[k] ?? cur[k] ?? 0), 0)
          return Math.abs(sum - 1) > 0.0001 ? `Tổng 5 trọng số đang là ${sum.toFixed(2)}, phải bằng đúng 1.00 (100%).` : ''
        },
        fields: [
          ['a11', 'A11 – Quá trình hướng dẫn (0 đến 1)'],
          ['a12', 'A12 – Báo cáo giữa kỳ BC1 (0 đến 1)'],
          ['a13', 'A13 – Báo cáo chuyên môn BC2 (0 đến 1)'],
          ['a14', 'A14 – Phản biện độc lập (0 đến 1)'],
          ['a22', 'A22 – Bảo vệ & đánh giá cuối (0 đến 1)'],
        ].map(([k, lbl]) => F(k, lbl, { type: 'number', min: 0, max: 1 })),
        body: (v) => ({ cau_hinh_trong_so_json: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, Number(x)])) }),
      },
      { title: 'Tạo tài khoản', roles: ['ADMIN'], submitLabel: 'Tạo tài khoản', path: () => '/admin/users', fields: [F('ma_nd', 'Mã người dùng'), F('ho_ten', 'Họ tên'), F('email', 'Email', { type: 'email' }), Opt('password', 'Mật khẩu (để trống: tự sinh mật khẩu tạm)', { type: 'password' }), Sel('role', 'Vai trò (1 tài khoản = 1 vai trò)', roleList), Opt('ma_bo_mon', 'Bộ môn (chọn với SV, GV, TBM)', { type: 'select', options: departments })], body: (v) => ({ ...v, roles: [v.role] }) },
      { title: 'Nhập tài khoản từ danh sách', roles: ['ADMIN'], path: () => '/admin/users-import', fields: [F('csv', 'Mỗi dòng: mã, họ tên, email, 1 vai trò, mã bộ môn', { type: 'textarea', excel: { header: ['Mã', 'Họ tên', 'Email', 'Vai trò', 'Mã bộ môn'], sample: ['2021600999', 'Nguyễn Văn A', 'a.nv@sv.edu.vn', 'SV', 'CNPM'] } })], body: (v) => ({ rows: v.csv.split('\n').filter((l) => l.trim()).map((l) => { const [ma_nd = '', ho_ten = '', email = '', roles = 'SV', ma_bo_mon = ''] = l.split(',').map((x) => x.trim()); return { ma_nd, ho_ten, email, roles, ma_bo_mon } }) }) },
      { title: 'Cập nhật hồ sơ', initial: (s, v) => s.nguoi_dung?.find((u) => u.ma_nd === v.id), roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/update`, fields: [Sel('id', 'Tài khoản', users), Opt('ho_ten', 'Họ tên'), Opt('email', 'Email'), Opt('ma_bo_mon', 'Bộ môn', { type: 'select', options: departments })], body: (v) => Object.fromEntries(Object.entries(v).filter(([k, x]) => k !== 'id' && x)) },
      { title: 'Phân vai trò', initial: (s, v) => ({ role: s.nguoi_dung?.find((u) => u.ma_nd === v.id)?.roles?.[0] || '' }), roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/roles`, fields: [Sel('id', 'Tài khoản', users), Sel('role', 'Vai trò (mỗi tài khoản 1 vai trò)', roleList)], body: (v) => ({ roles: [v.role] }) },
      { title: 'Khóa hoặc mở khóa tài khoản', confirm: 'Nếu tài khoản đang mở: người dùng bị đăng xuất và không đăng nhập được cho tới khi mở khóa.', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/toggle-lock`, fields: [Sel('id', 'Tài khoản', users)], body: empty },
      { title: 'Đặt lại mật khẩu', confirm: 'Mật khẩu cũ mất hiệu lực ngay. Hãy chép mật khẩu mới để gửi cho người dùng.', roles: ['ADMIN'], path: (v) => `/admin/users/${v.id}/reset-password`, fields: [Sel('id', 'Tài khoản', users), Opt('new_password', 'Mật khẩu mới (để trống: sinh ngẫu nhiên)', { type: 'password' })], body: without('id') },
    ],
  },
  {
    name: 'Đăng ký đề tài',
    tables: [
      { title: 'Đăng ký làm đồ án, khóa luận', kind: 'candidate', roles: ['SV', 'GVU', 'BCN'], rows: (s) => candidates(s), cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Lớp', 'lop_hanh_chinh'], ['Loại', 'dk_loai_hoc_phan'], ['Chuyên ngành', 'chuyen_nganh'], ['Tín chỉ', 'so_tc_tich_luy'], ['Môn chưa học', 'dk_mon_chua_hoc'], ['Mã nhóm khai', 'dk_ma_nhom'], ['Giảng viên mong muốn', 'dk_gvhd_nguyen_vong'], ['Trạng thái', 'dk_trang_thai'], ['Ghi chú', 'dk_ghi_chu'], ['Đủ học phí', 'hoc_phi_ok'], ['Không kỷ luật', 'ky_luat_ok'], ['Đủ sức khỏe', 'suc_khoe_ok']] },
      { title: 'Đơn xin điều chỉnh đăng ký', kind: 'bm01', rows: (s) => s.don_bm01, cols: [['Sinh viên', 'ma_sv'], ['GVHD dự kiến', 'ma_gvhd_du_kien'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai']] },
      { title: 'Nhóm sinh viên', kind: 'group', rows: (s) => s.nhom_sv, cols: [['Tên nhóm', 'ten_nhom'], ['Thành viên', (r) => r.members_text || r.thanh_vien.map((m) => m.ma_sv).join(', ')], ['Nguyện vọng', (r) => r.wishes_text || r.nguyen_vong.map((n) => n.ma_gv).join(', ')], ['GVHD', 'ma_gvhd'], ['GVHD chờ duyệt', 'ma_gvhd_de_xuat'], ['Trạng thái', 'trang_thai_nhom']] },
      { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['Loại', 'loai_hoc_phan'], ['Mục tiêu, phạm vi, công nghệ', (r) => [r.muc_tieu, r.pham_vi, r.cong_nghe].filter(Boolean).join(' · ') || '—'], ['Trùng (%)', 'ty_le_trung_ai'], ['Trạng thái', 'trang_thai_de_tai']] },
      { title: 'Yêu cầu đổi tên đề tài', kind: 'rename', rows: (s) => s.yeu_cau_doi_de_tai, cols: [['Tên cũ', 'ten_cu'], ['Tên mới', 'ten_moi'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai']] },
    ],
    actions: [
      { title: 'Nhập danh sách đăng ký và tạo tài khoản', roles: ['GVU'], submitLabel: 'Nhập danh sách', path: () => '/course-registration/import', fields: [F('rows', 'Tệp Excel xuất từ form đăng ký', { type: 'xlsx' })], confirm: 'Học phí và kỷ luật của sinh viên mới được để là đạt. Ai còn nợ học phí hoặc đang bị kỷ luật thì ghi nhận lại trước khi rà soát.' },
      { title: 'Gửi tài khoản cho sinh viên', roles: ['GVU'], submitLabel: 'Gửi email', confirm: 'Mỗi sinh viên nhận tên đăng nhập và mật khẩu tạm mới qua email. Mật khẩu tạm gửi trước đó (nếu có) hết hiệu lực.', path: () => '/course-registration/send-accounts', fields: [Opt('ma_sv', 'Sinh viên (để trống: gửi cho mọi bạn chưa được cấp tài khoản)', { type: 'select', options: (s) => candidates(s).map(label) })] },
      { title: 'Đối chiếu tự động 4 điều kiện', roles: ['GVU'], path: () => '/course-registration/auto-check', fields: [num('so_tc_toi_thieu', 'Số tín chỉ tích lũy tối thiểu')] },
      { title: 'Rà soát điều kiện tham gia', roles: ['GVU'], path: (v) => `/course-registration/${v.id}/review`, fields: [Sel('id', 'Sinh viên', (s) => candidates(s).map(label)), approve('Kết quả (tín chỉ, môn bắt buộc, học phí, kỷ luật)', { name: 'eligible', yes: 'Đủ điều kiện', no: 'Không đủ điều kiện' }), Opt('ghi_chu', 'Điều kiện còn thiếu', { type: 'textarea' })], body: without('id') },
      { title: 'Duyệt sinh viên đủ điều kiện', roles: ['BCN'], path: () => '/course-registration/approve', fields: [Sel('ma_sv', 'Sinh viên', (s) => candidates(s).filter((u) => u.dk_trang_thai === 'DU_DK').map(label)), approve('Quyết định', { yes: 'Duyệt', no: 'Không duyệt' }), Opt('ghi_chu', 'Lý do (khi không duyệt)', { type: 'textarea' })] },
      { title: 'Duyệt tất cả đủ điều kiện', confirm: 'Thao tác này sẽ duyệt toàn bộ sinh viên đang ở trạng thái Đủ điều kiện.', roles: ['BCN'], path: () => '/course-registration/approve', fields: [], body: empty },
      { title: 'Ghi nhận sức khỏe, kỷ luật, học phí', roles: ['GVU'], path: (v) => `/students/${v.id}/conditions`, fields: [Sel('id', 'Sinh viên', withRole('SV')), F('hoc_phi_ok', 'Học phí', { type: 'bool', ...yesNo }), F('ky_luat_ok', 'Kỷ luật', { type: 'bool', ...yesNo }), F('suc_khoe_ok', 'Sức khỏe', { type: 'bool', ...yesNo }), Opt('mon_bat_buoc_ok', 'Môn bắt buộc (để trống: giữ nguyên)', { type: 'select', options: fixed([['true', 'Đã học xong'], ['false', 'Còn thiếu']]) }), Opt('so_tc_tich_luy', 'Số tín chỉ tích lũy (để trống: giữ nguyên)', { type: 'number' })], body: (v) => Object.fromEntries(Object.entries(v).filter(([k, x]) => k !== 'id' && x !== '')) },
      { title: 'Phê duyệt đề tài', roles: ['BCN'], path: (v) => `/topics/${v.id}/approve-topic`, fields: [pickTopic, approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa hoặc đổi đề tài' }), Opt('ly_do', 'Lý do (khi trả lại)', { type: 'textarea' })], body: without('id') },
      { title: 'Lập nhóm theo mã nhóm trên form', roles: ['GVU'], when: (s) => ungrouped(s).some((u) => u.dk_ma_nhom), submitLabel: 'Lập nhóm', path: () => '/groups/from-form', confirm: 'Các bạn đủ điều kiện khai cùng mã nhóm được xếp vào một nhóm. Mã nhóm chưa đủ người hoặc khai không thống nhất sẽ được báo lại, không lập.', fields: [Sel('ma_bo_mon', 'Bộ môn phụ trách (khi không suy được từ giảng viên mong muốn hoặc chuyên ngành)', departments)] },
      {
        title: 'Lập nhóm sinh viên',
        roles: ['GVU'],
        path: () => '/groups',
        validate: (v, s) => {
          const [min, max] = groupSize(s)
          const n = (v.members || []).length
          return n < min || n > max ? `Mỗi nhóm có ${min}–${max} sinh viên, đang chọn ${n}.` : ''
        },
        onChange: (name, val, v) => (name === 'members' && !val.includes(v.ma_truong_nhom) ? { ...v, ma_truong_nhom: '' } : v),
        fields: (s, v) => {
          const [min, max] = groupSize(s)
          return [
            F('members', `Thành viên (${min}–${max} sinh viên)`, { type: 'multi', max, options: (st) => ungrouped(st).map(ungroupedLabel) }),
            Sel('ma_truong_nhom', 'Nhóm trưởng', (st) => (v.members || []).map((id) => [id, person(st, id)])),
            Opt('ten_nhom', 'Tên nhóm (để trống: đánh số tự động)'),
            Sel('ma_bo_mon', 'Bộ môn chủ quản (phụ trách phân công GVHD)', departments),
            Opt('nv1', 'Nguyện vọng giảng viên hướng dẫn', { type: 'select', options: lecturers }),
          ]
        },
      },
      { title: 'Đổi nhóm trưởng', roles: ['GVU'], path: (v) => `/groups/${v.id}/leader`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_sv', 'Nhóm trưởng mới', groupMembers)], body: without('id') },
      {
        title: 'Thêm thành viên vào nhóm',
        roles: ['GVU', 'TBM', 'BCN'],
        path: (v) => `/groups/${v.id}/add-member`,
        fields: [
          Sel('id', 'Nhóm', groups),
          Sel('ma_sv', 'Sinh viên chưa có nhóm', (s) => ungrouped(s).map(ungroupedLabel)),
        ],
        body: without('id'),
      },
      { title: 'Đăng ký đề tài và nộp đề cương', roles: ['SV'], when: (s) => !!s.nhom_sv?.[0]?.ma_gvhd && !s.de_tai?.length, initial: fromForm, path: () => '/topics', body: (v, s) => ({ ...fromForm(s), ...v }), fields: [F('ten_de_tai', 'Tên đề tài'), Sel('loai_hoc_phan', 'Loại', fixed([['DATN', 'Đồ án'], ['KLTN', 'Khóa luận']])), F('muc_tieu', 'Mục tiêu', { type: 'textarea' }), F('pham_vi', 'Phạm vi', { type: 'textarea' }), F('cong_nghe', 'Công nghệ sử dụng'), F('de_cuong_bm03_url', 'Tệp đề cương')] },
      { title: 'Kiểm tra trùng đề tài', check: true, roles: ['SV', 'GV', 'BCN'], path: () => '/topics/check-similarity', fields: [F('ten_de_tai', 'Tên đề tài'), Opt('muc_tieu', 'Mục tiêu (để so kỹ hơn)', { type: 'textarea' })] },
      { title: 'Nộp đơn xin điều chỉnh đăng ký', roles: ['SV'], when: (s) => !s.don_bm01?.length, path: () => '/bm01', fields: [F('ly_do', 'Lý do', { type: 'textarea' }), Opt('ma_gvhd_du_kien', 'Giảng viên dự kiến', { type: 'select', options: lecturers })] },
      { title: 'Duyệt đơn xin điều chỉnh đăng ký', roles: ['GV', 'BCN'], path: (v) => `/bm01/${v.id}/decide`, fields: [Sel('id', 'Đơn', (s) => (s.don_bm01 || []).map((d) => [String(d.ma_bm01), `${person(s, d.ma_sv)} (${d.trang_thai})`])), approve()], body: without('id') },
      { title: 'Rời nhóm hoặc gỡ thành viên', roles: ['SV', 'GVU', 'BCN'], path: (v) => `/groups/${v.id}/remove-member`, fields: (s) => [Sel('id', 'Nhóm', groups), ...(s.activeRole === 'SV' ? [] : [Sel('ma_sv', 'Sinh viên', groupMembers)])], body: without('id') },
      {
        title: 'Định mức hướng dẫn của bộ môn',
        roles: ['TBM', 'BCN'],
        path: () => '/quota',
        initial: (s, v) => {
          const myBm = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon || s.bo_mon?.[0]?.ma_bo_mon || ''
          const code = v.ma_bo_mon || myBm
          const bm = s.bo_mon?.find((b) => b.ma_bo_mon === code)
          return { ma_bo_mon: code, value: s.activeRole === 'BCN' ? (bm?.dinh_muc_de_xuat ?? bm?.dinh_muc_duyet ?? '') : (bm?.dinh_muc_duyet ?? '') }
        },
        onChange: (name, val, v, s) => {
          if (name !== 'ma_bo_mon') return v
          const bm = s.bo_mon?.find((b) => b.ma_bo_mon === val)
          return { ...v, value: s.activeRole === 'BCN' ? (bm?.dinh_muc_de_xuat ?? bm?.dinh_muc_duyet ?? '') : (bm?.dinh_muc_duyet ?? '') }
        },
        warn: (s, v) => {
          const code = v.ma_bo_mon || s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon || s.bo_mon?.[0]?.ma_bo_mon
          const bm = s.bo_mon?.find((b) => b.ma_bo_mon === code)
          return bm ? `Định mức đang áp dụng: ${bm.dinh_muc_duyet} nhóm/GV · Đề xuất của Bộ môn: ${bm.dinh_muc_de_xuat} nhóm/GV.` : ''
        },
        fields: [Sel('ma_bo_mon', 'Bộ môn', departments), F('value', 'Số nhóm tối đa mỗi giảng viên (1–20)', { type: 'number', min: 1, max: 20 })],
      },
      { title: 'Phân công giảng viên hướng dẫn', roles: ['TBM'], path: (v) => `/groups/${v.id}/assign-gvhd`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_gvhd', 'Giảng viên (kèm tải hiện tại)', lecturersWithLoad), Opt('ly_do', 'Lý do (khi đổi người hướng dẫn)')], body: without('id') },
      { title: 'Duyệt phân công GVHD', roles: ['BCN'], path: (v) => `/groups/${v.id}/decide-gvhd`, fields: [Sel('id', 'Nhóm', (s) => (s.nhom_sv || []).filter((g) => g.ma_gvhd_de_xuat).map((g) => [String(g.ma_nhom), `${g.ten_nhom} (${person(s, g.ma_gvhd_de_xuat)})`])), approve('Quyết định', { yes: 'Duyệt', no: 'Trả lại' })], body: without('id') },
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
      { title: 'Sổ theo dõi đề tài', roles: ['GVU', 'BCN', 'TBM', 'GV', 'SV'], rows: (s) => s.de_tai?.filter((t) => t.so_ngay_cap || t.giay_moi_ngay || t.tien_do_bo_sung || t.ket_qua_bo_mon), cols: [['Đề tài', 'ten_de_tai'], ['Ngày cấp sổ', 'so_ngay_cap'], ['Ngày gửi giấy mời', 'giay_moi_ngay'], ['Tiến độ bổ sung', 'tien_do_bo_sung'], ['Bộ môn kiểm tra', 'ket_qua_bo_mon']] },
      { title: 'Yêu cầu theo mốc', rows: (s) => s.yeu_cau_moc, cols: [['Đề tài', 'ma_de_tai'], ['Mốc', (r) => ({ DE_CUONG: 'Đề cương', TIEN_DO_1: 'Tiến độ 1', TIEN_DO_2: 'Tiến độ 2', BAO_CAO: 'Báo cáo hoàn chỉnh' })[r.moc]], ['Yêu cầu', 'noi_dung']] },
      { title: 'Sản phẩm đã nộp', kind: 'progress', rows: (s) => s.nop_san_pham_dot, cols: [['Đề tài', 'ma_de_tai'], ['Mốc', 'moc_tien_do'], ['Tuần', 'tuan_thu'], ['Báo cáo', 'tep_bao_cao_url'], ['Nhận xét', 'nhan_xet_gvhd'], ['Đánh giá', (r) => ({ DAT: 'Đạt', SUA_LAI: 'Sửa lại', KHONG_DAT: 'Không đạt' })[r.danh_gia] || '—'], ['Xác nhận', 'gvhd_xac_nhan_gate']] },
    ],
    actions: [
      { title: 'Nộp tiến độ, BC1, BC2', roles: ['SV'], path: (v) => `/topics/${v.id}/progress`, fields: [pickTopic, Sel('moc_tien_do', 'Mốc', fixed([['TUAN_BM04', 'Tiến độ tuần'], ['BC1', 'Báo cáo giữa kỳ (BC1)'], ['BC2', 'Báo cáo chuyên môn (BC2)']])), F('tuan_thu', 'Tuần thứ (1–15)', { type: 'number', min: 1, max: 15 }), F('tep_bao_cao_url', 'Báo cáo'), Opt('tep_source_url', 'Mã nguồn')], body: without('id') },
      { title: 'Ghi yêu cầu theo mốc', roles: ['GV'], path: (v) => `/topics/${v.id}/requirements`, fields: [pickMyTopic, Sel('moc', 'Mốc', fixed([['DE_CUONG', 'Đề cương'], ['TIEN_DO_1', 'Tiến độ 1'], ['TIEN_DO_2', 'Tiến độ 2'], ['BAO_CAO', 'Báo cáo hoàn chỉnh']])), F('noi_dung', 'Yêu cầu', { type: 'textarea' })], body: without('id') },
      { title: 'Đánh giá bài tiến độ mới nộp', roles: ['GV'], path: (v) => `/topics/${v.id}/gate`, fields: [pickMyTopic, Sel('danh_gia', 'Đánh giá', fixed([['DAT', 'Đạt'], ['SUA_LAI', 'Sửa lại'], ['KHONG_DAT', 'Không đạt']])), Opt('nhan_xet', 'Nhận xét', { type: 'textarea' })], body: without('id') },
      { title: 'Xác nhận tiến độ, xét dự BC1 và BC2', roles: ['GV'], path: (v) => `/topics/${v.id}/gate`, fields: [pickMyTopic, Sel('moc', 'Mốc', fixed([['TUAN_BM04', 'Tiến độ tuần'], ['BC1', 'Cho dự BC1'], ['BC2', 'Cho dự BC2']])), approve('Quyết định', { yes: 'Đúng tiến độ / Đồng ý', no: 'Chưa đúng tiến độ / Không đồng ý' }), Opt('khong_cho_du', 'Khi không đồng ý cho dự BC1/BC2 (để trống: còn được bổ sung)', { type: 'select', options: fixed([['true', 'Không cho dự, không bổ sung (điểm 0)']]) }), Opt('nhan_xet', 'Nhận xét', { type: 'textarea' })], body: without('id') },
      { title: 'Ghi sổ theo dõi đề tài', roles: ['GVU'], path: (v) => `/topics/${v.id}/logbook`, fields: [pickTopic, Opt('so_ngay_cap', 'Ngày cấp Sổ theo dõi BM-04', { type: 'date' }), Opt('giay_moi_ngay', 'Ngày gửi giấy mời giảng viên', { type: 'date' }), Opt('tien_do_bo_sung', 'Tiến độ bổ sung (tuần 9)', { type: 'textarea' }), Opt('ket_qua_bo_mon', 'Kết quả bộ môn kiểm tra', { type: 'textarea' })], body: without('id') },
      { title: 'Giáo vụ ký nhận hồ sơ báo cáo', roles: ['GVU'], path: (v) => `/topics/${v.id}/gvu-bc`, fields: [pickTopic, Sel('bc', 'Đợt báo cáo', fixed([['1', 'BC1'], ['2', 'BC2']]))], body: without('id') },
    ],
  },
  {
    name: 'Xét bảo vệ',
    tables: [
      topicTable,
      { title: 'Hồ sơ đăng ký bảo vệ', rows: (s) => s.ho_so_bao_ve_bm09, cols: [['Đề tài', 'ma_de_tai'], ['Báo cáo', 'bao_cao_url'], ['Mã nguồn', 'source_code_url'], ['Đủ điều kiện', 'du_dieu_kien_ho_so']] },
      { title: 'Góp ý của giảng viên phản biện', rows: (s) => s.de_tai?.filter((t) => t.pb_yeu_cau_sua), cols: [['Đề tài', 'ten_de_tai'], ['Cần sửa', 'pb_yeu_cau_sua'], ['Sinh viên trả lời', 'pb_phan_hoi'], ['Bản sửa', 'pb_tep_sua_url']] },
      { title: 'Phiếu nhận xét hướng dẫn & phản biện', rows: (s) => s.nhan_xet_bm07_bm08, cols: [['Đề tài', 'ma_de_tai'], ['Loại phiếu', 'loai_phieu'], ['Nội dung', 'noi_dung_nhan_xet'], ['Cho bảo vệ', 'ket_luan_cho_bao_ve']] },
    ],
    actions: [
      { title: 'Đăng ký bảo vệ', roles: ['SV'], path: (v) => `/topics/${v.id}/register-defense`, fields: [pickTopic], body: empty },
      { title: 'Giảng viên cho phép bảo vệ', roles: ['GV'], path: (v) => `/topics/${v.id}/defense-permit`, fields: [pickTopic, approve()], body: without('id') },
      { title: 'Nộp hồ sơ đăng ký bảo vệ', roles: ['SV'], path: (v) => `/topics/${v.id}/bm09`, fields: [pickTopic, F('bm02_url', 'Phiếu thông tin đề tài'), F('bao_cao_url', 'Báo cáo'), F('tom_tat_url', 'Bản tóm tắt'), F('slide_url', 'Slide'), F('source_code_url', 'Mã nguồn')], body: without('id') },
      { title: 'Giáo vụ xác nhận hồ sơ', roles: ['GVU'], path: (v) => `/topics/${v.id}/bm09/verify`, fields: [pickTopic], body: empty },
      { title: 'Phân công phản biện', roles: ['TBM', 'BCN'], path: (v) => `/topics/${v.id}/gvpb`, fields: [pickTopic, Sel('ma_gv', 'Giảng viên phản biện', lecturers)], body: without('id') },
      { title: 'Trả lại đề xuất phản biện', roles: ['BCN'], path: (v) => `/topics/${v.id}/gvpb`, fields: [pickTopic], body: () => ({ approve: false }) },
      { title: 'Góp ý yêu cầu chỉnh sửa', roles: ['GV'], path: (v) => `/topics/${v.id}/pb-feedback`, fields: [pickTopic, F('noi_dung', 'Nội dung cần sửa', { type: 'textarea' })], body: without('id') },
      { title: 'Nộp bản sửa theo góp ý phản biện', roles: ['SV'], path: (v) => `/topics/${v.id}/pb-response`, fields: [pickTopic, F('noi_dung', 'Trả lời góp ý', { type: 'textarea' }), F('tep_url', 'Bản đã sửa')], body: without('id') },
      { title: 'Lập phiếu nhận xét và chấm điểm', roles: ['GV'], path: (v) => `/topics/${v.id}/reviews`, fields: (s, v) => [pickTopic, Sel('loai_phieu', 'Loại phiếu', fixed([['BM07_GVHD', 'Nhận xét của giảng viên hướng dẫn'], ['BM08_GVPB', 'Nhận xét của giảng viên phản biện']])), F('noi_dung_nhan_xet', 'Nhận xét', { type: 'textarea' }), Opt('cau_hoi', 'Câu hỏi phản biện (mỗi dòng một câu)', { type: 'textarea' }), approve('Kết luận', { yes: 'Cho bảo vệ', no: 'Không cho bảo vệ' }), ...(v.loai_phieu === 'BM07_GVHD' ? [...perStudent(s, v.id, 'a11:', 'A11'), ...perStudent(s, v.id, 'a22:', 'A22')] : v.loai_phieu ? perStudent(s, v.id, 'pb:', 'Điểm phản biện') : [])], body: (v, s) => ({ loai_phieu: v.loai_phieu, noi_dung_nhan_xet: v.noi_dung_nhan_xet, ket_luan_cho_bao_ve: v.approve, cau_hoi_phan_bien: (v.cau_hoi || '').split('\n').filter(Boolean), diem_hd: Object.fromEntries(students(s, v.id).map((sv) => [sv, { a11: v['a11:' + sv], a22: v['a22:' + sv] }])), diem_pb: collect(v, 'pb:') }) },
    ],
  },
  {
    name: 'Hội đồng',
    tables: [
      { title: 'Danh sách hội đồng', kind: 'council', rows: (s) => s.hoi_dong, cols: [['Tên', 'ten_hd'], ['Loại', 'loai_hd'], ['Ca họp', 'ca_hop'], ['Phòng', 'phong_hoc'], ['Thành viên', (r) => r.members], ['Trạng thái', 'trang_thai']] },
      { title: 'Đề tài trong hội đồng', kind: 'slot', rows: (s) => s.phan_bo_de_tai_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Thứ tự', 'thu_tu_bao_cao']] },
      { title: 'Biên bản', rows: (s) => s.bien_ban_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Yêu cầu chỉnh sửa', 'yeu_cau_chinh_sua'], ['Chủ tịch ký', 'ky_chu_tich'], ['Đã đối chiếu', 'giao_vu_doi_chieu_ban_cung']] },
    ],
    actions: [
      {
        title: 'Thay đổi thành viên hội đồng',
        roles: ['BCN'],
        grid: true,
        path: (v) => `/councils/${v.id}/members`,
        initial: (s, v) => councilSeats(s, v.id),
        onChange: (name, val, v, s) => (name === 'id' ? { id: val, ly_do: v.ly_do, ...councilSeats(s, val) } : v),
        warn: (s, v) => {
          const cur = councilSeats(s, v.id)
          const picked = ['chu_tich', 'thu_ky', 'uy_vien', 'uv2', 'uv3'].map((k) => v[k] ?? cur[k]).filter(Boolean)
          if (new Set(picked).size < picked.length) return 'Một giảng viên đang được chọn trùng ở nhiều vị trí trong cùng hội đồng.'
          if (picked.length >= 3 && picked.length % 2 === 0) return 'Hội đồng cần số thành viên lẻ (3 hoặc 5 giảng viên).'
          const mine = s.hoi_dong?.find((h) => String(h.ma_hd) === String(v.id))
          const busy = mine && (s.hoi_dong || []).filter((h) => h.ma_hd !== mine.ma_hd && sameTime(h, mine.ca_hop) && h.thanh_vien.some((m) => picked.includes(m.ma_gv)))
          return busy?.length ? `Có giảng viên đã ngồi hội đồng “${busy[0].ten_hd}” trong cùng giờ họp.` : ''
        },
        validate: (v, s) => {
          const cur = councilSeats(s, v.id)
          const picked = ['chu_tich', 'thu_ky', 'uy_vien', 'uv2', 'uv3'].map((k) => v[k] ?? cur[k]).filter(Boolean)
          if (new Set(picked).size < picked.length) return 'Một giảng viên không thể giữ nhiều vị trí trong cùng hội đồng.'
          return picked.length % 2 === 0 ? 'Hội đồng phải có số thành viên lẻ (3 hoặc 5 giảng viên).' : ''
        },
        fields: [Sel('id', 'Hội đồng', (s) => (s.hoi_dong || []).map((h) => [String(h.ma_hd), h.ten_hd])), Sel('chu_tich', 'Chủ tịch', lecturers), Sel('thu_ky', 'Thư ký', lecturers), Sel('uy_vien', 'Ủy viên 1', lecturers), Opt('uv2', 'Ủy viên 2', { type: 'select', options: lecturers }), Opt('uv3', 'Ủy viên 3', { type: 'select', options: lecturers }), F('ly_do', 'Lý do thay đổi', { type: 'textarea' })],
        body: (v, s) => {
          const cur = councilSeats(s, v.id)
          const get = (k) => v[k] ?? cur[k]
          return { ly_do: v.ly_do, thanh_vien: [['CHU_TICH', get('chu_tich')], ['THU_KY', get('thu_ky')], ['UY_VIEN', get('uy_vien')], ['UY_VIEN', get('uv2')], ['UY_VIEN', get('uv3')]].filter(([, gv]) => gv).map(([vai_tro_hd, ma_gv]) => ({ ma_gv, vai_tro_hd })) }
        },
      },
      {
        title: 'Lập hội đồng',
        grid: true,
        warn: (s, v) => {
          const picked = [v.chu_tich, v.thu_ky, v.uy_vien, v.uv2, v.uv3].filter(Boolean)
          if (new Set(picked).size < picked.length) return 'Một giảng viên đang được chọn trùng ở nhiều vị trí trong cùng hội đồng.'
          if (picked.length >= 3 && picked.length % 2 === 0) return 'Hội đồng cần số thành viên lẻ (3 hoặc 5 giảng viên).'
          const topicGvhds = (v.de_tai_ids || []).map((tid) => s.nhom_sv?.find((g) => g.ma_nhom === topic(s, tid)?.ma_nhom)?.ma_gvhd).filter(Boolean)
          if (v.chu_tich && topicGvhds.includes(v.chu_tich)) return `Chủ tịch (${person(s, v.chu_tich)}) đang là GVHD của đề tài được chọn — nên đổi Chủ tịch để khách quan.`
          const busy = (s.hoi_dong || []).filter((h) => sameTime(h, v.ca_hop) && h.thanh_vien.some((m) => picked.includes(m.ma_gv)))
          if (busy.length) return `Có giảng viên đã ở hội đồng “${busy[0].ten_hd}” trong cùng giờ này.`
          if (topicGvhds.some((gv) => picked.includes(gv))) return 'Lưu ý: Có GVHD của đề tài nằm trong hội đồng (chỉ hợp lệ ở vị trí Ủy viên hội đồng Bảo vệ 5 người).'
          return ''
        },
        validate: (v) => {
          const picked = [v.chu_tich, v.thu_ky, v.uy_vien, v.uv2, v.uv3].filter(Boolean)
          if (new Set(picked).size < picked.length) return 'Một giảng viên không thể giữ nhiều vị trí trong cùng hội đồng.'
          return picked.length % 2 === 0 ? 'Hội đồng phải có số thành viên lẻ (3 hoặc 5 giảng viên).' : ''
        },
        roles: ['TBM'],
        path: () => '/councils',
        fields: [F('ten_hd', 'Tên hội đồng'), Sel('loai_hd', 'Loại', fixed([['BAO_VE', 'Bảo vệ'], ['BC1', 'BC1'], ['BC2', 'BC2']])), F('ca_hop', 'Ngày giờ họp', { type: 'datetime-local' }), Opt('de_tai_ids', 'Đề tài đủ điều kiện (chọn loại hội đồng trước)', { type: 'multi', options: (s, v) => (s.de_tai || []).filter((t) => (t.trang_thai_de_tai === `DU_DK_${v.loai_hd}` || (v.loai_hd === 'BAO_VE' && canRetake(s, t))) && inMyDepartment(s, t)).map((t) => [String(t.ma_de_tai), v.loai_hd === 'BAO_VE' && t.ma_gvpb ? `${t.ten_de_tai} (phản biện: ${person(s, t.ma_gvpb)}, nên mời vào hội đồng)` : t.ten_de_tai]) }), Sel('chu_tich', 'Chủ tịch', lecturers), Sel('thu_ky', 'Thư ký', lecturers), Sel('uy_vien', 'Ủy viên 1', lecturers), Opt('uv2', 'Ủy viên 2', { type: 'select', options: lecturers }), Opt('uv3', 'Ủy viên 3', { type: 'select', options: lecturers })],
        body: (v) => ({ ten_hd: v.ten_hd, loai_hd: v.loai_hd, ca_hop: v.ca_hop, de_tai_ids: v.de_tai_ids, thanh_vien: [['CHU_TICH', v.chu_tich], ['THU_KY', v.thu_ky], ['UY_VIEN', v.uy_vien], ['UY_VIEN', v.uv2], ['UY_VIEN', v.uv3]].filter(([, gv]) => gv).map(([vai_tro_hd, ma_gv]) => ({ ma_gv, vai_tro_hd })) }),
      },
      { title: 'Phê duyệt hội đồng', roles: ['BCN'], path: (v) => `/councils/${v.id}/decide`, fields: [Sel('id', 'Hội đồng', councils), approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa' })], body: without('id') },
      { title: 'Công bố lịch hội đồng', confirm: 'Sinh viên và thành viên sẽ thấy lịch ngay, không rút công bố được.', roles: ['GVU'], path: (v) => `/councils/${v.id}/publish`, fields: [Sel('id', 'Hội đồng', councils)], body: without('id') },
      { title: 'Xếp phòng', warn: (s, v) => {
        const mine = s.hoi_dong?.find((h) => String(h.ma_hd) === v.id)
        const room = v.phong_hoc?.trim().toLowerCase()
        const clash = mine && room && s.hoi_dong.find((h) => h.ma_hd !== mine.ma_hd && sameTime(h, mine.ca_hop) && h.phong_hoc?.trim().toLowerCase() === room)
        return clash ? `Phòng này đã xếp cho “${clash.ten_hd}” trong cùng giờ.` : ''
      }, roles: ['GVU'], path: (v) => `/councils/${v.id}/room`, fields: [Sel('id', 'Hội đồng', councils), F('phong_hoc', 'Phòng học')], body: without('id') },
      {
        title: 'Phiếu chấm của tôi',
        roles: ['GV'],
        path: (v) => `/councils/${v.hd}/topics/${v.topic}/my-score`,
        fields: (s, v) => [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), ...students(s, v.topic).map((sv) => F('d:' + sv, `Điểm (0–10): ${person(s, sv)}`, { type: 'number', min: 0, max: 10 }))],
        body: (v) => ({ scores: collect(v, 'd:') }),
      },
      {
        title: 'Thư ký nhập điểm và biên bản',
        roles: ['GV'],
        grid: true,
        path: (v) => `/councils/${v.hd}/topics/${v.topic}/scores`,
        fields: (s, v) => {
          const seats = board(s, v).filter((m) => !v.away?.includes(m.ma_gv))
          const present = students(s, v.topic).filter((sv) => !v.vang?.includes(sv))
          // điểm thành viên đã tự ghi: để trống ô thì máy chủ dùng điểm này
          const own = (sv, gv) => s.phieu_cham_hoi_dong?.find((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic && p.ma_sv === sv && p.ma_gv === gv)?.diem_ca_nhan
          return [
            Sel('hd', 'Hội đồng', councils),
            Sel('topic', 'Đề tài', councilTopics),
            Opt('away', 'Thành viên hội đồng vắng họp', { type: 'multi', options: () => board(s, v).map((m) => [m.ma_gv, person(s, m.ma_gv)]) }),
            Opt('vang', 'Sinh viên vắng', { type: 'multi', options: () => studentList(s, v.topic) }),
            ...present.flatMap((sv) => seats.map((m) => (own(sv, m.ma_gv) != null
              ? Opt(`d:${sv}|${m.ma_gv}`, `${person(s, sv)} · ${person(s, m.ma_gv)} (0–10, đã tự ghi ${own(sv, m.ma_gv)})`, { type: 'number', min: 0, max: 10 })
              : F(`d:${sv}|${m.ma_gv}`, `${person(s, sv)} · ${person(s, m.ma_gv)} (0–10)`, { type: 'number', min: 0, max: 10 })))),
            ...(isDefense(s, v) ? [Opt('failed', 'Sinh viên bảo vệ không đạt', { type: 'multi', options: () => studentList(s, v.topic) })] : []),
            Opt('noi_dung_hoi_dap', 'Nội dung hỏi đáp (ghi lý do nếu có sinh viên không đạt)', { type: 'textarea' }),
            Opt('yeu_cau_chinh_sua', 'Yêu cầu chỉnh sửa', { type: 'textarea' }),
          ]
        },
        body: (v) => {
          const scores = {}
          Object.entries(collect(v, 'd:')).forEach(([k, x]) => { const [sv, gv] = k.split('|'); (scores[sv] ||= {})[gv] = x })
          const flags = (list) => Object.fromEntries((list || []).map((sv) => [sv, true]))
          return { scores, vang_bao_ve: flags(v.vang), khong_dat: flags(v.failed), vang_thanh_vien: v.away || [], noi_dung_hoi_dap: v.noi_dung_hoi_dap, yeu_cau_chinh_sua: v.yeu_cau_chinh_sua }
        },
      },
      { title: 'Ký xác nhận biên bản hội đồng', confirm: 'Sau khi ký xác nhận, biên bản và điểm chấm của đề tài này không thể chỉnh sửa nữa.', roles: ['GV'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/chair-sign`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics)], body: empty },
      { title: 'Giáo vụ đối chiếu biên bản', roles: ['GVU'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/verify-hardcopy`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics)], body: empty },
      { title: 'Hoãn bảo vệ', roles: ['BCN'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/postpone`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), F('ly_do', 'Lý do')], body: without('hd', 'topic') },
    ],
  },
  {
    name: 'Điểm',
    tables: [
      topicTable,
      { title: 'Điểm học phần', rows: (s) => s.diem_hoc_phan_sv, cols: [['Đề tài', 'ma_de_tai'], ['Sinh viên', 'ma_sv'], ['A11 (QT 5%)', 'a11_5'], ['A12 (BC1 10%)', 'a12_10'], ['A13 (BC2 15%)', 'a13_15'], ['A14 (PB 15%)', 'a14_15'], ['A22 (BV 55%)', 'a22_55'], ['Tổng kết', 'diem_tong_ket'], ['Kết quả', 'ket_qua_bao_ve'], ['Khoa ký', 'bcn_ky_duyet'], ['Khóa sổ', 'da_khoa_so_hoc_phan']] },
      { title: 'Giấy xác nhận chỉnh sửa sau bảo vệ', kind: 'bm11', rows: (s) => s.xac_nhan_chinh_sua_bm11, cols: [['Đề tài', 'ma_de_tai'], ['Nội dung đã sửa', 'noi_dung_da_sua'], ['GVHD', 'xac_nhan_gvhd'], ['Thư ký', 'xac_nhan_thu_ky_hd'], ['Giáo vụ', 'giao_vu_nhan_luu_chieu']] },
    ],
    actions: [
      { title: 'Nộp bản chỉnh sửa sau bảo vệ', roles: ['SV'], path: (v) => `/topics/${v.id}/bm11`, fields: [pickTopic, F('noi_dung_da_sua', 'Giải trình chỉnh sửa', { type: 'textarea' }), F('tep_bao_cao_luu_chieu_url', 'Bản lưu chiểu')], body: without('id') },
      { title: 'Ký xác nhận chỉnh sửa sau bảo vệ', roles: ['GV', 'GVU'], path: (v) => `/bm11/${v.id}/sign`, fields: (s) => [Sel('id', 'Hồ sơ', () => (s.xac_nhan_chinh_sua_bm11 || []).map((x) => [String(x.ma_bm11), topicName(s, x.ma_de_tai)])), Sel('who', 'Ký với tư cách', fixed(s.activeRole === 'GVU' ? [['gvu', 'Giáo vụ nhận lưu chiểu']] : [['gvhd', 'Giảng viên hướng dẫn'], ['tk', 'Thư ký hội đồng']]))], body: without('id') },
      { title: 'Ký duyệt bảng điểm', confirm: 'Chữ ký áp dụng cho bảng điểm đang hiện và không có chức năng rút lại.', roles: ['BCN'], path: () => '/grades/sign', fields: [], body: empty },
      { title: 'Xuất bảng điểm', roles: ['GVU'], run: exportGrades },
      { title: 'Khóa sổ học phần', confirm: 'Sau khi khóa sổ, điểm của đề tài không sửa được nữa và không có chức năng mở lại.', roles: ['GVU'], path: (v) => `/topics/${v.id}/lock-grades`, fields: [pickTopic], body: empty },
    ],
  },
  {
    name: 'Hỗ trợ tra cứu',
    tables: [
      { title: 'Kho đề tài đã hoàn thành', search: true, rows: (s) => s.archive, cols: [['Tên đề tài', 'ten_de_tai'], ['Năm học', 'nam_hoc'], ['Loại', 'loai_hoc_phan'], ['Giảng viên hướng dẫn', 'gvhd']] },
      { title: 'Người dùng', search: true, rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Học vị', 'hoc_vi'], ['Lớp', 'lop_hanh_chinh']] },
      { title: 'Lịch sử tài liệu', rows: (s) => s.lich_su_tai_lieu, cols: [['Đề tài', 'ma_de_tai'], ['Loại', 'loai_tai_lieu'], ['Phiên bản', 'phien_ban'], ['Tệp', 'tep_url']] },
    ],
    actions: [],
  },
]
