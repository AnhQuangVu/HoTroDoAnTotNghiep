// Việc đang chờ chính người đăng nhập, kèm hạn của đợt (FR-09.4: nhắc hạn trên màn hình).
// Dùng lại điều kiện của nút trên từng dòng (rows.js), thêm điều kiện "chưa làm".
import { cohortOf, defenseDay, closedOn, myRevision, needDiary, oldCohort, ROW_ACTIONS, shortOf, signable, toRedo, unreviewed, weekly } from './rows.js'
import { canPetition, canRegister, pendingQuotas, ungrouped, waitingAccount } from './modules/dangKy.js'
import { date } from './labels.js'
import { needCouncil } from './modules/hoiDong.js'

const groupOf = (s, t) => s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)
const topicName = (s, id) => s.de_tai?.find((t) => t.ma_de_tai === id)?.ten_de_tai || ''
const submitted = (s, t, moc) => s.nop_san_pham_dot?.some((n) => n.ma_de_tai === t.ma_de_tai && n.moc_tien_do === moc)
const reviewed = (s, t, type) => s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && n.loai_phieu === type)
// phiếu đã có nhưng thiếu A11 hoặc A12 thì chưa lập được biên bản bảo vệ
const missingGuide = (s, t) => t.trang_thai_de_tai === 'DU_DK_BAO_VE' && s.diem_hoc_phan_sv?.some((d) => d.ma_de_tai === t.ma_de_tai && (d.a11_5 == null || d.a12_10 == null))
const scored = (s, p) => s.bien_ban_hoi_dong?.some((b) => b.ma_hd === p.ma_hd && b.ma_de_tai === p.ma_de_tai && !b.sai_lech)

// [phân hệ, thao tác, việc, dữ liệu, điều kiện chưa làm, cột hạn, mốc điền sẵn khi nộp]
const RULES = [
  ['Đăng ký đề tài', 'Rà soát điều kiện tham gia', 'Rà soát điều kiện tham gia', 'nguoi_dung', (s, u) => u.dk_trang_thai === 'CHO_RA_SOAT', null],
  ['Đăng ký đề tài', 'Duyệt sinh viên đủ điều kiện', 'Duyệt sinh viên đủ điều kiện', 'nguoi_dung', null, null],
  ['Đăng ký đề tài', 'Phê duyệt đề tài', 'Phê duyệt đề tài', 'de_tai', null, 'han_nop_de_cuong'],
  ['Đăng ký đề tài', 'Phê duyệt đơn xét riêng', 'Phê duyệt đơn xét riêng', 'don_bm01', null, 'han_nop_don_bm01'],
  ['Đăng ký đề tài', 'Phân công giảng viên hướng dẫn', 'Phân công giảng viên hướng dẫn', 'nhom_sv', (s, g) => !g.ma_gvhd && !g.ma_gvhd_de_xuat, 'han_dang_ky_nhom'],
  ['Đăng ký đề tài', 'Thêm thành viên vào nhóm', 'Thêm thành viên cho nhóm thiếu người', 'nhom_sv', (s, g) => s.activeRole === 'GVU' && shortOf(s, g) > 0, 'han_dang_ky_nhom'],
  ['Đăng ký đề tài', 'Duyệt phân công GVHD', 'Duyệt phân công GVHD', 'nhom_sv', null, 'han_dang_ky_nhom'],
  ['Đăng ký đề tài', 'Duyệt đề cương', 'Duyệt đề cương', 'de_tai', null, 'han_nop_de_cuong'],
  ['Đăng ký đề tài', 'Nộp lại đề cương', 'Sửa và nộp lại đề cương', 'de_tai', null, 'han_nop_de_cuong'],
  ['Thực hiện đề tài', 'Duyệt đổi tên đề tài', 'Duyệt đổi tên đề tài', 'yeu_cau_doi_de_tai', null, 'han_doi_de_tai'],
  // mỗi đề tài một việc, mở bài chờ lâu nhất
  ['Thực hiện đề tài', 'Xác nhận nhật ký tiến độ', 'Xác nhận nhật ký tiến độ', 'nop_san_pham_dot', (s, n) => unreviewed(s, n.ma_de_tai)[0]?.ma_nop === n.ma_nop, null],
  ['Thực hiện đề tài', 'Nộp hồ sơ báo cáo', 'Sửa và nộp lại nhật ký tuần', 'de_tai', (s, t) => toRedo(s, t.ma_de_tai).length > 0, null, 'TUAN_BM04'],
  ['Thực hiện đề tài', 'Nộp hồ sơ báo cáo', 'Nộp nhật ký tuần', 'de_tai', needDiary, null, 'TUAN_BM04'],
  ['Thực hiện đề tài', 'Xét điều kiện sinh viên tham gia báo cáo', 'Xét điều kiện sinh viên tham gia BC1', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DANG_THUC_HIEN', 'han_nop_bc1'],
  ['Thực hiện đề tài', 'Xét điều kiện sinh viên tham gia báo cáo', 'Xét điều kiện sinh viên tham gia BC2', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DA_CHAM_BC1', 'han_nop_bc2'],
  ['Thực hiện đề tài', 'Nộp hồ sơ báo cáo', 'Nộp báo cáo giữa kỳ (BC1)', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DU_DK_BC1' && (!submitted(s, t, 'BC1') || t.yeu_cau_bo_sung_bc), 'han_nop_bc1', 'BC1'],
  ['Thực hiện đề tài', 'Nộp hồ sơ báo cáo', 'Nộp báo cáo chuyên môn (BC2)', 'de_tai', (s, t) => t.trang_thai_de_tai === 'DU_DK_BC2' && (!submitted(s, t, 'BC2') || t.yeu_cau_bo_sung_bc), 'han_nop_bc2', 'BC2'],
  ['Thực hiện đề tài', 'Tiếp nhận hồ sơ báo cáo', 'Tiếp nhận hồ sơ báo cáo', 'de_tai', null, null],
  ['Xét bảo vệ', 'Đăng ký bảo vệ', 'Đăng ký bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Duyệt đơn đăng ký bảo vệ', 'Duyệt đơn đăng ký bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Nộp hồ sơ đăng ký bảo vệ', 'Nộp hồ sơ đăng ký bảo vệ', 'de_tai', (s, t) => !s.ho_so_bao_ve_bm09?.some((h) => h.ma_de_tai === t.ma_de_tai && !h.yeu_cau_bo_sung), 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Kiểm tra hồ sơ bảo vệ', 'Kiểm tra hồ sơ bảo vệ', 'de_tai', null, 'han_nop_ho_so_bv'],
  ['Xét bảo vệ', 'Kết luận không đủ điều kiện bảo vệ', 'Kết luận không đủ điều kiện bảo vệ', 'de_tai', null, null],
  ['Xét bảo vệ', 'Phân công phản biện', 'Phân công phản biện', 'de_tai', (s, t) => !t.ma_gvpb && !t.ma_gvpb_de_xuat, 'han_bao_ve'],
  ['Xét bảo vệ', 'Duyệt phân công phản biện', 'Duyệt phân công phản biện', 'de_tai', null, 'han_bao_ve'],
  ['Xét bảo vệ', 'Nộp bản sửa theo góp ý phản biện', 'Nộp bản sửa theo góp ý phản biện', 'de_tai', (s, t) => !t.pb_phan_hoi, 'han_bao_ve'],
  ['Xét bảo vệ', 'Lập phiếu nhận xét và chấm điểm', 'Viết phiếu nhận xét', 'de_tai', (s, t) => (t.ma_gvpb === s.currentUserId ? !reviewed(s, t, 'BM08_GVPB') : !reviewed(s, t, 'BM07_GVHD') || missingGuide(s, t)), 'han_bao_ve'],
  ['Hội đồng', 'Lập lại hội đồng', 'Lập lại hội đồng theo yêu cầu của Khoa', 'hoi_dong', null, null],
  ['Hội đồng', 'Phê duyệt hội đồng', 'Phê duyệt hội đồng', 'hoi_dong', null, 'han_bao_ve'],
  ['Hội đồng', 'Duyệt đơn xin hoãn bảo vệ', 'Duyệt đơn xin hoãn bảo vệ', 'don_hoan_bao_ve', null, null],
  ['Hội đồng', 'Xếp phòng hội đồng', 'Xếp phòng hội đồng', 'hoi_dong', (s, h) => h.trang_thai === 'CHO_XEP_PHONG', 'han_bao_ve'],
  ['Hội đồng', 'Công bố lịch hội đồng', 'Công bố lịch hội đồng', 'hoi_dong', (s, h) => h.trang_thai === 'DA_DUYET_CHO_CONG_BO', 'han_bao_ve'],
  ['Điểm', 'Chấm điểm hội đồng', 'Chấm điểm hội đồng', 'phan_bo_de_tai_hoi_dong', (s, p) => !s.phieu_cham_hoi_dong?.some((x) => x.ma_hd === p.ma_hd && x.ma_de_tai === p.ma_de_tai && x.ma_gv === s.currentUserId), 'han_bao_ve'],
  ['Điểm', 'Nhập điểm và lập biên bản hội đồng', 'Nhập điểm và lập biên bản hội đồng', 'phan_bo_de_tai_hoi_dong', (s, p) => !scored(s, p), 'han_bao_ve'],
  ['Điểm', 'Ký xác nhận biên bản hội đồng', 'Ký xác nhận biên bản', 'phan_bo_de_tai_hoi_dong', null, 'han_bao_ve'],
  ['Điểm', 'Đối chiếu biên bản giấy', 'Đối chiếu biên bản giấy', 'phan_bo_de_tai_hoi_dong', null, 'han_bao_ve'],
  ['Điểm', 'Nộp bản chỉnh sửa sau bảo vệ', 'Nộp bản chỉnh sửa sau bảo vệ', 'de_tai', (s, t) => !myRevision(s, t) || !!s.xac_nhan_chinh_sua_bm11?.some((x) => x.ma_de_tai === t.ma_de_tai && x.yeu_cau_sua_tiep), 'han_chinh_sua_bm11'],
  ['Điểm', 'Ký xác nhận chỉnh sửa sau bảo vệ', 'Ký xác nhận chỉnh sửa sau bảo vệ', 'xac_nhan_chinh_sua_bm11', null, 'han_chinh_sua_bm11'],
  ['Điểm', 'Khóa sổ học phần', 'Khóa sổ học phần', 'de_tai', null, null],
]

const DAY = 86400000

// Mốc bảo vệ của đợt là mốc chung: đã có lịch họp thì hạn là ngày họp.
// Ký và đối chiếu biên bản làm sau buổi họp nên không sớm hơn mốc chung.
const AFTER_MEETING = ['Ký xác nhận biên bản hội đồng', 'Đối chiếu biên bản giấy']
const beforeDefense = (h, action) => !!h && h.loai_hd !== 'BAO_VE' && AFTER_MEETING.includes(action)
function dueOf(state, row, action, deadline) {
  const h = row.ma_hd && state.hoi_dong?.find((x) => x.ma_hd === row.ma_hd)
  // biên bản BC1, BC2 phải xong trước khi lập hội đồng bảo vệ, tức trong thời gian nộp hồ sơ bảo vệ
  const general = deadline && cohortOf(state, row)?.[beforeDefense(h, action) ? 'han_nop_ho_so_bv' : deadline]
  if (deadline !== 'han_bao_ve') return general
  const day = h ? h.ca_hop?.slice(0, 10) : defenseDay(state, row.ma_de_tai)
  if (!day) return general
  return AFTER_MEETING.includes(action) && general > day ? general : day
}

// allowed(thao tác): vai trò hiện tại có quyền làm thao tác đó không.
export function tasks(state, allowed) {
  if (!state.de_tai) return []
  const today = Date.parse(new Date().toLocaleDateString('sv-SE'))
  const out = []
  for (const [module, action, title, key, pending, deadline, moc] of RULES) {
    if (!allowed(action)) continue
    const waiting = (state[key] || []).filter((row) => ROW_ACTIONS[action].when(row, state) && (!pending || pending(state, row)))
    // focus: dòng cần mở và nổi bật khi bấm “Mở”
    const focus = (row) => ({ action, moc, preset: JSON.stringify(ROW_ACTIONS[action].preset(row)) })
    if (key === 'nguoi_dung') { // cả đợt có thể có hàng trăm sinh viên: gộp thành một việc, mở ra bảng đã lọc
      const [first] = waiting
      if (first) out.push({ module, title, about: waiting.length > 1 ? `${waiting.length} sinh viên` : first.ho_ten, due: null, days: null, focus: { ...focus(first), status: first.dk_trang_thai } })
      continue
    }
    for (const row of waiting) {
      const t = key === 'de_tai' ? row : null
      const weeks = moc === 'TUAN_BM04' ? toRedo(state, row.ma_de_tai) : key === 'nop_san_pham_dot' ? unreviewed(state, row.ma_de_tai) : []
      const week = weeks.length ? ` · tuần ${weeks.map((n) => n.tuan_thu).join(', ')}` : moc === 'TUAN_BM04' ? ` · ${weekly(state, row.ma_de_tai).length ? 'đã hơn 7 ngày chưa nộp' : 'nhóm chưa nộp lần nào'}` : ''
      const about = t?.ten_de_tai || row.ho_ten || row.ten_nhom || row.ten_hd || row.ten_moi || topicName(state, row.ma_de_tai) || groupOf(state, row)?.ten_nhom || state.nguoi_dung?.find((u) => u.ma_nd === row.ma_sv)?.ho_ten || row.ma_sv
      const h = key === 'phan_bo_de_tai_hoi_dong' && state.hoi_dong?.find((x) => x.ma_hd === row.ma_hd) // một đề tài qua nhiều hội đồng
      const council = h ? ` · ${h.ten_hd}${beforeDefense(h, action) ? ' · cần xong trước khi lập hội đồng bảo vệ' : ''}` : ''
      const due = dueOf(state, row, action, deadline)
      const closed = moc === 'TUAN_BM04' ? '' : closedOn(state, moc || action, row)
      const old = oldCohort(state, row)
      out.push({ module, title, about: (old ? `${about} (đợt trước, ${old})` : about) + week + council, due, days: due ? Math.round((Date.parse(due) - today) / DAY) : null, focus: focus(row), closed })
    }
  }
  // việc làm bằng nút đầu trang, không gắn với dòng nào
  if (allowed('Duyệt định mức hướng dẫn')) {
    const list = pendingQuotas(state)
    if (list.length) out.push({ module: 'Đăng ký đề tài', title: 'Duyệt định mức hướng dẫn', about: list.map((b) => b.ten_bo_mon).join(', '), due: null, days: null, focus: { action: 'Duyệt định mức hướng dẫn' } })
  }
  if (allowed('Lập hội đồng')) {
    for (const [kind, title, deadline] of [['BC1', 'Lập hội đồng BC1', 'han_nop_bc1'], ['BC2', 'Lập hội đồng BC2', 'han_nop_bc2'], ['BAO_VE', 'Lập hội đồng bảo vệ', 'han_bao_ve']]) {
      const list = needCouncil(state, kind)
      if (!list.length) continue
      const again = list.filter((t) => t.trang_thai_de_tai !== `DU_DK_${kind}`).length // bảo vệ lần 2 hoặc được hoãn: không theo hạn của đợt
      // có đề tài đợt trước thì lấy hạn sớm nhất
      const retake = list.map((t) => t.han_bao_ve_lai).filter(Boolean).sort()[0] // hết 45 ngày thì không bảo vệ lần 2 được nữa
      const due = retake || (again === list.length ? null : list.filter((t) => t.trang_thai_de_tai === `DU_DK_${kind}`).map((t) => cohortOf(state, t)?.[deadline]).filter(Boolean).sort()[0])
      out.push({ module: 'Hội đồng', title, focus: { action: 'Lập hội đồng', start: { loai_hd: kind } }, about: `${list.length} đề tài${again ? `, trong đó ${again} đề tài có sinh viên chờ bảo vệ buổi sau` : ''}${retake ? `, bảo vệ lần 2 muộn nhất ngày ${date(retake)}` : ''}`, due, days: due ? Math.round((Date.parse(due) - today) / DAY) : null })
    }
  }
  // hội đồng đã công bố mà mình phải dự, từ ngày mai trở đi (hôm nay đã có việc chấm điểm)
  if (state.activeRole === 'GV') {
    for (const h of state.hoi_dong || []) {
      const day = h.ca_hop?.slice(0, 10)
      const days = Math.round((Date.parse(day) - today) / DAY)
      if (h.trang_thai !== 'DA_CONG_BO' || !(days > 0) || !h.thanh_vien?.some((m) => m.ma_gv === state.currentUserId)) continue
      out.push({ module: 'Hội đồng', title: 'Dự họp hội đồng', about: `${h.ten_hd}, ${h.ca_hop.slice(11, 16)}${h.phong_hoc ? `, phòng ${h.phong_hoc}` : ''}`, due: day, days })
    }
  }
  if (allowed('Lập nhóm sinh viên')) {
    const n = ungrouped(state).length
    const due = state.dot_do_an?.han_dang_ky_nhom
    if (n) out.push({ module: 'Đăng ký đề tài', title: 'Lập nhóm sinh viên', about: `${n} sinh viên chưa có nhóm`, due, days: due ? Math.round((Date.parse(due) - today) / DAY) : null, focus: { action: 'Lập nhóm sinh viên' } })
  }
  if (allowed('Gửi tài khoản cho sinh viên')) {
    const n = waitingAccount(state).length
    if (n) out.push({ module: 'Đăng ký đề tài', title: 'Gửi tài khoản cho sinh viên', about: `${n} sinh viên Khoa đã duyệt chưa đăng nhập được`, due: null, days: null, focus: { action: 'Gửi tài khoản cho sinh viên' } })
  }
  if (allowed('Ký duyệt bảng điểm')) {
    const n = signable(state).length
    if (n) out.push({ module: 'Điểm', title: 'Ký duyệt bảng điểm', about: `${n} đề tài đã đủ điểm`, due: null, days: null, focus: { action: 'Ký duyệt bảng điểm' } })
  }
  // sinh viên có nhóm nhưng chưa đăng ký đề tài: chưa có dòng nào để gắn việc
  if (state.activeRole === 'SV') {
    const mine = canRegister(state) ? ['Đăng ký đề tài và nộp đề cương', 'han_nop_de_cuong'] : null
    if (mine) {
      const due = state.dot_do_an?.[mine[1]]
      out.push({ module: 'Đăng ký đề tài', title: mine[0], about: '', due, days: due ? Math.round((Date.parse(due) - today) / DAY) : null, closed: closedOn(state, mine[0]) })
    }
  }
  // chưa đủ điều kiện mà còn hạn thì được nộp đơn xét riêng
  const me = state.activeRole === 'SV' && state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)
  if (me && me.dk_trang_thai === 'KHONG_DU_DK' && canPetition(state)) {
    const due = state.dot_do_an?.han_nop_don_bm01
    out.push({ module: 'Đăng ký đề tài', title: 'Nộp đơn xét riêng', about: me.dk_ghi_chu ? `Điều kiện còn thiếu: ${me.dk_ghi_chu}` : '', due, days: due ? Math.round((Date.parse(due) - today) / DAY) : null, focus: { action: 'Nộp đơn xét riêng' } })
  }
  return out.sort((a, b) => (a.days ?? 1e9) - (b.days ?? 1e9))
}
