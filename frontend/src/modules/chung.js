// Hàm và hằng dùng chung cho các phân hệ trong thư mục này.

export const person = (s, id) => s.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id || ''
export const topic = (s, id) => s.de_tai?.find((t) => String(t.ma_de_tai) === String(id))
export const topicName = (s, id) => topic(s, id)?.ten_de_tai || id
export const students = (s, id) => s.nhom_sv?.find((g) => g.ma_nhom === topic(s, id)?.ma_nhom)?.thanh_vien.map((m) => m.ma_sv) || []
export const label = (u) => [u.ma_nd, `${u.ho_ten} (${u.ma_nd})`]
export const lecturers = (s) => {
  const list = (s.nguoi_dung || []).filter((u) => u.roles.includes('GV'))
  const dup = new Set(list.filter((u, i) => list.some((x, j) => i !== j && x.ho_ten === u.ho_ten)).map((u) => u.ho_ten))
  return list.map((u) => {
    const nm = dup.has(u.ho_ten) ? `${u.ho_ten} (${u.ma_nd})` : u.ho_ten
    return [u.ma_nd, u.ma_bo_mon ? `${nm} · ${u.ma_bo_mon}` : nm]
  })
}
export const departments = (s) => (s.bo_mon || []).map((b) => [b.ma_bo_mon, b.ten_bo_mon])
const topics = (s) => (s.de_tai || []).map((t) => [String(t.ma_de_tai), t.ten_de_tai])
export const councils = (s) => (s.hoi_dong || []).map((h) => [String(h.ma_hd), `${h.ten_hd} (${h.loai_hd})`])
export const councilTopics = (s, v) => (s.phan_bo_de_tai_hoi_dong || []).filter((p) => String(p.ma_hd) === v.hd).map((p) => [String(p.ma_de_tai), topicName(s, p.ma_de_tai)])
// chỉ danh sách đăng ký của đợt hiện tại; máy chủ từ chối xét sinh viên đăng ký ở đợt khác
export const candidates = (s) => (s.nguoi_dung || []).filter((u) => u.dk_trang_thai && u.dk_ma_dot === s.dot_do_an?.ma_dot)

// sinh viên có đơn xét riêng được duyệt thì coi như Khoa đã duyệt; khớp với NhapDangKyService.daDuyet
const petitioned = (s, u) => (s.don_bm01 || []).some((d) => d.ma_sv === u.ma_nd && d.trang_thai === 'DA_DUYET')
export const approved = (s) => candidates(s).filter((u) => u.dk_trang_thai === 'DA_DUYET' || petitioned(s, u))
export const ineligible = (s) => candidates(s).filter((u) => u.dk_trang_thai === 'KHONG_DU_DK' && !petitioned(s, u))

export const F = (name, text, more = {}) => ({ name, label: text, required: true, ...more })
export const Opt = (name, text, more = {}) => F(name, text, { required: false, ...more })
export const Sel = (name, text, options, more = {}) => F(name, text, { type: 'select', options, ...more })
export const fixed = (list) => () => list
export const pickTopic = Sel('id', 'Đề tài', topics)
export const approve = (text = 'Quyết định', more = {}) => F('approve', text, { type: 'bool', ...more })
// bỏ khóa chỉ dùng để dựng đường dẫn khỏi nội dung gửi đi
export const without = (...keys) => (v) => Object.fromEntries(Object.entries(v).filter(([k]) => !keys.includes(k)))
export const empty = () => ({})
// gom các ô "tiền tố:mã" thành đối tượng {mã: giá trị}
export const collect = (v, prefix) => Object.fromEntries(Object.entries(v).filter(([k]) => k.startsWith(prefix)).map(([k, x]) => [k.slice(prefix.length), x]))
// mỗi loại điểm một cột, mỗi sinh viên một dòng: cols = [[tiền tố, tên cột, chú thích]]
export const perStudent = (s, id, title, cols) => students(s, id).flatMap((sv) => cols.map(([prefix, text, note]) => F(prefix + sv, `${text}: ${person(s, sv)}`, {
  type: 'number', min: 0, max: 10, decimals: 1, cell: { title, row: sv, rowName: person(s, sv), col: prefix, colName: text, note } })))
export const GRADE_HEAD = ['Sinh viên', ['Quá trình', 'A11 · 5%'], ['Hướng dẫn', 'A12 · 10%'], ['BC1', 'A13 · 15%'], ['BC2', 'A14 · 15%'], ['Bảo vệ', 'A22 · 55%'], 'Tổng kết']
// kết quả của một sinh viên ở một buổi bảo vệ
export const sessionResult = (r) => (r ? (r.ket_qua === 'DAT' ? 'Đạt' : r.vang ? 'Không đạt (vắng)' : 'Không đạt') : null)
export const gradeRow = (name, d) => [name, d.a11_5, d.a12_10, d.a13_15, d.a14_15, d.a22_55, d.diem_tong_ket]

// Bảng hiện ở nhiều phân hệ. Nút theo dòng chỉ hiện khi trang có bảng đúng kind (rows.js).
export const topicTable = { title: 'Đề tài', kind: 'topic', rows: (s) => s.de_tai, cols: [['Tên đề tài', 'ten_de_tai'], ['Sinh viên', (r) => r.members_list], ['GVHD', (r) => r.gvhd], ['Trạng thái', 'trang_thai_de_tai']] }
const DOCUMENTS = { DE_CUONG_BM03: 'Đề cương', BAO_CAO_BM11: 'Báo cáo sau chỉnh sửa', SUA_PHAN_BIEN: 'Bản sửa theo góp ý phản biện',
  HSBV_PHIEU_TT: 'Hồ sơ bảo vệ đã thay, phiếu thông tin', HSBV_BAO_CAO: 'Hồ sơ bảo vệ đã thay, báo cáo', HSBV_TOM_TAT: 'Hồ sơ bảo vệ đã thay, bản tóm tắt', HSBV_SLIDE: 'Hồ sơ bảo vệ đã thay, slide', HSBV_MA_NGUON: 'Hồ sơ bảo vệ đã thay, mã nguồn' }
export const documentKind = (x) => DOCUMENTS[x.loai_tai_lieu] || x.loai_tai_lieu

// Từng lần góp ý của giảng viên phản biện, cũ trước mới sau; góp ý sinh viên chưa trả lời nằm cuối.
export function reviewRounds(s, id) {
  return (s.de_tai || []).filter((t) => id === undefined || t.ma_de_tai === id).flatMap((t) => {
    const done = (s.lich_su_tai_lieu || []).filter((x) => x.ma_de_tai === t.ma_de_tai && x.loai_tai_lieu === 'SUA_PHAN_BIEN').sort((a, b) => a.phien_ban - b.phien_ban)
    const waiting = t.pb_yeu_cau_sua && !t.pb_phan_hoi ? [{ ma_de_tai: t.ma_de_tai, phien_ban: (done.at(-1)?.phien_ban || 0) + 1, gop_y: t.pb_yeu_cau_sua, tra_loi: 'Chưa trả lời' }] : []
    return [...done, ...waiting]
  })
}

export const cohortTable = { title: 'Đợt đồ án', roles: ['ADMIN', 'BCN', 'GVU', 'TBM'], rows: (s) => s.dot, cols: [['Mã đợt', 'ma_dot'], ['Năm học', 'nam_hoc'], ['Bắt đầu', 'ngay_bat_dau'], ['Kết thúc', 'ngay_ket_thuc'], ['Hiện tại', 'la_dot_hien_tai'], ['Số nhóm', (r) => r.thong_ke.so_nhom], ['Số đề tài', (r) => r.thong_ke.so_de_tai]] }
export const candidateTable = { title: 'Đăng ký làm đồ án, khóa luận', kind: 'candidate', roles: ['SV', 'GVU', 'BCN'], rows: (s) => candidates(s), cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Trạng thái', 'dk_trang_thai'], ['Lớp', 'lop_hanh_chinh'], ['Loại', 'dk_loai_hoc_phan'], ['Chuyên ngành', 'chuyen_nganh'], ['Tín chỉ', 'so_tc_tich_luy'], ['Môn chưa học', 'dk_mon_chua_hoc'], ['Mã nhóm khai', 'dk_ma_nhom'], ['Giảng viên mong muốn', 'dk_gvhd_nguyen_vong'], ['Ghi chú', (r) => [r.dk_ghi_chu, r.dot_khac && `Cần xem lại: ${r.dot_khac}`].filter(Boolean).join('. ')], ['Đủ học phí', 'hoc_phi_ok'], ['Không kỷ luật', 'ky_luat_ok'], ['Đủ sức khỏe', 'suc_khoe_ok']] }
export const postponeTable = { title: 'Đơn xin hoãn bảo vệ', kind: 'hoan', roles: ['SV', 'BCN', 'GVU'], rows: (s) => s.don_hoan_bao_ve, cols: [['Sinh viên', 'ma_sv'], ['Hội đồng', 'ten_hd'], ['Đề tài', 'ma_de_tai'], ['Lý do', 'ly_do'], ['Ngày nộp', 'ngay_nop'], ['Trạng thái', 'trang_thai'], ['Lý do từ chối', 'ly_do_tu_choi']] }
export const slotTable = { title: 'Đề tài trong hội đồng', kind: 'slot', rows: (s) => s.phan_bo_de_tai_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['STT', 'thu_tu_bao_cao'], ['Đề tài', 'ma_de_tai'], ['Sinh viên', (r) => r.members_list]] }
