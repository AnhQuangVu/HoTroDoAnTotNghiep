import { api } from '../api.js'
import { date, fold } from '../labels.js'
import { closedOn, load, shortOf } from '../rows.js'
import { person, topic, label, lecturers, departments, candidates, F, Opt, Sel, fixed, pickTopic, approve, without, empty, collect, cohortTable, candidateTable, approved, ineligible } from './chung.js'

const lecturersWithLoad = (s) => {
  return lecturers(s).map(([id, text]) => {
    const u = s.nguoi_dung?.find((x) => x.ma_nd === id)
    const bm = s.bo_mon?.find((b) => b.ma_bo_mon === u?.ma_bo_mon)
    const { taken, waiting } = load(s, id)
    const more = waiting ? `, ${waiting} chờ duyệt` : ''
    return [id, bm ? `${text} (${taken}/${bm.dinh_muc_duyet} nhóm${more})` : `${text} (${taken} nhóm${more})`]
  })
}
// môn còn thiếu so với môn đã đăng ký, để quyết định sinh viên có kịp đủ điều kiện không
const readCourses = (s, v) => {
  const u = candidates(s).find((x) => x.ma_nd === (v.id || v.ma_sv))
  return u ? { lines: [['Tín chỉ tích lũy', u.so_tc_tich_luy], ['Môn chưa học', u.dk_mon_chua_hoc], ['Môn đã đăng ký trong kỳ 2', u.dk_mon_dang_ky], ['Cần xem lại', u.dot_khac]] } : null
}
// Đề cương bản mới nhất, hiện trong hộp thoại duyệt để đọc trước khi quyết định
const readOutline = (s, v) => {
  const t = topic(s, v.id)
  if (!t) return null
  const last = (s.lich_su_tai_lieu || []).filter((x) => x.ma_de_tai === t.ma_de_tai && x.loai_tai_lieu === 'DE_CUONG_BM03').sort((a, b) => b.phien_ban - a.phien_ban)[0]
  return { lines: [['Mục tiêu', t.muc_tieu], ['Phạm vi', t.pham_vi], ['Công nghệ', t.cong_nghe]], file: last && [`Đề cương (bản ${last.phien_ban})`, last.tep_url], empty: 'Chưa có tệp đề cương.' }
}
const groups = (s) => (s.nhom_sv || []).map((g) => [String(g.ma_nhom), g.ten_nhom])
const num = (name, text) => F(name, text, { type: 'number' })

// sinh viên được làm đồ án (Khoa đã duyệt danh sách hoặc duyệt đơn xét riêng) mà chưa có nhóm
export const ungrouped = (s) => {
  const grouped = new Set((s.nhom_sv || []).filter((g) => g.ma_dot === s.dot_do_an?.ma_dot).flatMap((g) => g.thanh_vien.map((m) => m.ma_sv)))
  const petition = new Set((s.don_bm01 || []).filter((d) => d.trang_thai === 'DA_DUYET').map((d) => d.ma_sv))
  return (s.nguoi_dung || []).filter((u) => u.roles.includes('SV') && !grouped.has(u.ma_nd) && u.dk_trang_thai !== 'THOI_LAM' && !u.cho_lan_2 && ((u.dk_trang_thai === 'DA_DUYET' && u.dk_ma_dot === s.dot_do_an?.ma_dot) || petition.has(u.ma_nd)))
}
// tài khoản không qua form thì chưa có chuyên ngành: hiện bộ môn của tài khoản
const major = (s, u) => u.chuyen_nganh || (u.ma_bo_mon ? `bộ môn ${s.bo_mon?.find((b) => b.ma_bo_mon === u.ma_bo_mon)?.ten_bo_mon || u.ma_bo_mon}` : 'chưa khai chuyên ngành')
const ungroupedLabel = (s) => (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd}) · ${major(s, u)} · ${[u.dk_loai_hoc_phan === 'KLTN' ? 'Khóa luận' : 'Đồ án', u.dk_ma_nhom ? 'mã nhóm ' + u.dk_ma_nhom : 'chưa có nhóm',
  u.dk_gvhd_nguyen_vong && 'nguyện vọng ' + u.dk_gvhd_nguyen_vong].filter(Boolean).join(', ')}`]
// Giảng viên mong muốn các bạn đã khai trên form, để lập nhóm bằng tay không làm mất nguyện vọng.
const words = (x) => ` ${fold(x).replace(/[^a-z0-9]+/g, ' ').trim()} `
const wishes = (s, members) => {
  const wish = (members || []).map((id) => [person(s, id), s.nguoi_dung?.find((u) => u.ma_nd === id)?.dk_gvhd_nguyen_vong]).filter(([, w]) => w)
  const all = (s.nguoi_dung || []).filter((u) => u.roles.includes('GV'))
  const found = wish.map(([, w]) => { const m = all.filter((u) => words(w).includes(words(u.ho_ten.replace(/^((PGS|GS|TS|ThS|CN|KS)\.?\s*)+/i, '')))); return m.length === 1 ? m[0] : null })
  const same = found.length > 0 && found.every((u) => u && u.ma_nd === found[0]?.ma_nd)
  return { wish, lecturer: same ? found[0] : null }
}
const fromWishes = (s, v) => { const { lecturer } = wishes(s, v.members); return { nv1: lecturer?.ma_nd || '', ma_bo_mon: lecturer?.ma_bo_mon || '' } }
/** Nhóm của sinh viên ở đợt hiện tại đã có giảng viên hướng dẫn mà chưa đăng ký đề tài. */
export const canRegister = (s) => {
  const g = s.nhom_sv?.find((x) => x.ma_dot === s.dot_do_an?.ma_dot)
  return !!g?.ma_gvhd && !shortOf(s, g) && !s.de_tai?.some((t) => t.ma_nhom === g.ma_nhom)
}
// đã đủ điều kiện, đã nộp đơn hoặc quá hạn thì không nộp đơn xét riêng nữa
export const canPetition = (s) => {
  const me = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)
  return !s.de_tai?.some((t) => t.cho_bao_ve_lan_2) && !s.don_bm01?.some((d) => d.trang_thai !== 'DA_KHEP') && !closedOn(s, 'Nộp đơn xét riêng') && !(me?.dk_ma_dot === s.dot_do_an?.ma_dot && ['DU_DK', 'DA_DUYET', 'THOI_LAM'].includes(me?.dk_trang_thai))
}
const lastMember = (s, v) => s.nhom_sv?.find((g) => String(g.ma_nhom) === String(v.id))?.thanh_vien.length === 1
const groupMembers = (s, v) => (s.nhom_sv?.find((g) => String(g.ma_nhom) === String(v.id))?.thanh_vien || []).map((m) => [m.ma_sv, person(s, m.ma_sv)])
const groupSize = (s) => [s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3, s.dot_do_an?.cau_hinh_trong_so_json?.max_group_members ?? 5]

// loại học phần và tên đề tài dự kiến sinh viên đã khai trên form đăng ký
const fromForm = (s) => {
  const me = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)
  return { loai_hoc_phan: me?.dk_loai_hoc_phan || '', ten_de_tai: me?.dk_ten_de_tai || '' }
}

// điểm đề cương đã chấm, điền sẵn khi mở lại
// nội dung đang có của đề tài, điền sẵn khi nộp lại đề cương
const outline = (s, id) => {
  const t = topic(s, id) || {}
  return { ten_de_tai: t.ten_de_tai || '', muc_tieu: t.muc_tieu || '', pham_vi: t.pham_vi || '', cong_nghe: t.cong_nghe || '' }
}

// thành viên các đề tài đợt trước chưa xong; mỗi dòng mang đợt của nhóm, không phải đợt đang đăng ký
const unfinished = (s) => (s.nhom_sv || []).filter((g) => g.ma_dot !== s.dot_do_an?.ma_dot).flatMap((g) => {
  const t = s.de_tai?.find((x) => x.ma_nhom === g.ma_nhom)
  return g.thanh_vien.filter((m) => !s.diem_hoc_phan_sv?.some((d) => d.ma_de_tai === t?.ma_de_tai && d.ma_sv === m.ma_sv && d.da_khoa_so_hoc_phan))
    .map((m) => ({ ...s.nguoi_dung?.find((u) => u.ma_nd === m.ma_sv), dk_ma_dot: g.ma_dot, dk_trang_thai: null, ten_nhom: g.ten_nhom, ten_de_tai_cu: t?.ten_de_tai }))
})
// sinh viên Khoa đã duyệt mà chưa được gửi tài khoản
export const waitingAccount = (s) => approved(s).filter((u) => !u.da_cap_tai_khoan)
const myDepartment = (s) => s.bo_mon?.find((b) => b.ma_bo_mon === s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon)
const myQuota = (s) => ({ ma_bo_mon: myDepartment(s)?.ma_bo_mon || '', value: String(myDepartment(s)?.dinh_muc_de_xuat ?? '') })
export const pendingQuotas = (s) => (s.bo_mon || []).filter((b) => b.dinh_muc_de_xuat !== b.dinh_muc_duyet)
const quotaText = (s, code) => {
  const b = s.bo_mon?.find((x) => x.ma_bo_mon === code)
  if (!b) return ''
  return `Đang áp dụng: ${b.dinh_muc_duyet} nhóm mỗi giảng viên. ` + (b.dinh_muc_de_xuat === b.dinh_muc_duyet ? 'Không có đề xuất chờ duyệt.' : `Bộ môn đề xuất: ${b.dinh_muc_de_xuat} nhóm, chờ Khoa duyệt.`)
}
const DEADLINES = [['han_nop_don_bm01', 'Nộp đơn xét riêng'], ['han_dang_ky_nhom', 'Đăng ký nhóm'], ['han_nop_de_cuong', 'Nộp đề cương'], ['han_nop_bc1', 'Nộp BC1'], ['han_doi_de_tai', 'Đổi đề tài'], ['han_nop_bc2', 'Nộp BC2'], ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'], ['han_bao_ve', 'Bảo vệ'], ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ']]

const addDays = (iso, days) => {
  const [y, m, d] = iso.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d + days))
  return dt.toISOString().slice(0, 10)
}

// Khoa cần thấy đổi từ ai sang ai và vì sao trước khi duyệt
const gvhdChange = (s, v) => {
  const g = s.nhom_sv?.find((x) => String(x.ma_nhom) === v.id)
  if (!g?.ma_gvhd_de_xuat) return ''
  return `${g.ma_gvhd ? `Đổi từ ${person(s, g.ma_gvhd)} sang ` : 'Bộ môn đề xuất: '}${person(s, g.ma_gvhd_de_xuat)}.${g.ly_do_doi_gvhd ? ` Lý do: ${g.ly_do_doi_gvhd}` : ''}`
}

// khoảng cách gợi ý (ngày) tính từ mốc nộp đơn xét riêng
const SUGGEST = { han_dang_ky_nhom: 7, han_nop_de_cuong: 21, han_nop_bc1: 42, han_doi_de_tai: 49, han_nop_bc2: 63, han_nop_ho_so_bv: 91, han_bao_ve: 98, han_chinh_sua_bm11: 112 }

// đợt đang sửa mốc hạn: mặc định là đợt hiện tại, chọn được đợt trước còn đề tài chưa xong
const pickedCohort = (s, v) => s.dot?.find((d) => d.ma_dot === v.ma_dot) || s.dot_do_an || {}
const isCurrent = (s, d) => d.ma_dot === s.dot_do_an?.ma_dot
const SPAN = [['ngay_bat_dau', 'Ngày bắt đầu đợt'], ['ngay_ket_thuc', 'Ngày kết thúc đợt']]
const DATES = [...SPAN, ...DEADLINES]

// Nhập tay một sinh viên: gửi như tệp form có một dòng để máy chủ kiểm tra cùng một cách
async function addStudent(v, s) {
  const cols = [['Mã sinh viên', v.ma_sv], ['Họ và tên', v.ho_ten], ['Email', v.email], ['Đăng ký làm', v.loai], ['Lớp', v.lop], ['Số tín chỉ', v.tin_chi],
    ['Môn chưa học', v.het_mon === '1' ? '0' : v.mon_chua_hoc], ['Ngày sinh', v.ngay_sinh], ['Số điện thoại', v.dien_thoai], ['Chuyên ngành', v.chuyen_nganh],
    ['Mã nhóm', v.ma_nhom], ['Giảng viên', v.ma_gv ? person(s, v.ma_gv) : ''], ['Tên đề tài', v.ten_de_tai_du_kien]]
  const { data } = await api('/course-registration/import', { rows: [cols.map(([h]) => h), cols.map(([, x]) => String(x ?? ''))] })
  const plain = (x) => { const t = x.replace(/^Dòng \d+( \(.*?\))?: /, ''); return t[0].toUpperCase() + t.slice(1) }
  if (data.errors.length) throw new Error(plain(data.errors[0]))
  return { message: `Đã thêm sinh viên ${v.ho_ten.trim()} vào danh sách đăng ký.`, data: { warnings: data.warnings.map(plain) } }
}

export const dangKy = {
  name: 'Đăng ký đề tài',
  tables: [
    cohortTable,
    { ...candidateTable, rows: (s) => (s.activeRole === 'GVU' ? candidates(s).filter((u) => !ineligible(s).includes(u)) : candidates(s)) },
    { ...candidateTable, title: 'Sinh viên chưa đủ điều kiện', roles: ['GVU'], tab: 'thieu', rows: ineligible,
      cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Điều kiện còn thiếu', 'dk_ghi_chu'], ['Lớp', 'lop_hanh_chinh'], ['Tín chỉ', 'so_tc_tich_luy'], ['Môn chưa học', 'dk_mon_chua_hoc'], ['Đủ học phí', 'hoc_phi_ok'], ['Không kỷ luật', 'ky_luat_ok'], ['Email', 'email'], ['Đã có tài khoản', 'da_cap_tai_khoan']] },
    { ...candidateTable, title: 'Sinh viên đợt trước chưa xong', roles: ['GVU'], rows: unfinished, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Đợt', 'dk_ma_dot'], ['Nhóm', 'ten_nhom'], ['Đề tài', 'ten_de_tai_cu'], ['Lớp', 'lop_hanh_chinh']] },
    { title: 'Đơn xét riêng', kind: 'bm01', rows: (s) => s.don_bm01, cols: [['Sinh viên', 'ma_sv'], ['GVHD dự kiến', 'ma_gvhd_du_kien'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai'], ['Lý do từ chối', 'ly_do_tu_choi']] },
    { title: 'Nhóm sinh viên', kind: 'group', rows: (s) => s.nhom_sv, cols: [['Nhóm', 'ten_nhom'], ['Sinh viên', (r) => r.members_list], ['Đề tài', (r) => r.topic_text], ['Nguyện vọng', (r) => r.wishes_text], ['GVHD', (r) => r.gvhd_text], ['Trạng thái', 'trang_thai_nhom']] },
    { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['Nhóm', 'ten_nhom'], ['Sinh viên', (r) => r.members_list], ['Trạng thái', 'trang_thai_de_tai'], ['Loại', 'loai_hoc_phan'], ['Trùng (%)', 'ty_le_trung_ai']] },
  ],
  actions: [
    {
      title: 'Mở đợt đồ án mới', submitLabel: 'Mở đợt',
      roles: ['GVU'],
      path: () => '/admin/cohorts',
      onChange: (name, val, v) => (name === 'ngay_bat_dau' && val ? { ...v, ngay_ket_thuc: addDays(val, 133) } : v),
      validate: (v) => (v.ngay_bat_dau && v.ngay_ket_thuc && v.ngay_ket_thuc <= v.ngay_bat_dau ? 'Ngày kết thúc phải sau ngày bắt đầu.' : ''),
      confirmSubmit: (v) => `Xác nhận mở đợt đồ án mới năm học ${v.nam_hoc} (${date(v.ngay_bat_dau)} đến ${date(v.ngay_ket_thuc)})? Đợt mới thành đợt hiện tại từ ngày bắt đầu; trước ngày đó hệ thống vẫn dùng đợt đang chạy. Đề tài chưa xong của đợt trước vẫn hiện để làm tiếp.`,
      fields: [F('nam_hoc', 'Năm học (ví dụ 2026-2027)'), F('ngay_bat_dau', 'Ngày bắt đầu', { type: 'date' }), F('ngay_ket_thuc', 'Ngày kết thúc', { type: 'date' })],
    },
    {
      title: 'Thiết lập mốc hạn', submitLabel: 'Lưu mốc hạn',
      roles: ['GVU'],
      path: () => '/admin/cohort',
      initial: (s) => s.dot_do_an,
      // chọn mốc đầu thì gợi ý các mốc còn trống; mốc đã đặt thì giữ nguyên
      onChange: (name, val, v, s, old) => {
        if (name === 'ma_dot') { const d = pickedCohort(s, v); return { ...v, ...Object.fromEntries(DATES.map(([k]) => [k, d[k] || ''])) } }
        if (name !== 'han_nop_don_bm01' || !/^\d{4}-\d{2}-\d{2}$/.test(val || '')) return v
        const next = { ...v }
        for (const [k, days] of Object.entries(SUGGEST)) {
          const now = v[k] ?? pickedCohort(s, v)[k]
          if (!now || (old.han_nop_don_bm01 && v[k] === addDays(old.han_nop_don_bm01, days))) next[k] = addDays(val, days)
        }
        return next
      },
      validate: (v, s) => {
        const d = pickedCohort(s, v)
        const g = (k) => (v[k] !== undefined ? v[k] : d[k]) || ''
        const [from, to] = [g('ngay_bat_dau'), g('ngay_ket_thuc')]
        if (from && to && to <= from) return 'Ngày kết thúc phải sau ngày bắt đầu.'
        for (const [k, label] of DEADLINES) {
          const x = g(k)
          if (x && ((from && x < from) || (isCurrent(s, d) && to && x > to))) {
            return isCurrent(s, d) ? `Mốc “${label}” phải nằm trong khoảng ${date(from)} đến ${date(to)}.` : `Mốc “${label}” không được trước ngày ${date(from)}.`
          }
        }
        const cleared = DATES.find(([k]) => v[k] === '' && d[k])
        if (cleared) return `Mốc “${cleared[1]}” đã đặt thì không bỏ trống được. Hãy chọn ngày khác hoặc giữ ngày cũ.`
        const pairs = [
          ['han_nop_don_bm01', 'Nộp đơn xét riêng', 'han_dang_ky_nhom', 'Đăng ký nhóm'],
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
      confirmSubmit: (v, s) => {
        const d = pickedCohort(s, v)
        const day = (x) => (x ? date(x) : 'chưa đặt')
        const changed = DATES.filter(([k]) => v[k] !== undefined && (v[k] || '') !== (d[k] || '')).map(([k, l]) => `${l}: ${day(d[k])} → ${day(v[k])}`)
        return changed.length ? `Đợt ${d.ma_dot} sẽ đổi ${changed.length} mốc. ${changed.join('; ')}.` : 'Bạn chưa đổi mốc nào.'
      },
      fields: (s, v) => [
        ...(s.dot?.length > 1 ? [Sel('ma_dot', 'Đợt', (x) => x.dot.map((d) => [d.ma_dot, `${d.ma_dot}${isCurrent(x, d) ? ' (hiện tại)' : ''}`]))] : []),
        ...SPAN.map(([n, l]) => Opt(n, l, { type: 'date' })),
        ...DEADLINES.map(([n, l]) => Opt(n, l, { type: 'date', min: v?.ngay_bat_dau || pickedCohort(s, v || {}).ngay_bat_dau })),
      ],
    },
    { title: 'Nhập danh sách đăng ký và tạo tài khoản', roles: ['GVU'], submitLabel: 'Nhập danh sách', path: () => '/course-registration/import', fields: [F('rows', 'Tệp Excel xuất từ form đăng ký', { type: 'xlsx' })], confirm: 'Học phí và kỷ luật của sinh viên mới được để là đạt. Ai còn nợ học phí hoặc đang bị kỷ luật thì ghi nhận lại trước khi rà soát.' },
    {
      title: 'Thêm sinh viên vào danh sách đăng ký', roles: ['GVU'], submitLabel: 'Thêm sinh viên', grid: true, send: addStudent,
      confirm: 'Học phí và kỷ luật được để là đạt; nếu bạn này còn nợ hoặc đang bị kỷ luật thì ghi nhận lại trước khi rà soát. Mật khẩu được gửi qua email sau khi Khoa duyệt.',
      validate: (v, s) => {
        if (v.ngay_sinh >= new Date().toLocaleDateString('sv-SE')) return 'Ngày sinh phải trước hôm nay.'
        const ma = v.ma_sv.trim().toUpperCase()
        return candidates(s).some((u) => u.ma_nd.toUpperCase() === ma) ? `Mã ${ma} đã có trong danh sách đăng ký của đợt này.` : ''
      },
      fields: (_s, v) => [
        F('ma_sv', 'Mã sinh viên'), F('ho_ten', 'Họ và tên'), F('email', 'Email', { type: 'email' }), F('lop', 'Lớp (ví dụ 2210A01 hoặc 2210A01KS)'),
        Sel('loai', 'Đăng ký làm', fixed([['DATN', 'Đồ án (kỹ sư)'], ['KLTN', 'Khóa luận (cử nhân)']])), F('tin_chi', 'Số tín chỉ đã tích lũy', { type: 'number', min: 0, max: 300 }),
        Sel('het_mon', 'Môn bắt buộc', fixed([['1', 'Đã học hết'], ['0', 'Còn môn chưa học']])),
        ...(v?.het_mon === '0' ? [F('mon_chua_hoc', 'Các môn chưa học')] : []),
        Opt('ngay_sinh', 'Ngày sinh', { type: 'date' }), Opt('dien_thoai', 'Số điện thoại'), Opt('chuyen_nganh', 'Chuyên ngành'),
        Opt('ma_nhom', 'Mã nhóm (để trống nếu chưa có nhóm)'), Opt('ma_gv', 'Giảng viên mong muốn', { type: 'select', options: lecturers }), Opt('ten_de_tai_du_kien', 'Tên đề tài dự kiến'),
      ],
    },
    { title: 'Gửi tài khoản cho sinh viên', roles: ['GVU'], submitLabel: 'Gửi email', initial: () => ({ ma_sv: 'TAT_CA' }), confirm: 'Mỗi sinh viên nhận tên đăng nhập và mật khẩu tạm mới qua email. Mật khẩu tạm gửi trước đó (nếu có) hết hiệu lực.',
      warn: (s) => {
        const n = candidates(s).length - approved(s).length
        return n ? `${n} sinh viên chưa được Ban Chủ nhiệm Khoa duyệt nên chưa gửi được.` : ''
      },
      path: () => '/course-registration/send-accounts',
      fields: [Sel('ma_sv', 'Gửi cho', (s) => [['TAT_CA', `Tất cả sinh viên Khoa đã duyệt, chưa có tài khoản (${waitingAccount(s).length} bạn)`], ...approved(s).map((u) => [u.ma_nd, `${label(u)[1]}${u.da_cap_tai_khoan ? ' · đã có tài khoản' : ''}`])])],
      body: (v) => ({ ma_sv: !v.ma_sv || v.ma_sv === 'TAT_CA' ? '' : v.ma_sv }) },
    { title: 'Gửi email nhắc sinh viên', roles: ['GVU'], tab: 'thieu', when: (s) => ineligible(s).length > 0, submitLabel: 'Gửi email', initial: () => ({ ma_sv: 'TAT_CA' }), path: () => '/course-registration/remind',
      confirm: 'Email ghi điều kiện còn thiếu của từng bạn. Còn hạn nộp đơn xét riêng thì email kèm tài khoản để bạn đó đăng nhập nộp đơn.',
      fields: [Sel('ma_sv', 'Nhắc', (s) => [['TAT_CA', `Tất cả sinh viên chưa đủ điều kiện (${ineligible(s).length} bạn)`], ...ineligible(s).map(label)]), Opt('loi_nhan', 'Lời nhắn thêm (ví dụ: hạn bổ sung)', { type: 'textarea' })],
      body: (v) => ({ ...v, ma_sv: !v.ma_sv || v.ma_sv === 'TAT_CA' ? '' : v.ma_sv }) },
    { title: 'Đối chiếu tự động 4 điều kiện', submitLabel: 'Đối chiếu', warn: () => 'Hệ thống tự so 4 điều kiện của sinh viên chờ rà soát và các bạn lần trước bị thiếu tín chỉ, nên nhập nhầm số thì sửa rồi đối chiếu lại được: đủ tín chỉ theo hệ, học xong môn bắt buộc, không nợ học phí, không bị kỷ luật. Lớp có đuôi KS là kỹ sư, còn lại là cử nhân. Bạn nào thiếu dữ liệu hoặc lớp không khớp loại đăng ký thì để Giáo vụ rà tay.', roles: ['GVU'], path: () => '/course-registration/auto-check', fields: [num('so_tc_ky_su', 'Tín chỉ tối thiểu để làm đồ án (kỹ sư)'), num('so_tc_cu_nhan', 'Tín chỉ tối thiểu để làm khóa luận (cử nhân)')] },
    { title: 'Rà soát điều kiện tham gia', submitLabel: 'Lưu kết quả rà soát', roles: ['GVU'], read: readCourses, warn: (s, v) => { const u = candidates(s).find((x) => x.ma_nd === v.id); return u?.dk_trang_thai === 'THOI_LAM' ? `Bạn này đã được ghi nhận thôi làm đồ án: ${u.dk_ghi_chu}.` : u?.dk_ghi_chu || '' }, path: (v) => `/course-registration/${v.id}/review`, fields: [Sel('id', 'Sinh viên', (s) => candidates(s).map(label)), approve('Kết quả (tín chỉ, môn bắt buộc, học phí, kỷ luật)', { name: 'eligible', yes: 'Đủ điều kiện', no: 'Không đủ điều kiện' }), Opt('ghi_chu', 'Điều kiện còn thiếu', { type: 'textarea' })], body: without('id') },
    { title: 'Ghi nhận thôi làm đồ án', submitLabel: 'Ghi nhận', roles: ['GVU'], path: (v) => `/course-registration/${v.id}/withdraw`,
      warn: (s, v) => {
        const g = s.nhom_sv?.find((x) => x.ma_dot === (v.ma_dot || s.dot_do_an?.ma_dot) && x.thanh_vien.some((m) => m.ma_sv === v.id))
        return !g ? 'Sinh viên này sẽ không được xếp nhóm nữa.' : g.thanh_vien.length === 1 ? s.de_tai?.some((t) => t.ma_nhom === g.ma_nhom) ? `${g.ten_nhom} chỉ còn bạn này nên đề tài sẽ dừng hẳn và không mở lại được. Ghi nhầm thì phải lập nhóm mới, làm lại từ đề cương. Bài đã nộp vẫn giữ để tra cứu.` : `${g.ten_nhom} chỉ còn bạn này nên sẽ bị giải thể.` : 'Sinh viên này sẽ ra khỏi nhóm, các bạn còn lại làm tiếp.'
      },
      confirmSubmit: (v, s) => `Ghi nhận ${person(s, v.id)} thôi làm đồ án${v.ma_dot && v.ma_dot !== s.dot_do_an?.ma_dot ? ` ở đợt ${v.ma_dot}` : ''}? Đưa trở lại nhóm sau khi đề cương đã duyệt thì không được.`,
      fields: [Sel('id', 'Sinh viên', (s) => [...candidates(s), ...unfinished(s)].map(label)), F('ly_do', 'Lý do', { type: 'textarea' })], body: without('id') },
    { title: 'Duyệt sinh viên đủ điều kiện', submitLabel: 'Gửi quyết định', roles: ['BCN'], read: readCourses, path: () => '/course-registration/approve', fields: [Sel('ma_sv', 'Sinh viên', (s) => candidates(s).filter((u) => u.dk_trang_thai === 'DU_DK').map(label)), approve('Quyết định', { yes: 'Duyệt', no: 'Không duyệt' }), Opt('ghi_chu', 'Lý do (khi không duyệt)', { type: 'textarea' })] },
    { title: 'Duyệt tất cả đủ điều kiện', submitLabel: 'Duyệt tất cả', when: (s) => candidates(s).some((u) => u.dk_trang_thai === 'DU_DK'), confirm: 'Thao tác này sẽ duyệt toàn bộ sinh viên đang ở trạng thái Đủ điều kiện.', warn: (s) => { const list = candidates(s).filter((u) => u.dk_trang_thai === 'DU_DK' && !u.cho_lan_2), check = list.filter((u) => u.dot_khac); return `Có ${list.length} sinh viên sẽ được duyệt.${check.length ? ` Cần xem lại: ${check.map((u) => `${u.ho_ten} (${u.dot_khac})`).join('; ')}.` : ''}` }, roles: ['BCN'], path: () => '/course-registration/approve', fields: [], body: empty },
    { title: 'Phê duyệt đề tài', submitLabel: 'Gửi quyết định', roles: ['BCN'], read: readOutline,
      warn: (s, v) => {
        const t = topic(s, v.id), g = s.nhom_sv?.find((x) => x.ma_nhom === t?.ma_nhom), min = shortOf(s, g)
        return [t?.nhom_trung_ten && `Tên đề tài trùng y hệt đề tài của ${t.nhom_trung_ten}.`,
          min && `Nhóm còn ${g.thanh_vien.length} người, cần ít nhất ${min}. Hãy trả lại đề tài để Giáo vụ Khoa thêm thành viên.`].filter(Boolean).join(' ')
      }, path: (v) => `/topics/${v.id}/approve-topic`, fields: [pickTopic, approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa hoặc đổi đề tài' }), Opt('ly_do', 'Lý do (khi trả lại)', { type: 'textarea' })], body: without('id') },
    { title: 'Lập nhóm theo mã nhóm trên form', roles: ['GVU'], when: (s) => ungrouped(s).some((u) => u.dk_ma_nhom), submitLabel: 'Lập nhóm', path: () => '/groups/from-form', confirm: 'Nhóm khớp đã được chọn sẵn. Nhóm cần xem lại thì kiểm tra thành viên rồi mới chọn; muốn ghép người khác thì dùng “Lập nhóm sinh viên”.', initial: (s) => ({ ma_bo_mon: departments(s)[0]?.[0] }), body: (v, s) => ({ ma_bo_mon: departments(s)[0]?.[0], ...v }), fields: [Opt('chon', 'Các nhóm dự kiến', { type: 'nhom' }), Sel('ma_bo_mon', 'Bộ môn phụ trách (khi không suy được từ giảng viên mong muốn hoặc chuyên ngành)', departments)] },
    {
      title: 'Lập nhóm sinh viên', submitLabel: 'Lập nhóm',
      roles: ['GVU'],
      path: () => '/groups',
      validate: (v, s) => {
        const [min, max] = groupSize(s)
        const n = (v.members || []).length
        return n < min || n > max ? `Mỗi nhóm có ${min}–${max} sinh viên, đang chọn ${n}.` : ''
      },
      // cả nhóm cùng mong muốn một người thì điền sẵn; khai khác nhau thì để Giáo vụ chọn
      initial: fromWishes,
      body: (v, s) => ({ ...fromWishes(s, v), ...v }),
      warn: (s, v) => {
        const { wish, lecturer } = wishes(s, v.members)
        return wish.length && !lecturer ? `Chưa điền sẵn được giảng viên, vì các bạn khai khác nhau hoặc giảng viên chưa có tài khoản. Các bạn đã khai: ${wish.map(([n, w]) => `${n}: ${w}`).join('; ')}.` : ''
      },
      onChange: (name, val, v) => (name === 'members' && !val.includes(v.ma_truong_nhom) ? { ...v, ma_truong_nhom: '' } : v),
      fields: (s, v) => {
        const [min, max] = groupSize(s)
        return [
          F('members', `Thành viên (${min}–${max} sinh viên)`, { type: 'multi', max, options: (st) => ungrouped(st).map(ungroupedLabel(st)) }),
          Sel('ma_truong_nhom', 'Nhóm trưởng', (st) => (v.members || []).map((id) => [id, person(st, id)])),
          Opt('ten_nhom', 'Tên nhóm (để trống: đánh số tự động)'),
          Sel('ma_bo_mon', 'Bộ môn chủ quản (phụ trách phân công GVHD)', departments),
          Opt('nv1', 'Nguyện vọng giảng viên hướng dẫn', { type: 'select', options: lecturers }),
        ]
      },
    },
    { title: 'Đổi nhóm trưởng', submitLabel: 'Đổi nhóm trưởng', roles: ['GVU'], path: (v) => `/groups/${v.id}/leader`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_sv', 'Nhóm trưởng mới', groupMembers)], body: without('id') },
    {
      title: 'Thêm thành viên vào nhóm', submitLabel: 'Thêm vào nhóm',
      roles: ['GVU', 'TBM', 'BCN'],
      path: (v) => `/groups/${v.id}/add-member`,
      fields: [
        Sel('id', 'Nhóm', groups),
        Sel('ma_sv', 'Sinh viên chưa có nhóm', (s) => ungrouped(s).map(ungroupedLabel(s))),
      ],
      body: without('id'),
    },
    { title: 'Đăng ký đề tài và nộp đề cương', submitLabel: 'Nộp đề cương', roles: ['SV'], when: (s) => canRegister(s) && !closedOn(s, 'Đăng ký đề tài và nộp đề cương'), initial: fromForm, path: () => '/topics', body: (v, s) => ({ ...fromForm(s), ...v }), fields: (s) => [F('ten_de_tai', 'Tên đề tài'), ...(fromForm(s).loai_hoc_phan ? [] : [Sel('loai_hoc_phan', 'Loại', fixed([['DATN', 'Đồ án'], ['KLTN', 'Khóa luận']]))]), F('muc_tieu', 'Mục tiêu', { type: 'textarea' }), F('pham_vi', 'Phạm vi', { type: 'textarea' }), F('cong_nghe', 'Công nghệ sử dụng'), F('de_cuong_bm03_url', 'Tệp đề cương')] },
    { title: 'Nộp đơn xét riêng', submitLabel: 'Nộp đơn', roles: ['SV'], when: canPetition, path: () => '/bm01', fields: [F('ly_do', 'Lý do', { type: 'textarea' }), Opt('ma_gvhd_du_kien', 'Giảng viên dự kiến', { type: 'select', options: lecturers })] },
    { title: 'Phê duyệt đơn xét riêng', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/bm01/${v.id}/decide`, fields: (_s, v) => [Sel('id', 'Đơn', (s) => (s.don_bm01 || []).map((d) => [String(d.ma_bm01), `${person(s, d.ma_sv)} (${d.trang_thai})`])), approve(), ...(v.approve === '0' ? [F('ly_do', 'Lý do từ chối', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Rời nhóm hoặc gỡ thành viên', roles: ['SV', 'GVU', 'BCN'], submitLabel: (s) => (s.activeRole === 'SV' ? 'Rời nhóm' : 'Gỡ thành viên'), warn: (s, v) => (lastMember(s, v) ? 'Nhóm chỉ còn một người. Gỡ người này thì nhóm bị giải thể.' : s.activeRole === 'SV' ? `Chính bạn sẽ rời khỏi “${s.nhom_sv?.find((g) => String(g.ma_nhom) === v.id)?.ten_nhom || 'nhóm'}”. Muốn vào lại, bạn phải nhờ Giáo vụ Khoa thêm.` : ''), path: (v) => `/groups/${v.id}/remove-member`, fields: (s) => [Sel('id', 'Nhóm', groups), ...(s.activeRole === 'SV' ? [] : [Sel('ma_sv', 'Sinh viên', groupMembers)])], body: without('id') },
    {
      title: 'Đề xuất định mức hướng dẫn', submitLabel: 'Gửi đề xuất',
      roles: ['TBM'],
      path: () => '/quota',
      initial: myQuota,
      body: (v, s) => ({ ...myQuota(s), ...v }), // hộp thoại chỉ giữ ô đã sửa
      warn: (s, v) => quotaText(s, v.ma_bo_mon || myQuota(s).ma_bo_mon),
      fields: [Sel('ma_bo_mon', 'Bộ môn', (s) => { const b = myDepartment(s); return b ? [[b.ma_bo_mon, b.ten_bo_mon]] : departments(s) }), Sel('value', 'Số nhóm tối đa mỗi giảng viên', fixed([['2', '2 nhóm'], ['3', '3 nhóm']]))],
    },
    {
      title: 'Duyệt định mức hướng dẫn', submitLabel: 'Gửi quyết định',
      roles: ['BCN'],
      when: (s) => pendingQuotas(s).length > 0,
      path: () => '/quota',
      warn: (s, v) => quotaText(s, v.ma_bo_mon),
      fields: (_s, v) => [Sel('ma_bo_mon', 'Bộ môn có đề xuất chờ duyệt', (s) => pendingQuotas(s).map((b) => [b.ma_bo_mon, `${b.ten_bo_mon} (đề xuất ${b.dinh_muc_de_xuat} nhóm)`])), approve('Quyết định', { yes: 'Duyệt', no: 'Trả lại' }), ...(v.approve === '0' ? [F('ly_do', 'Lý do trả lại', { type: 'textarea' })] : [])],
    },
    { title: 'Phân công giảng viên hướng dẫn', submitLabel: 'Gửi đề xuất', roles: ['TBM'], path: (v) => `/groups/${v.id}/assign-gvhd`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_gvhd', 'Giảng viên (kèm tải hiện tại)', lecturersWithLoad), Opt('ly_do', 'Lý do (khi đổi người hướng dẫn)')], body: without('id') },
    { title: 'Duyệt phân công GVHD', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/groups/${v.id}/decide-gvhd`, warn: gvhdChange, fields: (_s, v) => [Sel('id', 'Nhóm', (s) => (s.nhom_sv || []).filter((g) => g.ma_gvhd_de_xuat).map((g) => [String(g.ma_nhom), `${g.ten_nhom} (${person(s, g.ma_gvhd_de_xuat)})`])), approve('Quyết định', { yes: 'Duyệt', no: 'Trả lại' }), ...(v.approve === '0' ? [F('ly_do', 'Lý do trả lại', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Duyệt đề cương', submitLabel: 'Gửi quyết định', roles: ['GV'], read: readOutline, path: (v) => `/topics/${v.id}/approve-outline`, fields: (s, v) => [pickTopic, approve('Quyết định', { no: 'Yêu cầu sửa' }), ...(v.approve === '0' ? [F('ly_do', 'Lý do cần sửa', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Nộp lại đề cương', submitLabel: 'Nộp lại đề cương', roles: ['SV'], warn: (s, v) => { const r = topic(s, v.id)?.yeu_cau_sua_de_cuong; return r ? `Cần sửa: ${r}` : '' }, initial: (s, v) => outline(s, v.id), path: (v) => `/topics/${v.id}/resubmit-outline`, fields: [pickTopic, F('ten_de_tai', 'Tên đề tài'), F('muc_tieu', 'Mục tiêu', { type: 'textarea' }), F('pham_vi', 'Phạm vi', { type: 'textarea' }), F('cong_nghe', 'Công nghệ sử dụng'), F('de_cuong_bm03_url', 'Đề cương mới')], body: ({ id, ...v }, s) => ({ ...outline(s, id), ...v }) },
  ],
}
