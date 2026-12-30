// Thao tác gắn vào từng dòng: nút chỉ hiện khi dòng đó đúng giai đoạn và đúng người.
// Máy chủ vẫn kiểm tra lại mọi điều kiện; phần này chỉ để người dùng không phải chọn nhầm.

import { daysUntil, NEXT } from './due.jsx'
import { date } from './labels.js'

// Thứ hạng giai đoạn của đề tài, khớp với TopicRules ở máy chủ.
const RANK = {
  CHO_SUA_DE_CUONG: 1, MOI_DANG_KY: 1, CHO_KHOA_DUYET: 1, DA_PHAN_GVHD: 2, DANG_THUC_HIEN: 2, DU_DK_BC1: 2, DA_CHAM_BC1: 3,
  DU_DK_BC2: 3, DA_CHAM_BC2: 4, DU_DK_BAO_VE: 5, KHONG_DU_DK: 5, DA_BAO_VE_CHO_SUA: 6, CHO_BAO_VE_LAI: 6, KHONG_DAT: 7, THOI_LAM: 7, HOAN_THANH_LUU_CHIEU: 7,
}
export const rank = (t) => RANK[t?.trang_thai_de_tai] || 0

// Việc bị máy chủ khóa khi quá hạn của đợt.
const CLOSES = {
  'Nộp đơn xét riêng': 'han_nop_don_bm01',
  'Đăng ký đề tài và nộp đề cương': 'han_nop_de_cuong', 'Đề nghị đổi tên đề tài': 'han_doi_de_tai',
  'Nộp hồ sơ đăng ký bảo vệ': 'han_nop_ho_so_bv', 'Nộp bản chỉnh sửa sau bảo vệ': 'han_chinh_sua_bm11',
  BC1: 'han_nop_bc1', BC2: 'han_nop_bc2',
}
/** Đợt mà dòng này thuộc về: đề tài đợt trước chưa xong tính hạn theo đợt của nó, không theo đợt hiện tại. */
export const cohortOf = (s, row) => {
  const nhom = row?.ma_nhom ?? s.de_tai?.find((t) => t.ma_de_tai === row?.ma_de_tai)?.ma_nhom
  const ma = s.nhom_sv?.find((g) => g.ma_nhom === nhom)?.ma_dot ?? row?.ma_dot
  return s.dot_cu?.find((d) => d.ma_dot === ma) || s.dot_do_an
}
/** Mã đợt trước của dòng này, để ghi cạnh tên; dòng của đợt hiện tại thì chuỗi rỗng. */
export const oldCohort = (s, row) => { const d = cohortOf(s, row); return d && d !== s.dot_do_an ? d.ma_dot : '' }

/** Ngày hết hạn nếu việc này đã khóa, không thì chuỗi rỗng. Không có dòng thì tính theo đợt hiện tại. */
export const closedOn = (s, what, row) => {
  // giảng viên yêu cầu sửa tiếp thì vẫn được nộp lại sau hạn
  if (what === 'Nộp bản chỉnh sửa sau bảo vệ' && s.xac_nhan_chinh_sua_bm11?.some((x) => x.yeu_cau_sua_tiep)) return ''
  // hạn của đợt tính cho lần 1, nhóm bảo vệ lần 2 hoặc được hoãn sang buổi khác không bị khóa
  if (what === 'Nộp bản chỉnh sửa sau bảo vệ' && s.hoan_bao_ve?.length) return ''
  if (what === 'Nộp bản chỉnh sửa sau bảo vệ' && s.de_tai?.some((t) => defensesOf(s, t.ma_de_tai).length > 1)) return ''
  // Giáo vụ yêu cầu bổ sung thì nhóm vẫn nộp lại được sau hạn
  if (['BC1', 'BC2'].includes(what) && row?.yeu_cau_bo_sung_bc) return ''
  if (what === 'Nộp hồ sơ đăng ký bảo vệ' && row && dossier(s, row)?.yeu_cau_bo_sung) return ''
  const due = cohortOf(s, row)?.[CLOSES[what]]
  return due && daysUntil(due) < 0 ? date(due) : ''
}

const groupOf = (s, t) => s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)
export const supervises = (s, t) => groupOf(s, t)?.ma_gvhd === s.currentUserId
const dossier = (s, t) => s.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === t.ma_de_tai)
const council = (s, id) => s.hoi_dong?.find((h) => h.ma_hd === id)
const minutes = (s, p) => s.bien_ban_hoi_dong?.find((b) => b.ma_hd === p.ma_hd && b.ma_de_tai === p.ma_de_tai)
const bm11Of = (s, t) => s.xac_nhan_chinh_sua_bm11?.find((x) => x.ma_de_tai === t.ma_de_tai)
export const secretaryOf = (s, maDeTai) => s.phan_bo_de_tai_hoi_dong?.some((p) => p.ma_de_tai === maDeTai && council(s, p.ma_hd)?.loai_hd === 'BAO_VE'
  && council(s, p.ma_hd)?.thanh_vien.some((m) => m.ma_gv === s.currentUserId && m.vai_tro_hd === 'THU_KY'))

// đề tài còn được chấm ở từng loại hội đồng, khớp với máy chủ
const OPEN = {
  BC1: ['DU_DK_BC1', 'DA_CHAM_BC1'], BC2: ['DU_DK_BC2', 'DA_CHAM_BC2'],
  BAO_VE: ['DU_DK_BAO_VE', 'CHO_BAO_VE_LAI', 'DA_BAO_VE_CHO_SUA', 'KHONG_DAT'],
}
const todayText = () => new Date().toLocaleDateString('sv-SE')
export const pastDay = (h) => h.ca_hop.slice(0, 10) < todayText()
const openSlot = (s, p) => {
  const h = council(s, p.ma_hd)
  const t = s.de_tai?.find((d) => d.ma_de_tai === p.ma_de_tai)
  const m = minutes(s, p)
  // biên bản BC1, BC2 chưa ký thì vẫn sửa được khi đề tài đã sang bước sau, miễn là chưa bảo vệ
  const reopened = h?.loai_hd !== 'BAO_VE' && !!m && rank(t) < 6
  return ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(h?.trang_thai) && h.ca_hop.slice(0, 10) <= todayText()
    && (reopened || OPEN[h.loai_hd].includes(t?.trang_thai_de_tai)) && !m?.ky_chu_tich
}
export const seatOf = (s, p) => council(s, p.ma_hd)?.thanh_vien.find((m) => m.ma_gv === s.currentUserId)?.vai_tro_hd
export const FINAL = ['DA_BAO_VE_CHO_SUA', 'CHO_BAO_VE_LAI', 'KHONG_DAT', 'KHONG_DU_DK']

const topic = (label, when) => ({ on: 'topic', label, preset: (t) => ({ id: String(t.ma_de_tai) }), when })
const byId = (on, field, label, when) => ({ on, label, preset: (r) => ({ id: String(r[field]) }), when })
const slot = (label, when) => ({ on: 'slot', label, preset: (p) => ({ hd: String(p.ma_hd), topic: String(p.ma_de_tai) }), when })
/** Trưởng bộ môn chỉ làm việc của bộ môn mình; vai trò khác thì không giới hạn ở đây. */
const ofDepartment = (s, code) => {
  const dept = s.activeRole === 'TBM' && s.nguoi_dung?.find((u) => u.ma_nd === s.currentUserId)?.ma_bo_mon
  return !dept || code === dept
}
export const inMyDepartment = (s, t) => ofDepartment(s, groupOf(s, t)?.ma_bo_mon)
// Giáo vụ kết luận không đủ điều kiện: xong BC2 mà quá hạn chưa có hồ sơ (hoặc chưa bổ sung), hay không bạn nào đủ điều kiện
const canConclude = (s, t) => {
  const h = dossier(s, t)
  if (t.trang_thai_de_tai !== 'DA_CHAM_BC2' || h?.du_dieu_kien_ho_so) return false
  const team = (groupOf(s, t)?.thanh_vien || []).map((m) => s.nguoi_dung?.find((u) => u.ma_nd === m.ma_sv))
  if (team.length && team.every((u) => u && [u.hoc_phi_ok, u.ky_luat_ok, u.suc_khoe_ok].includes(false))) return true
  const due = cohortOf(s, t)?.han_nop_ho_so_bv
  return !!due && daysUntil(due) < 0 && (!h || !!h.yeu_cau_bo_sung)
}
/** Số nhóm giảng viên đang nhận trong đợt, tính cả nhóm chờ Khoa duyệt như khi máy chủ kiểm tra định mức. */
export const load = (s, gv) => {
  const mine = (s.nhom_sv || []).filter((g) => (!s.dot_do_an || g.ma_dot === s.dot_do_an.ma_dot) && (g.ma_gvhd === gv || g.ma_gvhd_de_xuat === gv)
    && s.de_tai?.find((t) => t.ma_nhom === g.ma_nhom)?.trang_thai_de_tai !== 'THOI_LAM') // không còn ai làm
  return { taken: mine.length, waiting: mine.filter((g) => g.ma_gvhd !== gv).length }
}
const user = (label) => byId('user', 'ma_nd', label, () => true)

const signed = (s, t, type) => s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && n.loai_phieu === type)
const sent = (s, t, moc) => s.nop_san_pham_dot?.some((n) => n.ma_de_tai === t.ma_de_tai && n.moc_tien_do === moc)
// buổi bảo vệ đã công bố mà sinh viên đang đăng nhập phải dự; máy chủ đã bỏ người được hoãn khỏi sv_du_cham
const myDefense = (s, t) => {
  const h = defensesOf(s, t.ma_de_tai).find((x) => !minutes(s, { ma_hd: x.ma_hd, ma_de_tai: t.ma_de_tai })
    && s.phan_bo_de_tai_hoi_dong.some((p) => p.ma_hd === x.ma_hd && p.ma_de_tai === t.ma_de_tai && p.sv_du_cham?.includes(s.currentUserId)))
  if (!h) return ''
  const now = new Date().toLocaleString('sv-SE').replace(' ', 'T')
  return h.ca_hop < now ? 'hội đồng nhập điểm bảo vệ' : `buổi bảo vệ: ${date(h.ca_hop)}${h.phong_hoc ? `, phòng ${h.phong_hoc}` : ''}`
}
// buổi báo cáo BC1, BC2 đã công bố; bị hoãn hoặc chưa xếp thì đang chờ lịch
const myReport = (s, t, moc) => {
  const p = s.phan_bo_de_tai_hoi_dong?.find((x) => x.ma_de_tai === t.ma_de_tai && council(s, x.ma_hd)?.loai_hd === moc && !minutes(s, x)
    && ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(council(s, x.ma_hd).trang_thai))
  const h = p && council(s, p.ma_hd)
  if (!h) return `lịch báo cáo ${moc}`
  const now = new Date().toLocaleString('sv-SE').replace(' ', 'T')
  return h.ca_hop < now ? `hội đồng chấm ${moc}` : `buổi báo cáo ${moc}: ${date(h.ca_hop)}${h.phong_hoc ? `, phòng ${h.phong_hoc}` : ''}`
}
/** Bản chỉnh sửa của sinh viên đang đăng nhập: 'DANG_XET' đã nộp, 'XONG' đã nhận lưu chiểu, undefined hoặc null là chưa nộp. */
export const myRevision = (s, t) => s.diem_hoc_phan_sv?.find((x) => x.ma_de_tai === t.ma_de_tai && x.ma_sv === s.currentUserId)?.xac_nhan_chinh_sua
/**
 * Riêng sinh viên đang đăng nhập: 'HOAN' được hoãn chưa bảo vệ, 'CHO_KY' đã bảo vệ mà Chủ tịch chưa ký biên bản, 'LAN_2' chưa đạt và còn buổi lần 2,
 * 'CHO_KHOA_SO' đã xác nhận xong bản chỉnh sửa, 'XONG' đã đạt và đã khóa sổ trong khi bạn cùng nhóm còn chờ, 'KHONG_DAT' không đạt; '' là theo trạng thái chung của đề tài.
 */
export const myCase = (s, t) => {
  if (s.activeRole !== 'SV' || !['DU_DK_BAO_VE', 'DA_BAO_VE_CHO_SUA', 'CHO_BAO_VE_LAI', 'HOAN_THANH_LUU_CHIEU'].includes(t?.trang_thai_de_tai)) return ''
  if (t.sv_hoan_bao_ve?.includes(s.currentUserId)) return 'HOAN'
  const d = s.diem_hoc_phan_sv?.find((x) => x.ma_de_tai === t.ma_de_tai && x.ma_sv === s.currentUserId)
  if (d?.ket_qua_bao_ve === 'DAT' && d.da_khoa_so_hoc_phan && t.trang_thai_de_tai === 'DA_BAO_VE_CHO_SUA') return 'XONG'
  if (t.cho_ky_bien_ban) return 'CHO_KY'
  if (d?.ket_qua_bao_ve === 'DAT' && d.xac_nhan_chinh_sua === 'XONG' && t.trang_thai_de_tai === 'DA_BAO_VE_CHO_SUA') return 'CHO_KHOA_SO'
  if (d?.ket_qua_bao_ve !== 'KHONG_DAT') return ''
  return myDefense(s, t) || t.cho_bao_ve_lan_2 ? 'LAN_2' : 'KHONG_DAT'
}
/** Đề tài đang chờ ai làm gì; chuỗi rỗng khi đến lượt sinh viên hoặc đã xong. */
/** Số người ít nhất của một nhóm khi nhóm đang thiếu người, 0 khi đủ. Chỉ tính đến lúc Khoa duyệt đề tài: từ đó nhóm thiếu người vẫn làm tiếp. */
export const shortOf = (s, g) => {
  const t = s.de_tai?.find((x) => x.ma_nhom === g?.ma_nhom)
  const min = Number(s.dot_do_an?.cau_hinh_trong_so_json?.min_group_members ?? 3)
  return g && rank(t) <= 1 && g.thanh_vien.length < min ? min : 0
}
export const shortNote = (s, g) => (shortOf(s, g) ? `Giáo vụ Khoa thêm thành viên: nhóm có ${g.thanh_vien.length} người, cần ít nhất ${shortOf(s, g)}` : '')

export const waitingFor = (s, t) => {
  const h = dossier(s, t)
  if (t.trang_thai_de_tai === 'CHO_KHOA_DUYET' && shortOf(s, groupOf(s, t))) return 'Khoa trả lại đề tài để Giáo vụ Khoa thêm thành viên, vì nhóm chưa đủ người'
  if (['MOI_DANG_KY', 'CHO_SUA_DE_CUONG'].includes(t.trang_thai_de_tai) && shortNote(s, groupOf(s, t))) return shortNote(s, groupOf(s, t))
  const mine = myCase(s, t)
  if (mine === 'XONG') return ''
  if (mine === 'HOAN') return myDefense(s, t) || 'lịch bảo vệ của bạn, vì bạn đã được hoãn'
  if (mine === 'CHO_KHOA_SO') return 'Khoa ký bảng điểm và Giáo vụ Khoa khóa sổ'
  if (mine === 'CHO_KY') return 'Chủ tịch hội đồng ký biên bản bảo vệ'
  if (mine === 'LAN_2') return myDefense(s, t) || `lịch bảo vệ lần 2 của bạn${t.han_bao_ve_lai ? `, muộn nhất ngày ${date(t.han_bao_ve_lai)}` : ''}`
  switch (t.trang_thai_de_tai) {
    case 'MOI_DANG_KY': return 'giảng viên hướng dẫn duyệt đề cương'
    case 'CHO_KHOA_DUYET': return 'Khoa phê duyệt đề tài'
    case 'DANG_THUC_HIEN': return 'giảng viên hướng dẫn cho tham gia BC1'
    case 'DU_DK_BC1': return t.yeu_cau_bo_sung_bc ? '' : sent(s, t, 'BC1') ? myReport(s, t, 'BC1') : ''
    case 'DA_CHAM_BC1': return 'giảng viên hướng dẫn cho tham gia BC2'
    case 'DU_DK_BC2': return t.yeu_cau_bo_sung_bc ? '' : sent(s, t, 'BC2') ? myReport(s, t, 'BC2') : ''
    case 'DA_CHAM_BC2':
      if (!t.dk_bao_ve_qt10) return ''
      if (t.dk_bao_ve_qt10 === 1) return 'giảng viên hướng dẫn duyệt đơn đăng ký bảo vệ'
      if (!h || h.yeu_cau_bo_sung) return ''
      if (!h.du_dieu_kien_ho_so) return 'Giáo vụ Khoa kiểm tra hồ sơ bảo vệ'
      if (t.pb_yeu_cau_sua && !t.pb_phan_hoi) return ''
      return t.ma_gvpb ? 'phiếu nhận xét của giảng viên hướng dẫn và phản biện' : 'Khoa phân công giảng viên phản biện'
    case 'DU_DK_BAO_VE': return myDefense(s, t) || 'lịch bảo vệ'
    case 'CHO_BAO_VE_LAI': return myDefense(s, t) || (t.cho_bao_ve_lan_2 ? 'lịch bảo vệ lần 2' : t.sv_hoan_bao_ve?.length ? 'lịch bảo vệ của sinh viên được hoãn' : 'Khoa ký bảng điểm (đã hết 45 ngày bảo vệ lại)')
    case 'DA_BAO_VE_CHO_SUA': {
      const x = bm11Of(s, t)
      if (!x || x.yeu_cau_sua_tiep || (s.activeRole === 'SV' && !myRevision(s, t))) return ''
      return x.xac_nhan_gvhd && x.xac_nhan_thu_ky_hd ? (x.giao_vu_nhan_luu_chieu ? 'Khoa ký bảng điểm và Giáo vụ Khoa khóa sổ' : 'Giáo vụ Khoa nhận lưu chiểu') : 'giảng viên hướng dẫn và Thư ký ký xác nhận bản chỉnh sửa'
    }
    default: return ''
  }
}

/** Đề tài chưa xếp được vào hội đồng loại này còn thiếu gì; null nếu không liên quan. */
export const missingFor = (s, t, kind) => {
  const mine = s.phan_bo_de_tai_hoi_dong?.find((p) => p.ma_de_tai === t.ma_de_tai && council(s, p.ma_hd)?.loai_hd === kind && council(s, p.ma_hd)?.trang_thai !== 'YEU_CAU_SUA')
  if (mine && ['DU_DK_' + kind].includes(t.trang_thai_de_tai)) return `đã ở “${council(s, mine.ma_hd).ten_hd}”`
  if (kind !== 'BAO_VE') {
    if (t.trang_thai_de_tai === (kind === 'BC1' ? 'DANG_THUC_HIEN' : 'DA_CHAM_BC1')) return 'người hướng dẫn chưa cho tham gia'
    if (t.trang_thai_de_tai !== 'DU_DK_' + kind || t[kind === 'BC1' ? 'ky_nhan_bc1' : 'ky_nhan_bc2']) return null
    return sent(s, t, kind) ? 'Giáo vụ chưa tiếp nhận báo cáo' : 'nhóm chưa nộp báo cáo'
  }
  // qua buổi sau thì điểm buổi trước không sửa được nữa, nên phải đối chiếu bản giấy trước
  const unchecked = ['DU_DK_BAO_VE', 'CHO_BAO_VE_LAI', 'DA_BAO_VE_CHO_SUA'].includes(t.trang_thai_de_tai) && (t.trang_thai_de_tai === 'DU_DK_BAO_VE' || t.sv_cho_bao_ve?.length > 0) && !waitingDefense(s, t)
    && s.phan_bo_de_tai_hoi_dong?.find((p) => p.ma_de_tai === t.ma_de_tai && minutes(s, p) && !minutes(s, p).giao_vu_doi_chieu_ban_cung)
  if (unchecked) {
    const m = minutes(s, unchecked), of = `biên bản của “${council(s, unchecked.ma_hd)?.ten_hd}”`
    return m.sai_lech ? `Thư ký chưa sửa ${of} cho khớp bản giấy` : !m.ky_chu_tich ? `Chủ tịch chưa ký ${of}` : `Giáo vụ chưa đối chiếu ${of} với bản giấy`
  }
  if (t.trang_thai_de_tai !== 'DA_CHAM_BC2') return null
  if (t.dk_bao_ve_qt10 !== 2) return 'chưa được phép bảo vệ'
  if (!dossier(s, t)?.du_dieu_kien_ho_so) return 'chưa đủ hồ sơ bảo vệ'
  const need = [['BM07_GVHD', 'hướng dẫn'], ['BM08_GVPB', 'phản biện']].filter(([k]) => !signed(s, t, k)).map(([, l]) => l)
  return need.length ? `thiếu phiếu nhận xét ${need.join(' và ')}` : null
}

/** Các hội đồng bảo vệ của đề tài, sớm trước; lần 2 là hội đồng đứng sau. */
export const defensesOf = (s, id) => (s.phan_bo_de_tai_hoi_dong || []).filter((p) => String(p.ma_de_tai) === String(id)).map((p) => council(s, p.ma_hd))
  .filter((h) => h?.loai_hd === 'BAO_VE' && h.trang_thai !== 'YEU_CAU_SUA').sort((a, b) => a.ca_hop.localeCompare(b.ca_hop))

/** Ngày họp của buổi bảo vệ gần nhất đã xếp; chưa xếp thì undefined. */
export const defenseDay = (s, id) => defensesOf(s, id).at(-1)?.ca_hop.slice(0, 10)
/** Số ngày tới hạn của bước tiếp theo; đã có lịch bảo vệ thì tính theo ngày họp, không theo mốc chung của đợt. */
export const nextDays = (s, t) => daysUntil((t.trang_thai_de_tai === 'DU_DK_BAO_VE' && defenseDay(s, t.ma_de_tai)) || cohortOf(s, t)?.[NEXT[t.trang_thai_de_tai]])

/** Đã có buổi bảo vệ được xếp mà chưa lập biên bản. */
export const waitingDefense = (s, t) => defensesOf(s, t.ma_de_tai).some((h) => !minutes(s, { ma_hd: h.ma_hd, ma_de_tai: t.ma_de_tai }))
// sinh viên được hoãn chưa có điểm, các bạn cùng nhóm không phải chờ
/** Điểm của những bạn đã có kết quả cuối; bạn được hoãn, chờ bảo vệ lần 2 hoặc chờ ký biên bản xét sau, không giữ các bạn khác lại. */
export const gradesOf = (s, t) => (s.diem_hoc_phan_sv || []).filter((d) => d.ma_de_tai === t.ma_de_tai && !t.sv_chua_ket_qua?.includes(d.ma_sv))
export const weekly = (s, id) => (s.nop_san_pham_dot || []).filter((n) => String(n.ma_de_tai) === String(id) && n.moc_tien_do === 'TUAN_BM04')
const latest = (list, n) => !list.some((x) => x.tuan_thu === n.tuan_thu && x.ma_nop > n.ma_nop)
/** Nhật ký tuần chưa được đánh giá; tuần đã nộp lại thì chỉ tính bản mới nhất. */
export const unreviewed = (s, id) => weekly(s, id).filter((n, _i, list) => !n.danh_gia && !n.gvhd_xac_nhan_gate && latest(list, n)).sort((a, b) => a.ma_nop - b.ma_nop)
/** Nhật ký tuần giảng viên yêu cầu sửa mà nhóm chưa nộp lại, tuần sớm trước. */
export const toRedo = (s, id) => weekly(s, id).filter((n, _i, list) => n.danh_gia === 'SUA_LAI' && latest(list, n)).sort((a, b) => a.tuan_thu - b.tuan_thu)
/** Đề tài đang thực hiện mà hơn 7 ngày chưa nộp nhật ký tuần nào; đủ 15 tuần hoặc đang có bài phải sửa thì thôi nhắc. */
export const needDiary = (s, t) => {
  const list = weekly(s, t.ma_de_tai)
  if (rank(t) < 2 || rank(t) > 3 || toRedo(s, t.ma_de_tai).length || list.some((n) => n.tuan_thu >= 15)) return false
  const last = list.map((n) => String(n.ngay_nop).slice(0, 10)).sort().at(-1)
  return !last || daysUntil(last) < -7
}
/** Còn biên bản bảo vệ chưa được Chủ tịch ký chốt. */
export const unsigned = (s, t) => defensesOf(s, t.ma_de_tai).some((h) => minutes(s, { ma_hd: h.ma_hd, ma_de_tai: t.ma_de_tai })?.ky_chu_tich === false)
// tổng kết tính khi còn thiếu điểm thành phần thì chưa phải là đủ điểm; khớp với DiemService.thieuDiem
const enough = (d) => d.diem_tong_ket != null && (Number(d.diem_tong_ket) === 0 || ['a11_5', 'a12_10', 'a13_15', 'a14_15', 'a22_55'].every((k) => d[k] != null))
/** Đề tài đã đủ điểm, đang chờ Khoa ký bảng điểm. */
export const signable = (s) => (s.de_tai || []).filter((t) => {
  const list = gradesOf(s, t)
  return FINAL.includes(t.trang_thai_de_tai) && (t.trang_thai_de_tai === 'KHONG_DU_DK' || list.every(enough))
    && list.some((d) => !d.bcn_ky_duyet && !d.da_khoa_so_hoc_phan)
})
export const ownTopic = (s, id) => supervises(s, s.de_tai?.find((t) => t.ma_de_tai === id) || {})

// Dòng đang được thao tác là ai, đề tài nào: ghi dưới tiêu đề hộp thoại để không bấm nhầm dòng.
const nameOf = (s, id) => s.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id || ''
const topicLine = (s, id) => {
  const t = s.de_tai?.find((d) => d.ma_de_tai === id)
  return t ? [t.ten_de_tai, groupOf(s, t)?.ten_nhom].filter(Boolean).join(' · ') : ''
}
const ABOUT = {
  user: (u) => `${u.ho_ten} (${u.ma_nd})${u.trang_thai_khoa ? ' · đang bị khóa' : ''}`,
  candidate: (u) => `${u.ho_ten} (${u.ma_nd})${u.lop_hanh_chinh ? ` · ${u.lop_hanh_chinh}` : ''}`,
  topic: (t, s) => topicLine(s, t.ma_de_tai),
  group: (g, s) => `${g.ten_nhom} · ${g.thanh_vien.map((m) => nameOf(s, m.ma_sv)).join(', ')}`,
  bm01: (d, s) => `${nameOf(s, d.ma_sv)} (${d.ma_sv}) · ${d.ly_do}`,
  rename: (y) => `${y.ten_cu} → ${y.ten_moi}`,
  progress: (n, s) => `Tuần ${n.tuan_thu} · ${topicLine(s, n.ma_de_tai)}`,
  council: (h) => h.ten_hd,
  slot: (p, s) => `${topicLine(s, p.ma_de_tai)} · ${council(s, p.ma_hd)?.ten_hd || ''}`,
  hoan: (x, s) => `${nameOf(s, x.ma_sv)} (${x.ma_sv}) · ${topicLine(s, x.ma_de_tai)} · ${x.ly_do}`,
  bm11: (x, s) => topicLine(s, x.ma_de_tai),
}
export const about = (kind, row, s) => ABOUT[kind]?.(row, s) || ''

// Hình đứng trước nhãn nút; tên trong ICON_ONLY thì chỉ hiện hình, chữ hiện khi rê chuột
const ICONS = {
  'Cập nhật hồ sơ': 'sua', 'Phân quyền người dùng': 'nguoi', 'Khóa hoặc mở khóa tài khoản': 'khoa', 'Đặt lại mật khẩu': 'matkhau',
  'Rời nhóm hoặc gỡ thành viên': 'botnguoi', 'Thêm thành viên vào nhóm': 'themnguoi', 'Đổi nhóm trưởng': 'sao', 'Phân công giảng viên hướng dẫn': 'nguoi',
  'Nộp lại đề cương': 'nop', 'Đề nghị đổi tên đề tài': 'sua', 'Nộp hồ sơ báo cáo': 'nop', 'Ghi sổ theo dõi đề tài': 'so', 'Tiếp nhận hồ sơ báo cáo': 'duyet',
  'Đăng ký bảo vệ': 'khien', 'Nộp hồ sơ đăng ký bảo vệ': 'nop', 'Kết luận không đủ điều kiện bảo vệ': 'dong', 'Phân công phản biện': 'nguoi', 'Yêu cầu chỉnh sửa trước bảo vệ': 'sua',
  'Nộp bản sửa theo góp ý phản biện': 'nop', 'Lập phiếu nhận xét và chấm điểm': 'sua', 'Thay đổi thành viên hội đồng': 'hoidong', 'Lập lại hội đồng': 'tailai', 'Xếp phòng hội đồng': 'phong',
  'Công bố lịch hội đồng': 'gui', 'Chấm điểm hội đồng': 'diem', 'Nhập điểm và lập biên bản hội đồng': 'diem', 'Ký xác nhận biên bản hội đồng': 'ky', 'Nộp đơn xin hoãn bảo vệ': 'hoan', 'Hoãn bảo vệ': 'hoan',
  'Nộp bản chỉnh sửa sau bảo vệ': 'nop', 'Ký xác nhận chỉnh sửa sau bảo vệ': 'ky', 'Khóa sổ học phần': 'khoa',
  'Ghi nhận thôi làm đồ án': 'botnguoi', 'Lập hội đồng': 'them', 'Lập nhóm sinh viên': 'them', 'Lập nhóm theo mã nhóm trên form': 'hoidong', 'Mở đợt đồ án mới': 'them', 'Thiết lập mốc hạn': 'lich', 'Nhập danh sách đăng ký và tạo tài khoản': 'excel',
  'Thêm sinh viên vào danh sách đăng ký': 'themnguoi', 'Gửi tài khoản cho sinh viên': 'gui', 'Gửi email nhắc sinh viên': 'gui', 'Đăng ký đề tài và nộp đề cương': 'nop', 'Nộp đơn xét riêng': 'nop',
  'Tạo tài khoản': 'themnguoi', 'Nhập tài khoản từ danh sách': 'excel', 'Cấu hình quy định đợt': 'caidat', 'Cấu hình trọng số điểm': 'caidat', 'Đề xuất định mức hướng dẫn': 'sua',
  'Ký duyệt bảng điểm': 'ky', 'Xuất bảng điểm': 'excel', 'Kiểm tra trùng đề tài': 'tim', 'Ghi yêu cầu theo mốc': 'sua', 'Đổi mật khẩu': 'matkhau',
}
const ICON_ONLY = new Set(['Cập nhật hồ sơ', 'Phân quyền người dùng', 'Khóa hoặc mở khóa tài khoản', 'Đặt lại mật khẩu', 'Rời nhóm hoặc gỡ thành viên', 'Thêm thành viên vào nhóm', 'Đổi nhóm trưởng',
  'Ghi sổ theo dõi đề tài', 'Thay đổi thành viên hội đồng', 'Đề nghị đổi tên đề tài'])
export const iconOf = (title) => ({ icon: ICONS[title] || 'duyet', iconOnly: ICON_ONLY.has(title) })

// Khóa là tiêu đề thao tác trong modules/; nhãn nút có thể tùy theo dòng
export const labelOf = (title, row) => { const { label } = ROW_ACTIONS[title]; return typeof label === 'function' ? label(row) : label }
export const ROW_ACTIONS = {
  'Cập nhật hồ sơ': user('Sửa'),
  'Phân quyền người dùng': user('Phân quyền'),
  'Khóa hoặc mở khóa tài khoản': user((u) => (u.trang_thai_khoa ? 'Mở khóa' : 'Khóa')),
  'Đặt lại mật khẩu': user('Mật khẩu'),

  'Rà soát điều kiện tham gia': byId('candidate', 'ma_nd', 'Rà soát', (u, s) => u.dk_ma_dot === s.dot_do_an?.ma_dot && ['CHO_RA_SOAT', 'DU_DK', 'KHONG_DU_DK', 'THOI_LAM'].includes(u.dk_trang_thai)),
  // dòng của đợt nào thì thôi làm ở đợt đó: sinh viên đăng ký đợt mới có thể còn nhóm ở đợt trước
  'Ghi nhận thôi làm đồ án': { on: 'candidate', label: 'Thôi làm', preset: (u) => ({ id: u.ma_nd, ma_dot: u.dk_ma_dot }), when: (u, s) => u.dk_trang_thai !== 'THOI_LAM' && rank(s.de_tai?.find((t) => groupOf(s, t)?.ma_dot === u.dk_ma_dot && groupOf(s, t).thanh_vien.some((m) => m.ma_sv === u.ma_nd))) < 6 },
  'Duyệt sinh viên đủ điều kiện': { on: 'candidate', label: 'Duyệt', preset: (u) => ({ ma_sv: u.ma_nd }), when: (u, s) => u.dk_ma_dot === s.dot_do_an?.ma_dot && u.dk_trang_thai === 'DU_DK' },
  'Ghi nhận sức khỏe, kỷ luật, học phí': byId('candidate', 'ma_nd', 'Điều kiện bảo vệ', () => true),
  'Phê duyệt đề tài': topic('Phê duyệt', (t) => t.trang_thai_de_tai === 'CHO_KHOA_DUYET'),

  'Phê duyệt đơn xét riêng': byId('bm01', 'ma_bm01', 'Duyệt', (d) => ['CHO_GV', 'CHO_DUYET'].includes(d.trang_thai)),
  'Rời nhóm hoặc gỡ thành viên': byId('group', 'ma_nhom', 'Gỡ thành viên', (g, s) => rank(s.de_tai?.find((t) => t.ma_nhom === g.ma_nhom)) <= 1
    && s.de_tai?.find((t) => t.ma_nhom === g.ma_nhom)?.trang_thai_de_tai !== 'CHO_KHOA_DUYET' // đề cương đã duyệt
    && (g.thanh_vien.length === 1 ? !s.de_tai?.some((t) => t.ma_nhom === g.ma_nhom) // người cuối cùng: gỡ thì nhóm giải thể, chỉ khi chưa có đề tài
      : !(s.activeRole === 'SV' && g.thanh_vien.some((m) => m.ma_sv === s.currentUserId && m.la_truong_nhom)))), // nhóm trưởng không tự rời được
  'Thêm thành viên vào nhóm': byId('group', 'ma_nhom', 'Thêm SV', (g, s) => { const t = s.de_tai?.find((x) => x.ma_nhom === g.ma_nhom); return rank(t) <= 1 && t?.trang_thai_de_tai !== 'CHO_KHOA_DUYET' }),
  'Đổi nhóm trưởng': byId('group', 'ma_nhom', 'Đổi nhóm trưởng', (g) => g.thanh_vien.length > 0),
  'Phân công giảng viên hướng dẫn': byId('group', 'ma_nhom', 'Phân công GVHD', (g, s) => { const t = s.de_tai?.find((x) => x.ma_nhom === g.ma_nhom); return ofDepartment(s, g.ma_bo_mon) && (!t || (rank(t) <= 4 && !signed(s, t, 'BM07_GVHD'))) }),
  'Duyệt phân công GVHD': byId('group', 'ma_nhom', 'Duyệt GVHD', (g) => !!g.ma_gvhd_de_xuat),
  'Duyệt đề cương': topic('Duyệt đề cương', (t, s) => t.trang_thai_de_tai === 'MOI_DANG_KY' && supervises(s, t)),
  'Nộp lại đề cương': topic('Nộp lại đề cương', (t, s) => t.trang_thai_de_tai === 'CHO_SUA_DE_CUONG' && !shortOf(s, groupOf(s, t))),
  'Đề nghị đổi tên đề tài': topic('Đề nghị đổi tên', (t, s) => rank(t) >= 2 && rank(t) <= 3
    && !s.yeu_cau_doi_de_tai?.some((y) => y.ma_de_tai === t.ma_de_tai && ['CHO_GVHD', 'CHO_KHOA'].includes(y.trang_thai))),
  'Duyệt đổi tên đề tài': byId('rename', 'ma_yc', 'Duyệt', (y, s) => y.trang_thai === (s.activeRole === 'GV' ? 'CHO_GVHD' : 'CHO_KHOA')),

  'Nộp hồ sơ báo cáo': topic('Nộp hồ sơ báo cáo', (t) => rank(t) >= 2 && rank(t) <= 5 && t.trang_thai_de_tai !== 'KHONG_DU_DK'),
  'Xác nhận nhật ký tiến độ': { on: 'progress', label: 'Xác nhận', preset: (r) => ({ id: String(r.ma_de_tai), ma_nop: r.ma_nop }), when: (r, s) => {
    const t = s.de_tai?.find((x) => x.ma_de_tai === r.ma_de_tai)
    return s.activeRole === 'GV' && r.moc_tien_do === 'TUAN_BM04' && supervises(s, t || {}) && rank(t) >= 2 && rank(t) <= 5 && t.trang_thai_de_tai !== 'KHONG_DU_DK'
  } },
  'Xét điều kiện sinh viên tham gia báo cáo': topic('Xét tham gia báo cáo', (t, s) => supervises(s, t) && ['DANG_THUC_HIEN', 'DA_CHAM_BC1'].includes(t.trang_thai_de_tai)),
  'Ghi sổ theo dõi đề tài': topic('Ghi sổ', (t) => rank(t) >= 2 && rank(t) <= 5),
  'Tiếp nhận hồ sơ báo cáo': topic('Tiếp nhận hồ sơ', (t, s) => !t.yeu_cau_bo_sung_bc && s.nop_san_pham_dot?.some((n) => n.ma_de_tai === t.ma_de_tai
    && ((n.moc_tien_do === 'BC1' && !t.ky_nhan_bc1) || (n.moc_tien_do === 'BC2' && !t.ky_nhan_bc2)))),

  'Đăng ký bảo vệ': topic('Đăng ký bảo vệ', (t) => rank(t) === 4 && !t.dk_bao_ve_qt10),
  'Duyệt đơn đăng ký bảo vệ': topic('Duyệt đơn bảo vệ', (t, s) => supervises(s, t) && rank(t) === 4 && t.dk_bao_ve_qt10 === 1),
  'Nộp hồ sơ đăng ký bảo vệ': topic('Nộp hồ sơ', (t, s) => rank(t) === 4 && t.dk_bao_ve_qt10 === 2 && !dossier(s, t)?.du_dieu_kien_ho_so),
  'Kiểm tra hồ sơ bảo vệ': topic('Kiểm tra hồ sơ', (t, s) => rank(t) === 4 && !!dossier(s, t) && !dossier(s, t).du_dieu_kien_ho_so && !dossier(s, t).yeu_cau_bo_sung),
  'Kết luận không đủ điều kiện bảo vệ': topic('Không đủ điều kiện', (t, s) => canConclude(s, t)),
  'Phân công phản biện': topic('Phân công phản biện', (t, s) => inMyDepartment(s, t) && !!dossier(s, t)?.du_dieu_kien_ho_so && !signed(s, t, 'BM08_GVPB') && rank(t) >= 4 && rank(t) <= 5),
  'Duyệt phân công phản biện': topic('Duyệt phản biện', (t) => !!t.ma_gvpb_de_xuat && t.ma_gvpb_de_xuat !== t.ma_gvpb && rank(t) >= 4 && rank(t) <= 5),
  'Yêu cầu chỉnh sửa trước bảo vệ': topic('Yêu cầu chỉnh sửa', (t, s) => t.ma_gvpb === s.currentUserId && rank(t) >= 4 && rank(t) <= 5
    && !s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && n.loai_phieu === 'BM08_GVPB')),
  'Nộp bản sửa theo góp ý phản biện': topic('Nộp bản sửa', (t, s) => !!t.pb_yeu_cau_sua && rank(t) >= 4 && rank(t) <= 5 && !signed(s, t, 'BM08_GVPB')),
  'Lập phiếu nhận xét và chấm điểm': topic('Nhận xét', (t, s) => (!!dossier(s, t)?.du_dieu_kien_ho_so || (supervises(s, t) && t.dk_bao_ve_qt10 === 2)) && rank(t) >= 4 && rank(t) <= 5
    && (supervises(s, t) || t.ma_gvpb === s.currentUserId)
    // Giáo vụ đã kết luận không đủ điều kiện (không phải do phiếu nào nói không cho) thì thôi viết phiếu
    && !(t.trang_thai_de_tai === 'KHONG_DU_DK' && !s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && !n.ket_luan_cho_bao_ve))),

  'Thay đổi thành viên hội đồng': byId('council', 'ma_hd', 'Đổi thành viên', (h, s) => h.trang_thai !== 'HET_DE_TAI' && !s.bien_ban_hoi_dong?.some((b) => b.ma_hd === h.ma_hd)),
  'Lập lại hội đồng': byId('council', 'ma_hd', 'Lập lại', (h, s) => ofDepartment(s, h.ma_bo_mon) && h.trang_thai === 'YEU_CAU_SUA' && !!s.phan_bo_de_tai_hoi_dong?.some((p) => p.ma_hd === h.ma_hd)),
  'Phê duyệt hội đồng': byId('council', 'ma_hd', 'Phê duyệt', (h) => h.trang_thai === 'CHO_PHE_DUYET' || (h.trang_thai === 'DA_DUYET_CHO_CONG_BO' && pastDay(h))),
  'Xếp phòng hội đồng': byId('council', 'ma_hd', 'Xếp phòng', (h) => ['CHO_XEP_PHONG', 'CHO_PHE_DUYET', 'DA_DUYET_CHO_CONG_BO', 'DA_CONG_BO'].includes(h.trang_thai)),
  'Công bố lịch hội đồng': byId('council', 'ma_hd', 'Công bố', (h) => h.trang_thai === 'DA_DUYET_CHO_CONG_BO'),
  'Chấm điểm hội đồng': slot('Chấm điểm', (p, s) => ['CHU_TICH', 'UY_VIEN'].includes(seatOf(s, p)) && openSlot(s, p) && !minutes(s, p)
    && !supervises(s, s.de_tai.find((t) => t.ma_de_tai === p.ma_de_tai))),
  'Nhập điểm và lập biên bản hội đồng': slot('Nhập điểm', (p, s) => seatOf(s, p) === 'THU_KY' && openSlot(s, p)),
  'Ký xác nhận biên bản hội đồng': slot('Ký xác nhận', (p, s) => seatOf(s, p) === 'CHU_TICH' && !!minutes(s, p) && !minutes(s, p).ky_chu_tich && !minutes(s, p).sai_lech),
  'Đối chiếu biên bản giấy': slot('Đối chiếu', (p, s) => !!minutes(s, p)?.ky_chu_tich && !minutes(s, p).giao_vu_doi_chieu_ban_cung),
  'Nộp đơn xin hoãn bảo vệ': slot('Xin hoãn', (p, s) => council(s, p.ma_hd)?.loai_hd === 'BAO_VE' && !minutes(s, p) && !!p.sv_du_cham?.includes(s.currentUserId)
    && !s.don_hoan_bao_ve?.some((x) => x.ma_de_tai === p.ma_de_tai && !['TU_CHOI', 'HOI_DONG_HOAN'].includes(x.trang_thai))),
  'Duyệt đơn xin hoãn bảo vệ': byId('hoan', 'ma_don', 'Duyệt', (x) => x.trang_thai === 'CHO_DUYET'),
  'Hoãn bảo vệ': slot('Hoãn', (p, s) => !minutes(s, p)
    && (council(s, p.ma_hd)?.loai_hd === 'BAO_VE' || ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(council(s, p.ma_hd)?.trang_thai))),

  'Nộp bản chỉnh sửa sau bảo vệ': topic('Nộp bản sửa', (t, s) => t.trang_thai_de_tai === 'DA_BAO_VE_CHO_SUA' && !myCase(s, t)),
  'Ký xác nhận chỉnh sửa sau bảo vệ': byId('bm11', 'ma_bm11', 'Ký xác nhận', (x, s) => {
    if (x.yeu_cau_sua_tiep) return false // chờ sinh viên nộp lại
    if (s.activeRole === 'GVU') return !!x.xac_nhan_gvhd && !!x.xac_nhan_thu_ky_hd && !x.giao_vu_nhan_luu_chieu
    const t = s.de_tai?.find((d) => d.ma_de_tai === x.ma_de_tai)
    return (!x.xac_nhan_gvhd && !!t && supervises(s, t)) || (!x.xac_nhan_thu_ky_hd && secretaryOf(s, x.ma_de_tai))
  }),
  'Khóa sổ học phần': topic('Khóa sổ', (t) => t.sv_khoa_so_duoc?.length > 0), // máy chủ xét từng sinh viên
}
