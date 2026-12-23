import { date } from '../labels.js'
import { closedOn } from '../rows.js'
import { person, topic, label, lecturers, departments, candidates, F, Opt, Sel, fixed, pickTopic, approve, without, empty, collect, perStudent, cohortTable, candidateTable } from './chung.js'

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
const groups = (s) => (s.nhom_sv || []).map((g) => [String(g.ma_nhom), g.ten_nhom])
const num = (name, text) => F(name, text, { type: 'number' })

// sinh viên được làm đồ án (Khoa đã duyệt danh sách hoặc duyệt đơn xét riêng) mà chưa có nhóm
const ungrouped = (s) => {
  const grouped = new Set((s.nhom_sv || []).filter((g) => g.ma_dot === s.dot_do_an?.ma_dot).flatMap((g) => g.thanh_vien.map((m) => m.ma_sv)))
  const petition = new Set((s.don_bm01 || []).filter((d) => d.trang_thai === 'DA_DUYET').map((d) => d.ma_sv))
  return (s.nguoi_dung || []).filter((u) => u.roles.includes('SV') && !grouped.has(u.ma_nd) && ((u.dk_trang_thai === 'DA_DUYET' && u.dk_ma_dot === s.dot_do_an?.ma_dot) || petition.has(u.ma_nd)))
}
const ungroupedLabel = (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd}) · ${[u.dk_loai_hoc_phan === 'KLTN' ? 'Khóa luận' : 'Đồ án', u.dk_ma_nhom ? 'mã nhóm ' + u.dk_ma_nhom : 'chưa có nhóm',
  u.dk_gvhd_nguyen_vong && 'muốn ' + u.dk_gvhd_nguyen_vong].filter(Boolean).join(', ')}`]
/** Nhóm của sinh viên ở đợt hiện tại đã có giảng viên hướng dẫn mà chưa đăng ký đề tài. */
export const canRegister = (s) => {
  const g = s.nhom_sv?.find((x) => x.ma_dot === s.dot_do_an?.ma_dot)
  return !!g?.ma_gvhd && !s.de_tai?.some((t) => t.ma_nhom === g.ma_nhom)
}
const groupMembers = (s, v) => (s.nhom_sv?.find((g) => String(g.ma_nhom) === String(v.id))?.thanh_vien || []).map((m) => [m.ma_sv, person(s, m.ma_sv)])
const groupSize = (s) => [s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3, s.dot_do_an?.cau_hinh_trong_so_json?.max_group_members ?? 5]

// loại học phần và tên đề tài dự kiến sinh viên đã khai trên form đăng ký
const fromForm = (s) => {
  const me = s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)
  return { loai_hoc_phan: me?.dk_loai_hoc_phan || '', ten_de_tai: me?.dk_ten_de_tai || '' }
}

// nội dung đang có của đề tài, điền sẵn khi nộp lại đề cương
const outline = (s, id) => {
  const t = topic(s, id) || {}
  return { ten_de_tai: t.ten_de_tai || '', muc_tieu: t.muc_tieu || '', pham_vi: t.pham_vi || '', cong_nghe: t.cong_nghe || '' }
}

// khớp với máy chủ (NhapDangKyService.remindStudents)
const remindList = (s, kind) => (s.nguoi_dung || []).filter((u) => u.roles.includes('SV') && !u.trang_thai_khoa
  && (kind === 'CHUA_NOP_FORM' ? !u.dk_ma_dot : u.dk_ma_dot === s.dot_do_an?.ma_dot && u.dk_trang_thai === 'KHONG_DU_DK'))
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
const pickedCohort = (s, v) => s.dot_cu?.find((d) => d.ma_dot === v.ma_dot) || s.dot_do_an || {}

export const dangKy = {
  name: 'Đăng ký đề tài',
  tables: [
    cohortTable,
    candidateTable,
    { title: 'Đơn xét riêng (BM-01)', kind: 'bm01', rows: (s) => s.don_bm01, cols: [['Sinh viên', 'ma_sv'], ['GVHD dự kiến', 'ma_gvhd_du_kien'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai'], ['Lý do từ chối', 'ly_do_tu_choi']] },
    { title: 'Nhóm sinh viên', kind: 'group', rows: (s) => s.nhom_sv, cols: [['Tên nhóm', 'ten_nhom'], ['Thành viên', (r) => r.members_text || r.thanh_vien.map((m) => m.ma_sv).join(', ')], ['Nguyện vọng', (r) => r.wishes_text || r.nguyen_vong.map((n) => n.ma_gv).join(', ')], ['GVHD', 'ma_gvhd'], ['GVHD chờ duyệt', 'ma_gvhd_de_xuat'], ['Trạng thái', 'trang_thai_nhom']] },
    { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['Trạng thái', 'trang_thai_de_tai'], ['Loại', 'loai_hoc_phan'], ['Mục tiêu, phạm vi, công nghệ', (r) => [r.muc_tieu, r.pham_vi, r.cong_nghe].filter(Boolean).join(' · ') || '—'], ['Trùng (%)', 'ty_le_trung_ai']] },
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
        if (name === 'ma_dot') { const d = pickedCohort(s, v); return { ...v, ...Object.fromEntries(DEADLINES.map(([k]) => [k, d[k] || ''])) } }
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
        for (const [k, label] of DEADLINES) {
          const x = g(k)
          if (x && ((d.ngay_bat_dau && x < d.ngay_bat_dau) || (d === s.dot_do_an && d.ngay_ket_thuc && x > d.ngay_ket_thuc))) {
            return d === s.dot_do_an ? `Mốc “${label}” phải nằm trong khoảng ${date(d.ngay_bat_dau)} đến ${date(d.ngay_ket_thuc)}.` : `Mốc “${label}” không được trước ngày ${date(d.ngay_bat_dau)}.`
          }
        }
        const cleared = DEADLINES.find(([k]) => v[k] === '' && d[k])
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
        const changed = DEADLINES.filter(([k]) => v[k] !== undefined && (v[k] || '') !== (d[k] || '')).map(([k, l]) => `${l}: ${day(d[k])} → ${day(v[k])}`)
        return changed.length ? `Đợt ${d.ma_dot} sẽ đổi ${changed.length} mốc. ${changed.join('; ')}.` : 'Bạn chưa đổi mốc nào.'
      },
      fields: (s, v) => [
        ...(s.dot_cu?.length ? [Sel('ma_dot', 'Đợt', (x) => [x.dot_do_an, ...x.dot_cu].map((d) => [d.ma_dot, `${d.ma_dot}${d === x.dot_do_an ? ' (hiện tại)' : ' (đợt trước)'}`]))] : []),
        ...DEADLINES.map(([n, l]) => Opt(n, l, { type: 'date', min: pickedCohort(s, v || {}).ngay_bat_dau })),
      ],
    },
    { title: 'Nhập danh sách đăng ký và tạo tài khoản', roles: ['GVU'], submitLabel: 'Nhập danh sách', path: () => '/course-registration/import', fields: [F('rows', 'Tệp Excel xuất từ form đăng ký', { type: 'xlsx' })], confirm: 'Học phí và kỷ luật của sinh viên mới được để là đạt. Ai còn nợ học phí hoặc đang bị kỷ luật thì ghi nhận lại trước khi rà soát.' },
    { title: 'Gửi tài khoản cho sinh viên', roles: ['GVU'], submitLabel: 'Gửi email', confirm: 'Mỗi sinh viên nhận tên đăng nhập và mật khẩu tạm mới qua email. Mật khẩu tạm gửi trước đó (nếu có) hết hiệu lực.', path: () => '/course-registration/send-accounts', fields: [Opt('ma_sv', 'Sinh viên (để trống: gửi cho mọi bạn chưa được cấp tài khoản)', { type: 'select', options: (s) => candidates(s).map(label) })] },
    { title: 'Gửi email nhắc sinh viên', roles: ['GVU'], submitLabel: 'Gửi email', path: () => '/course-registration/remind', warn: (s, v) => (v.doi_tuong ? `Có ${remindList(s, v.doi_tuong).length} sinh viên thuộc nhóm này.` : ''), fields: [Sel('doi_tuong', 'Nhắc nhóm sinh viên', fixed([['CHUA_NOP_FORM', 'Chưa nộp form đăng ký'], ['CHUA_DU_DK', 'Chưa đủ điều kiện']])), Opt('loi_nhan', 'Lời nhắn thêm (ví dụ: đường dẫn form, hạn nộp)', { type: 'textarea' })] },
    { title: 'Đối chiếu tự động 4 điều kiện', submitLabel: 'Đối chiếu', roles: ['GVU'], path: () => '/course-registration/auto-check', fields: [num('so_tc_toi_thieu', 'Số tín chỉ tích lũy tối thiểu')] },
    { title: 'Rà soát điều kiện tham gia', submitLabel: 'Lưu kết quả rà soát', roles: ['GVU'], path: (v) => `/course-registration/${v.id}/review`, fields: [Sel('id', 'Sinh viên', (s) => candidates(s).map(label)), approve('Kết quả (tín chỉ, môn bắt buộc, học phí, kỷ luật)', { name: 'eligible', yes: 'Đủ điều kiện', no: 'Không đủ điều kiện' }), Opt('ghi_chu', 'Điều kiện còn thiếu', { type: 'textarea' })], body: without('id') },
    { title: 'Duyệt sinh viên đủ điều kiện', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: () => '/course-registration/approve', fields: [Sel('ma_sv', 'Sinh viên', (s) => candidates(s).filter((u) => u.dk_trang_thai === 'DU_DK').map(label)), approve('Quyết định', { yes: 'Duyệt', no: 'Không duyệt' }), Opt('ghi_chu', 'Lý do (khi không duyệt)', { type: 'textarea' })] },
    { title: 'Duyệt tất cả đủ điều kiện', submitLabel: 'Duyệt tất cả', when: (s) => candidates(s).some((u) => u.dk_trang_thai === 'DU_DK'), confirm: 'Thao tác này sẽ duyệt toàn bộ sinh viên đang ở trạng thái Đủ điều kiện.', warn: (s) => `Có ${candidates(s).filter((u) => u.dk_trang_thai === 'DU_DK').length} sinh viên sẽ được duyệt.`, roles: ['BCN'], path: () => '/course-registration/approve', fields: [], body: empty },
    { title: 'Phê duyệt đề tài', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/topics/${v.id}/approve-topic`, fields: [pickTopic, approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa hoặc đổi đề tài' }), Opt('ly_do', 'Lý do (khi trả lại)', { type: 'textarea' })], body: without('id') },
    { title: 'Lập nhóm theo mã nhóm trên form', roles: ['GVU'], when: (s) => ungrouped(s).some((u) => u.dk_ma_nhom), submitLabel: 'Lập nhóm', path: () => '/groups/from-form', confirm: 'Các bạn đủ điều kiện khai cùng mã nhóm được xếp vào một nhóm. Mã nhóm chưa đủ người hoặc khai không thống nhất sẽ được báo lại, không lập.', fields: [Sel('ma_bo_mon', 'Bộ môn phụ trách (khi không suy được từ giảng viên mong muốn hoặc chuyên ngành)', departments)] },
    {
      title: 'Lập nhóm sinh viên', submitLabel: 'Lập nhóm',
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
    { title: 'Đổi nhóm trưởng', submitLabel: 'Đổi nhóm trưởng', roles: ['GVU'], path: (v) => `/groups/${v.id}/leader`, fields: [Sel('id', 'Nhóm', groups), Sel('ma_sv', 'Nhóm trưởng mới', groupMembers)], body: without('id') },
    {
      title: 'Thêm thành viên vào nhóm', submitLabel: 'Thêm vào nhóm',
      roles: ['GVU', 'TBM', 'BCN'],
      path: (v) => `/groups/${v.id}/add-member`,
      fields: [
        Sel('id', 'Nhóm', groups),
        Sel('ma_sv', 'Sinh viên chưa có nhóm', (s) => ungrouped(s).map(ungroupedLabel)),
      ],
      body: without('id'),
    },
    { title: 'Đăng ký đề tài và nộp đề cương', submitLabel: 'Nộp đề cương', roles: ['SV'], when: (s) => canRegister(s) && !closedOn(s, 'Đăng ký đề tài và nộp đề cương'), initial: fromForm, path: () => '/topics', body: (v, s) => ({ ...fromForm(s), ...v }), fields: (s) => [F('ten_de_tai', 'Tên đề tài'), ...(fromForm(s).loai_hoc_phan ? [] : [Sel('loai_hoc_phan', 'Loại', fixed([['DATN', 'Đồ án'], ['KLTN', 'Khóa luận']]))]), F('muc_tieu', 'Mục tiêu', { type: 'textarea' }), F('pham_vi', 'Phạm vi', { type: 'textarea' }), F('cong_nghe', 'Công nghệ sử dụng'), F('de_cuong_bm03_url', 'Tệp đề cương')] },
    { title: 'Nộp đơn xét riêng (BM-01)', submitLabel: 'Nộp đơn', roles: ['SV'], when: (s) => !s.don_bm01?.length, path: () => '/bm01', fields: [F('ly_do', 'Lý do', { type: 'textarea' }), Opt('ma_gvhd_du_kien', 'Giảng viên dự kiến', { type: 'select', options: lecturers })] },
    { title: 'Phê duyệt đơn xét riêng (BM-01)', submitLabel: 'Gửi quyết định', roles: ['GV', 'BCN'], path: (v) => `/bm01/${v.id}/decide`, fields: (_s, v) => [Sel('id', 'Đơn', (s) => (s.don_bm01 || []).map((d) => [String(d.ma_bm01), `${person(s, d.ma_sv)} (${d.trang_thai})`])), approve(), ...(v.approve === '0' ? [F('ly_do', 'Lý do từ chối', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Rời nhóm hoặc gỡ thành viên', roles: ['SV', 'GVU', 'BCN'], submitLabel: (s) => (s.activeRole === 'SV' ? 'Rời nhóm' : 'Gỡ thành viên'), warn: (s, v) => (s.activeRole === 'SV' ? `Chính bạn sẽ rời khỏi “${s.nhom_sv?.find((g) => String(g.ma_nhom) === v.id)?.ten_nhom || 'nhóm'}”. Muốn vào lại, bạn phải nhờ Giáo vụ Khoa thêm.` : ''), path: (v) => `/groups/${v.id}/remove-member`, fields: (s) => [Sel('id', 'Nhóm', groups), ...(s.activeRole === 'SV' ? [] : [Sel('ma_sv', 'Sinh viên', groupMembers)])], body: without('id') },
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
    { title: 'Duyệt đề cương', submitLabel: 'Gửi quyết định', roles: ['GV'], path: (v) => `/topics/${v.id}/approve-outline`, fields: (s, v) => [pickTopic, approve('Quyết định', { no: 'Yêu cầu sửa' }), ...(v.approve === '1' ? perStudent(s, v.id, 'a12:', 'Điểm đề cương') : [Opt('ly_do', 'Lý do cần sửa', { type: 'textarea' })])], body: (v) => ({ approve: v.approve, ly_do: v.ly_do, a12_scores: collect(v, 'a12:') }) },
    { title: 'Nộp lại đề cương', submitLabel: 'Nộp lại đề cương', roles: ['SV'], warn: (s, v) => { const r = topic(s, v.id)?.yeu_cau_sua_de_cuong; return r ? `Cần sửa: ${r}` : '' }, initial: (s, v) => outline(s, v.id), path: (v) => `/topics/${v.id}/resubmit-outline`, fields: [pickTopic, F('ten_de_tai', 'Tên đề tài'), F('muc_tieu', 'Mục tiêu', { type: 'textarea' }), F('pham_vi', 'Phạm vi', { type: 'textarea' }), F('cong_nghe', 'Công nghệ sử dụng'), F('de_cuong_bm03_url', 'Đề cương mới')], body: ({ id, ...v }, s) => ({ ...outline(s, id), ...v }) },
  ],
}
