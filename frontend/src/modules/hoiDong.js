import { inMyDepartment, missingFor, unsigned, waitingDefense } from '../rows.js'
import { person, topic, lecturers, councils, councilTopics, F, Sel, fixed, approve, without, slotTable, postponeTable } from './chung.js'

// còn sinh viên chưa đạt lần 1 hoặc được hoãn, và chưa có buổi nào đang chờ; máy chủ kiểm tra tiếp hạn 45 ngày
const canRetake = (s, t) => t.sv_cho_bao_ve?.length > 0 && !waitingDefense(s, t)
// Cùng ngày và cùng buổi (trước 12:00 là sáng), khớp với kiểm tra ở máy chủ; giờ kết thúc không cố định nên không so theo giờ.
const session = (at) => at && `${at.slice(0, 10)} ${at.slice(11, 13) < '12' ? 'sáng' : 'chiều'}`
const sameSession = (h, at) => !!at && !['YEU_CAU_SUA', 'HET_DE_TAI'].includes(h.trang_thai) && session(h.ca_hop) === session(at)

/** Đề tài của bộ môn đang chờ lập hội đồng loại này (đề tài ở hội đồng bị trả lại thì tính vào việc lập lại). */
export const needCouncil = (s, kind) => (s.de_tai || []).filter((t) => inMyDepartment(s, t) && !missingFor(s, t, kind)
  && (t.trang_thai_de_tai === `DU_DK_${kind}` || (kind === 'BAO_VE' && canRetake(s, t) && !unsigned(s, t)))
  && !s.phan_bo_de_tai_hoi_dong?.some((p) => p.ma_de_tai === t.ma_de_tai && s.hoi_dong?.some((h) => h.ma_hd === p.ma_hd && h.loai_hd === kind && h.trang_thai === 'YEU_CAU_SUA')))
const today = () => new Date().toLocaleDateString('sv-SE')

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
    so_tv: h.thanh_vien.length > 3 ? '5' : '3',
  }
}

// BC1, BC2 luôn 3 người; hội đồng bảo vệ thường 3 người, cho phép 5 (Phụ lục 20.1: số lẻ, tối thiểu 3)
const SEATS = [['chu_tich', 'CHU_TICH'], ['thu_ky', 'THU_KY'], ['uy_vien', 'UY_VIEN'], ['uv2', 'UY_VIEN'], ['uv3', 'UY_VIEN']]
const isFive = (v) => v.loai_hd === 'BAO_VE' && v.so_tv === '5'
const seatsOf = (v) => (isFive(v) ? SEATS : SEATS.slice(0, 3))
const pickedOf = (v) => seatsOf(v).map(([k]) => v[k]).filter(Boolean)
const membersOf = (v) => seatsOf(v).filter(([k]) => v[k]).map(([k, vai_tro_hd]) => ({ ma_gv: v[k], vai_tro_hd }))
const supervisorsOf = (s, ids) => (ids || []).map((id) => s.nhom_sv?.find((g) => g.ma_nhom === topic(s, id)?.ma_nhom)?.ma_gvhd).filter(Boolean)
// Ẩn người đã ngồi ghế khác và giảng viên hướng dẫn của đề tài (chỉ được làm Ủy viên hội đồng bảo vệ 5 người).
// Người đang chọn ở chính ô này luôn còn trong danh sách để không mất lựa chọn.
const candidatesFor = (s, v, key) => {
  const gvhd = isFive(v) && !['chu_tich', 'thu_ky'].includes(key) ? [] : supervisorsOf(s, v.de_tai_ids)
  const taken = seatsOf(v).filter(([k]) => k !== key).map(([k]) => v[k])
  return lecturers(s).filter(([id]) => id === v[key] || (!taken.includes(id) && !gvhd.includes(id)))
}
/** Các ô chọn thành viên; full(s, v) trả về giá trị đầy đủ của hộp thoại, gồm cả phần lấy từ hội đồng cũ. */
const seatFields = (s, v, full = (_s, x) => x) => {
  const now = full(s, v)
  const five = isFive(now)
  const seat = (key, text) => Sel(key, text, (st, x) => candidatesFor(st, full(st, { ...v, ...x }), key))
  return [
    ...(now.loai_hd === 'BAO_VE' ? [Sel('so_tv', 'Số thành viên', fixed([['3', '3 người'], ['5', '5 người']]))] : []),
    seat('chu_tich', 'Chủ tịch'), seat('thu_ky', 'Thư ký'), seat('uy_vien', five ? 'Ủy viên 1' : 'Ủy viên'),
    ...(five ? [seat('uv2', 'Ủy viên 2'), seat('uv3', 'Ủy viên 3')] : []),
  ]
}
const seatError = (v) => {
  const picked = pickedOf(v)
  if (new Set(picked).size < picked.length) return 'Một giảng viên không thể giữ nhiều vị trí trong cùng hội đồng.'
  return picked.length < seatsOf(v).length ? `Vui lòng chọn đủ ${seatsOf(v).length} thành viên.` : ''
}

const BASE = [F('ten_hd', 'Tên hội đồng'), Sel('loai_hd', 'Loại', fixed([['BAO_VE', 'Bảo vệ'], ['BC1', 'BC1'], ['BC2', 'BC2']])), F('ca_hop', 'Ngày giờ họp', { type: 'datetime-local' }), F('de_tai_ids', 'Đề tài đủ điều kiện (chọn loại hội đồng trước)', { type: 'multi', options: (s, v) => (s.de_tai || []).filter((t) => !missingFor(s, t, v.loai_hd) && (t.trang_thai_de_tai === `DU_DK_${v.loai_hd}` || (v.loai_hd === 'BAO_VE' && canRetake(s, t))) && inMyDepartment(s, t)).map((t) => [String(t.ma_de_tai), v.loai_hd === 'BAO_VE' && t.ma_gvpb ? `${t.ten_de_tai} (phản biện: ${person(s, t.ma_gvpb)}, nên mời vào hội đồng)` : t.ten_de_tai]) })]

const LAP = {
  title: 'Lập hội đồng', submitLabel: 'Lập hội đồng',
  grid: true,
  initial: () => ({ so_tv: '3' }),
  warn: (s, v) => {
    const picked = pickedOf(v)
    if (new Set(picked).size < picked.length) return 'Một giảng viên đang được chọn trùng ở nhiều vị trí trong cùng hội đồng.'
    const topicGvhds = supervisorsOf(s, v.de_tai_ids)
    if (v.chu_tich && topicGvhds.includes(v.chu_tich)) return `Chủ tịch (${person(s, v.chu_tich)}) đang là GVHD của đề tài được chọn — phải đổi Chủ tịch.`
    const busy = (s.hoi_dong || []).filter((h) => sameSession(h, v.ca_hop) && h.thanh_vien.some((m) => picked.includes(m.ma_gv)))
    if (busy.length) return `Có giảng viên đã ở hội đồng “${busy[0].ten_hd}” trong cùng buổi này.`
    if (topicGvhds.some((gv) => picked.includes(gv))) return 'Lưu ý: Có GVHD của đề tài nằm trong hội đồng (chỉ hợp lệ ở vị trí Ủy viên hội đồng Bảo vệ 5 người).'
    const out = v.loai_hd ? (s.de_tai || []).filter((t) => inMyDepartment(s, t)).map((t) => [t.ten_de_tai, missingFor(s, t, v.loai_hd)]).filter(([, why]) => why) : []
    return out.length ? `Đề tài chưa chọn được: ${out.map(([n, why]) => `${n} (${why})`).join('; ')}.` : ''
  },
  validate: (v) => {
    if (v.ca_hop?.slice(0, 10) < today()) return 'Ngày họp đã qua, vui lòng chọn lại.'
    return seatError(v)
  },
  roles: ['TBM'],
  path: () => '/councils',
  fields: (s, v) => [...BASE, ...seatFields(s, v)],
  body: (v) => ({ ten_hd: v.ten_hd, loai_hd: v.loai_hd, ca_hop: v.ca_hop, de_tai_ids: v.de_tai_ids, thanh_vien: membersOf(v) }),
}

// hội đồng bị yêu cầu sửa: mở lại bản cũ, chỉ sửa chỗ cần sửa
const draft = (s, id) => {
  const h = s.hoi_dong?.find((x) => String(x.ma_hd) === String(id))
  return h ? {
    ten_hd: h.ten_hd,
    loai_hd: h.loai_hd,
    ca_hop: h.ca_hop.slice(0, 16),
    de_tai_ids: (s.phan_bo_de_tai_hoi_dong || []).filter((p) => p.ma_hd === h.ma_hd).map((p) => String(p.ma_de_tai)),
    ...councilSeats(s, id),
  } : {}
}
const withDraft = (s, { id, ...v }) => ({ ...draft(s, id), ...v })
const LAP_LAI = {
  ...LAP,
  title: 'Lập lại hội đồng', submitLabel: 'Lập lại hội đồng',
  initial: (s, v) => draft(s, v.id),
  warn: (s, v) => {
    const why = s.hoi_dong?.find((h) => String(h.ma_hd) === v.id)?.ly_do_yeu_cau_sua
    return [why && `Khoa yêu cầu sửa: ${why}.`, LAP.warn(s, withDraft(s, v))].filter(Boolean).join(' ')
  },
  validate: (v, s) => LAP.validate(withDraft(s, v)),
  fields: (s, v) => [Sel('id', 'Hội đồng', councils), ...BASE.map((f) => (f.name === 'de_tai_ids' ? { ...f, options: (st, x) => f.options(st, withDraft(st, { id: v.id, ...x })) } : f)), ...seatFields(s, v, withDraft)],
  body: (v, s) => LAP.body(withDraft(s, v)),
}

export const hoiDong = {
  name: 'Hội đồng',
  tables: [
    { title: 'Danh sách hội đồng', kind: 'council', rows: (s) => s.hoi_dong, cols: [['Tên', 'ten_hd'], ['Trạng thái', 'trang_thai'], ['Loại', 'loai_hd'], ['Ca họp', 'ca_hop'], ['Phòng', 'phong_hoc'], ['Thành viên', (r) => r.members]] },
    slotTable,
    postponeTable,
  ],
  actions: [
    {
      title: 'Thay đổi thành viên hội đồng', submitLabel: 'Lưu thay đổi',
      roles: ['BCN'],
      grid: true,
      path: (v) => `/councils/${v.id}/members`,
      initial: (s, v) => councilSeats(s, v.id),
      onChange: (name, val, v, s) => (name === 'id' ? { id: val, ly_do: v.ly_do, ...councilSeats(s, val) } : v),
      warn: (s, v) => {
        const picked = pickedOf(withDraft(s, v))
        if (new Set(picked).size < picked.length) return 'Một giảng viên đang được chọn trùng ở nhiều vị trí trong cùng hội đồng.'
        const mine = s.hoi_dong?.find((h) => String(h.ma_hd) === String(v.id))
        const busy = mine && (s.hoi_dong || []).filter((h) => h.ma_hd !== mine.ma_hd && sameSession(h, mine.ca_hop) && h.thanh_vien.some((m) => picked.includes(m.ma_gv)))
        return busy?.length ? `Có giảng viên đã ngồi hội đồng “${busy[0].ten_hd}” trong cùng buổi này.` : ''
      },
      validate: (v, s) => seatError(withDraft(s, v)),
      fields: (s, v) => [Sel('id', 'Hội đồng', (st) => (st.hoi_dong || []).map((h) => [String(h.ma_hd), h.ten_hd])), ...seatFields(s, v, withDraft), F('ly_do', 'Lý do thay đổi', { type: 'textarea' })],
      body: (v, s) => ({ ly_do: v.ly_do, thanh_vien: membersOf(withDraft(s, v)) }),
    },
    LAP,
    LAP_LAI,
    { title: 'Phê duyệt hội đồng', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/councils/${v.id}/decide`, fields: (_s, v) => [Sel('id', 'Hội đồng', councils), approve('Quyết định', { yes: 'Phê duyệt', no: 'Yêu cầu sửa' }), ...(v.approve === '0' ? [F('ly_do', 'Nội dung cần sửa', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Công bố lịch hội đồng', submitLabel: 'Công bố lịch', confirm: 'Sinh viên và thành viên sẽ thấy lịch ngay, từng thành viên nhận email ghi vai trò của mình. Không rút công bố được.', roles: ['GVU'], path: (v) => `/councils/${v.id}/publish`, fields: [Sel('id', 'Hội đồng', councils)], body: without('id') },
    { title: 'Xếp phòng hội đồng', submitLabel: 'Lưu phòng', warn: (s, v) => {
      const mine = s.hoi_dong?.find((h) => String(h.ma_hd) === v.id)
      const room = v.phong_hoc?.trim().toLowerCase()
      const clash = mine && room && s.hoi_dong.find((h) => h.ma_hd !== mine.ma_hd && sameSession(h, mine.ca_hop) && h.phong_hoc?.trim().toLowerCase() === room)
      return clash ? `Phòng này đã xếp cho “${clash.ten_hd}” trong cùng buổi.` : ''
    }, roles: ['GVU'], path: (v) => `/councils/${v.id}/room`, fields: [Sel('id', 'Hội đồng', councils), F('phong_hoc', 'Phòng học')], body: without('id') },
    { title: 'Nộp đơn xin hoãn bảo vệ', submitLabel: 'Nộp đơn', roles: ['SV'], warn: () => 'Vắng mà không được Khoa đồng ý hoãn thì nhận điểm 0. Được đồng ý thì bạn bảo vệ vào buổi sau. Mỗi sinh viên chỉ được hoãn một lần.', path: (v) => `/councils/${v.hd}/topics/${v.topic}/postpone-request`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), F('ly_do', 'Lý do xin hoãn', { type: 'textarea' })], body: without('hd', 'topic') },
    { title: 'Duyệt đơn xin hoãn bảo vệ', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/councils/postpone-requests/${v.id}/decide`, fields: (_s, v) => [Sel('id', 'Đơn', (s) => (s.don_hoan_bao_ve || []).map((x) => [String(x.ma_don), person(s, x.ma_sv)])), approve('Quyết định', { yes: 'Đồng ý', no: 'Từ chối' }), ...(v.approve === '0' ? [F('ly_do', 'Lý do từ chối', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Hoãn bảo vệ', submitLabel: 'Hoãn bảo vệ', roles: ['BCN'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/postpone`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), F('ly_do', 'Lý do')], body: without('hd', 'topic') },
  ],
}
