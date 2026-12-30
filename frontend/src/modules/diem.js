import { saveXlsx } from '../exports.js'
import { api } from '../api.js'
import { gradesOf, ownTopic, secretaryOf, signable } from '../rows.js'
import { person, topic, topicName, GRADE_HEAD, gradeRow, sessionResult, councils, councilTopics, F, Opt, Sel, fixed, pickTopic, approve, without, empty, collect, topicTable, slotTable } from './chung.js'

const councilOf = (s, v) => s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.thanh_vien || []
const minutesOf = (s, v) => s.bien_ban_hoi_dong?.find((x) => String(x.ma_hd) === v.hd && String(x.ma_de_tai) === v.topic)
// giảng viên được chấm đề tài đang chọn (không gồm người hướng dẫn)
const board = (s, v) => {
  const gvhd = s.nhom_sv?.find((g) => g.ma_nhom === topic(s, v.topic)?.ma_nhom)?.ma_gvhd
  return councilOf(s, v).filter((m) => m.ma_gv !== gvhd)
}
// hội đồng còn đơn xin hoãn chưa được Khoa trả lời thì máy chủ chưa cho nhập điểm
const pendingPostpone = (s, v) => {
  const names = (s.don_hoan_bao_ve || []).filter((x) => String(x.ma_hd) === v.hd && String(x.ma_de_tai) === v.topic && x.trang_thai === 'CHO_DUYET').map((x) => person(s, x.ma_sv))
  return names.length ? `Chưa nhập điểm được: đơn xin hoãn bảo vệ của ${names.join(', ')} đang chờ Ban Chủ nhiệm Khoa duyệt.` : ''
}
const sheetsOf = (s, v) => (s.phieu_cham_hoi_dong || []).filter((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic)

// điểm các thành viên đã ghi, điền sẵn vào bảng của Thư ký
const savedScores = (s, v) => Object.fromEntries(sheetsOf(s, v).map((p) => [`d:${p.ma_sv}|${p.ma_gv}`, p.diem_ca_nhan]))
const SEAT = { CHU_TICH: 'Chủ tịch', THU_KY: 'Thư ký', UY_VIEN: 'Ủy viên' }

const resultsOf = (s, v) => (s.ket_qua_tung_buoi || []).filter((x) => String(x.ma_hd) === v.hd && String(x.ma_de_tai) === v.topic)
// biên bản đã lưu, điền sẵn khi Thư ký mở lại để sửa; người không có phiếu chấm nào là người vắng
const savedMinutes = (s, v) => {
  const b = minutesOf(s, v)
  if (!b) return {}
  const list = sheetsOf(s, v)
  const results = resultsOf(s, v)
  return {
    away: b.vang_thanh_vien || (list.length ? board(s, v).filter((m) => !list.some((p) => p.ma_gv === m.ma_gv)).map((m) => m.ma_gv) : []),
    vang: results.length ? results.filter((x) => x.vang).map((x) => x.ma_sv) : examinees(s, v).filter((sv) => !list.some((p) => p.ma_sv === sv)),
    failed: results.filter((x) => x.danh_khong_dat).map((x) => x.ma_sv),
    noi_dung_hoi_dap: b.noi_dung_hoi_dap || '',
    yeu_cau_chinh_sua: b.yeu_cau_chinh_sua || '',
  }
}
const isDefense = (s, v) => s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.loai_hd === 'BAO_VE'
const studentList = (s, v) => examinees(s, v).map((sv) => [sv, person(s, sv)])

// máy chủ tính sẵn: bỏ người được hoãn, người đã đạt và người hết lượt bảo vệ
const examinees = (s, v) => s.phan_bo_de_tai_hoi_dong?.find((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic)?.sv_du_cham || []

// máy chủ báo người chưa đủ điều kiện bảo vệ: nhận 0 điểm, hội đồng không nhập
const ineligible = (s, v) => s.phan_bo_de_tai_hoi_dong?.find((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic)?.sv_khong_du_dk || []
const ineligibleNote = (s, v) => {
  const names = ineligible(s, v).map((sv) => person(s, sv))
  return names.length ? `${names.join(', ')} không đủ điều kiện bảo vệ nên nhận 0 điểm, không phải nhập điểm.` : ''
}
// Họp không hợp lệ khi vắng Chủ tịch, Thư ký hoặc từ 1/3 số thành viên (máy chủ cũng chặn)
const quorum = (s, v) => {
  const seats = councilOf(s, v)
  const away = seats.filter((m) => v.away?.includes(m.ma_gv))
  return away.length && (away.some((m) => m.vai_tro_hd !== 'UY_VIEN') || away.length * 3 >= seats.length)
    ? 'Buổi họp không hợp lệ vì vắng Chủ tịch, Thư ký hoặc từ 1/3 số thành viên. Hãy báo Ban Chủ nhiệm Khoa hoãn phần họp của đề tài này, hoặc đổi thành viên nếu hội đồng chưa lập biên bản nào. Phiếu đã lưu không cản việc này.' : ''
}
// buổi bảo vệ: Thư ký công bố nhận xét của hai giảng viên và câu hỏi phản biện, sinh viên trả lời trước hội đồng
const readReviews = (s, v) => {
  if (!isDefense(s, v)) return null
  const of = (kind) => s.nhan_xet_bm07_bm08?.find((n) => String(n.ma_de_tai) === v.topic && n.loai_phieu === kind)
  const guide = of('BM07_GVHD'), reviewer = of('BM08_GVPB')
  return { lines: [
    ['Câu hỏi của phản biện, sinh viên phải trả lời', (reviewer?.cau_hoi_phan_bien || []).map((q, i) => `\n${i + 1}. ${q}`).join('')],
    [`Nhận xét của phản biện${reviewer ? ` (${person(s, reviewer.ma_gv)})` : ''}`, reviewer?.noi_dung_nhan_xet],
    [`Nhận xét của người hướng dẫn${guide ? ` (${person(s, guide.ma_gv)})` : ''}`, guide?.noi_dung_nhan_xet],
  ] }
}
// điểm và biên bản để Chủ tịch xem lại ngay trong hộp thoại ký
const readMinutes = (s, v) => {
  const b = minutesOf(s, v)
  if (!b) return null
  const sheets = sheetsOf(s, v)
  const graders = councilOf(s, v).filter((m) => sheets.some((p) => p.ma_gv === m.ma_gv))
  const score = (sv, gv) => sheets.find((p) => p.ma_sv === sv && p.ma_gv === gv)?.diem_ca_nhan
  const results = resultsOf(s, v)
  const rows = examinees(s, v).map((sv) => {
    const list = graders.map((m) => score(sv, m.ma_gv))
    const given = list.filter((x) => x != null)
    return [person(s, sv), ...(results.length ? [sessionResult(results.find((r) => r.ma_sv === sv))] : []), ...list, given.length ? null : 'Vắng hoặc không đủ điều kiện']
  })
  const noted = rows.some((x) => x.at(-1))
  return { tables: [{ title: 'Điểm đã chấm', head: ['Sinh viên', ...(results.length ? ['Kết quả'] : []), ...graders.map((m) => [person(s, m.ma_gv), SEAT[m.vai_tro_hd]]), ...(noted ? ['Ghi chú'] : [])], rows: noted ? rows : rows.map((x) => x.slice(0, -1)) }],
    lines: [['Hỏi đáp', b.noi_dung_hoi_dap], ['Yêu cầu chỉnh sửa', b.yeu_cau_chinh_sua]] }
}
// tổng kết và kết quả đứng ngay sau tên, để màn hình hẹp vẫn thấy trước khi ký
const readGrades = (s) => ({ tables: signable(s).map((t) => ({ title: t.ten_de_tai, head: ['Sinh viên', 'Tổng kết', 'Kết quả', ...GRADE_HEAD.slice(1, -1)],
  rows: gradesOf(s, t).map((d) => [person(s, d.ma_sv), d.diem_tong_ket, t.trang_thai_de_tai === 'KHONG_DU_DK' ? 'Không đủ điều kiện' : d.ket_qua_bao_ve === 'DAT' ? 'Đạt' : 'Không đạt', ...gradeRow('', d).slice(1, -1)]) })) })
const bm11 = (s, v) => s.xac_nhan_chinh_sua_bm11?.find((x) => String(x.ma_bm11) === v.id)
// yêu cầu chỉnh sửa của hội đồng, gộp các lần bảo vệ
const requests = (s, id) => (s.bien_ban_hoi_dong || []).filter((b) => String(b.ma_de_tai) === String(id) && b.yeu_cau_chinh_sua
  && s.hoi_dong?.find((h) => h.ma_hd === b.ma_hd)?.loai_hd === 'BAO_VE').map((b) => b.yeu_cau_chinh_sua).join('; ')
const readRevision = (s, v) => {
  const x = bm11(s, v)
  return x && { lines: [['Hội đồng yêu cầu', requests(s, x.ma_de_tai)], ['Sinh viên đã sửa', x.noi_dung_da_sua]], file: x.tep_bao_cao_luu_chieu_url && ['Bản đã sửa', x.tep_bao_cao_luu_chieu_url] }
}
// chỉ những tư cách mà người đăng nhập còn phải ký
const signAs = (s, v) => {
  const x = bm11(s, v)
  if (!x) return [['gvhd', 'Giảng viên hướng dẫn'], ['tk', 'Thư ký hội đồng']]
  return [...(!x.xac_nhan_gvhd && ownTopic(s, x.ma_de_tai) ? [['gvhd', 'Giảng viên hướng dẫn']] : []), ...(!x.xac_nhan_thu_ky_hd && secretaryOf(s, x.ma_de_tai) ? [['tk', 'Thư ký hội đồng']] : [])]
}

// bảng điểm đã khóa sổ, xuất ra tệp .xlsx có định dạng (chức năng 6.12)
async function exportGrades(v, s) {
  const maDot = v.ma_dot || s.dot_do_an?.ma_dot
  const { data } = await api('/grades?ma_dot=' + encodeURIComponent(maDot))
  const head = ['Mã sinh viên', 'Họ tên', 'Đề tài', 'A11', 'A12', 'A13', 'A14', 'A22', 'Tổng kết', 'Kết quả']
  const rows = data.map((d) => [d.ma_sv, d.ho_ten, d.ten_de_tai,
    d.a11_5, d.a12_10, d.a13_15, d.a14_15, d.a22_55, d.diem_tong_ket, d.trang_thai_de_tai === 'KHONG_DU_DK' ? 'Không đủ điều kiện bảo vệ' : d.ket_qua_bao_ve === 'DAT' ? 'Đạt' : 'Không đạt'])
  if (!rows.length) throw new Error(`Đợt ${maDot} chưa có điểm nào đã khóa sổ.`)
  await saveXlsx(`bang-diem-${maDot}`, [head, ...rows], 'Bảng điểm học phần đã khóa sổ')
  return { message: `Đã xuất bảng điểm đợt ${maDot}.` }
}

export const diem = {
  name: 'Điểm',
  tables: [
    slotTable,
    { ...topicTable, roles: ['SV', 'GVU'] }, // sinh viên nộp bản chỉnh sửa, Giáo vụ khóa sổ ở bảng này
    { title: 'Biên bản', rows: (s) => s.bien_ban_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Yêu cầu chỉnh sửa', 'yeu_cau_chinh_sua'], ['Chủ tịch ký', 'ky_chu_tich'], ['Đã đối chiếu', 'giao_vu_doi_chieu_ban_cung'], ['Sai lệch chờ sửa', 'sai_lech']] },
    { title: 'Điểm học phần', rows: (s) => s.diem_hoc_phan_sv, cols: [['Đề tài', 'ma_de_tai'], ['Sinh viên', 'ma_sv'], ['Quá trình', 'a11_5', 'A11 · 5%'], ['Hướng dẫn', 'a12_10', 'A12 · 10%'], ['BC1', 'a13_15', 'A13 · 15%'], ['BC2', 'a14_15', 'A14 · 15%'], ['Bảo vệ', 'a22_55', 'A22 · 55%'], ['Tổng kết', 'diem_tong_ket'], ['Kết quả', 'ket_qua_bao_ve'], ['Khoa ký', 'bcn_ky_duyet'], ['Khóa sổ', 'da_khoa_so_hoc_phan']] },
    { title: 'Giấy xác nhận chỉnh sửa sau bảo vệ', kind: 'bm11', rows: (s) => s.xac_nhan_chinh_sua_bm11, cols: [['Đề tài', 'ma_de_tai'], ['Nội dung đã sửa', 'noi_dung_da_sua'], ['GVHD', 'xac_nhan_gvhd'], ['Thư ký', 'xac_nhan_thu_ky_hd'], ['Giáo vụ', 'giao_vu_nhan_luu_chieu'], ['Cần sửa tiếp', 'yeu_cau_sua_tiep']] },
    { ...topicTable, roles: ['GV', 'TBM', 'BCN', 'ADMIN'] },
  ],
  actions: [
    {
      title: 'Chấm điểm hội đồng', submitLabel: 'Lưu điểm',
      read: readReviews,
      roles: ['GV'],
      path: (v) => `/councils/${v.hd}/topics/${v.topic}/my-score`,
      warn: (s, v) => pendingPostpone(s, v) || ineligibleNote(s, v),
      validate: (v, s) => pendingPostpone(s, v),
      initial: (s, v) => Object.fromEntries(sheetsOf(s, v).filter((p) => p.ma_gv === s.currentUserId).map((p) => ['d:' + p.ma_sv, p.diem_ca_nhan])),
      fields: (s, v) => [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), ...examinees(s, v).filter((sv) => !ineligible(s, v).includes(sv)).map((sv) => Opt('d:' + sv, `Điểm của ${person(s, sv)}`, { type: 'number', min: 0, max: 10, decimals: 1, cell: { title: 'Điểm bạn chấm (0–10), vắng thì để trống', row: sv, rowName: person(s, sv), col: 'diem', colName: 'Điểm' } }))],
      body: (v, s) => ({ scores: { ...Object.fromEntries(sheetsOf(s, v).filter((p) => p.ma_gv === s.currentUserId).map((p) => [p.ma_sv, p.diem_ca_nhan])), ...collect(v, 'd:') } }),
    },
    {
      title: 'Nhập điểm và lập biên bản hội đồng', submitLabel: 'Lưu điểm và biên bản',
      read: readReviews,
      roles: ['GV'],
      grid: true,
      path: (v) => `/councils/${v.hd}/topics/${v.topic}/scores`,
      warn: (s, v) => { const x = minutesOf(s, v)?.sai_lech; return x ? `Giáo vụ Khoa thấy biên bản lệch với bản giấy: ${x.replace(/[.\s]+$/, '')}. Sửa xong thì Chủ tịch ký lại.` : pendingPostpone(s, v) || quorum(s, v) || ineligibleNote(s, v) },
      validate: (v, s) => pendingPostpone(s, v) || quorum(s, v),
      initial: (s, v) => ({ ...savedScores(s, v), ...savedMinutes(s, v) }),
      fields: (s, typed) => {
        const v = { ...savedMinutes(s, typed), ...typed }
        const seats = board(s, v).filter((m) => !v.away?.includes(m.ma_gv))
        const present = examinees(s, v).filter((sv) => !v.vang?.includes(sv) && !ineligible(s, v).includes(sv))
        const scored = (gv) => present.every((sv) => sheetsOf(s, v).some((p) => p.ma_sv === sv && p.ma_gv === gv))
        return [
          Sel('hd', 'Hội đồng', councils),
          Sel('topic', 'Đề tài', councilTopics),
          Opt('away', 'Thành viên hội đồng vắng họp', { type: 'multi', options: () => councilOf(s, v).map((m) => [m.ma_gv, person(s, m.ma_gv)]) }),
          Opt('vang', 'Sinh viên vắng', { type: 'multi', options: () => studentList(s, v) }),
          // mỗi sinh viên một dòng, mỗi thành viên một cột
          ...present.flatMap((sv) => seats.map((m) => F(`d:${sv}|${m.ma_gv}`, `${person(s, sv)} · ${person(s, m.ma_gv)} (0–10)`, {
            type: 'number', min: 0, max: 10, decimals: 1,
            cell: { row: sv, rowName: person(s, sv), col: m.ma_gv, colName: person(s, m.ma_gv), seat: SEAT[m.vai_tro_hd], note: scored(m.ma_gv) ? 'đã chấm' : m.ma_gv === s.currentUserId ? 'bạn nhập' : 'chưa chấm' },
          }))),
          ...(isDefense(s, v) ? [Opt('failed', 'Sinh viên bảo vệ không đạt', { type: 'multi', options: () => studentList(s, v).filter(([sv]) => present.includes(sv)) })] : []),
          Opt('noi_dung_hoi_dap', 'Nội dung hỏi đáp (ghi lý do nếu có sinh viên không đạt)', { type: 'textarea' }),
          Opt('yeu_cau_chinh_sua', 'Yêu cầu chỉnh sửa', { type: 'textarea' }),
        ]
      },
      body: (typed, s) => {
        const v = { ...savedMinutes(s, typed), ...typed }
        const scores = {}
        // chỉ gửi ô Thư ký đã gõ; ô còn lại máy chủ lấy phiếu mới nhất của thành viên
        Object.entries(collect(typed, 'd:')).forEach(([k, x]) => { const [sv, gv] = k.split('|'); (scores[sv] ||= {})[gv] = x })
        const flags = (list) => Object.fromEntries((list || []).map((sv) => [sv, true]))
        return { scores, vang_bao_ve: flags(v.vang), khong_dat: flags(v.failed), vang_thanh_vien: v.away || [], noi_dung_hoi_dap: v.noi_dung_hoi_dap, yeu_cau_chinh_sua: v.yeu_cau_chinh_sua }
      },
    },
    { title: 'Ký xác nhận biên bản hội đồng', read: readMinutes, submitLabel: 'Ký xác nhận', confirm: 'Sau khi ký xác nhận, biên bản và điểm chấm của đề tài này không thể chỉnh sửa nữa.', roles: ['GV'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/chair-sign`, fields: [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics)], body: empty },
    { title: 'Đối chiếu biên bản giấy', read: readMinutes, submitLabel: 'Gửi kết quả', roles: ['GVU'], path: (v) => `/councils/${v.hd}/topics/${v.topic}/verify-hardcopy`, fields: (_s, v) => [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), approve('Kết quả đối chiếu', { yes: 'Khớp bản giấy', no: 'Có sai lệch' }), ...(v.approve === '0' ? [F('ly_do', 'Sai lệch ở đâu (Thư ký sửa, Chủ tịch ký lại)', { type: 'textarea' })] : [])], body: without('hd', 'topic') },
    { title: 'Nộp bản chỉnh sửa sau bảo vệ', submitLabel: 'Nộp bản chỉnh sửa', roles: ['SV'], confirm: 'Nộp bản mới thì giảng viên hướng dẫn, Thư ký và Giáo vụ phải xác nhận lại từ đầu. Bạn cùng nhóm đã được nhận lưu chiểu thì không phải làm lại.', warn: (s, v) => { const x = s.xac_nhan_chinh_sua_bm11?.find((b) => String(b.ma_de_tai) === v.id); return x?.yeu_cau_sua_tiep ? `Cần sửa tiếp: ${x.yeu_cau_sua_tiep}` : requests(s, v.id) && `Hội đồng yêu cầu: ${requests(s, v.id)}` }, path: (v) => `/topics/${v.id}/bm11`, fields: [pickTopic, F('noi_dung_da_sua', 'Giải trình chỉnh sửa', { type: 'textarea' }), F('tep_bao_cao_luu_chieu_url', 'Bản lưu chiểu')], body: without('id') },
    {
      title: 'Ký xác nhận chỉnh sửa sau bảo vệ', submitLabel: (s) => (s.activeRole === 'GVU' ? 'Ký nhận' : 'Gửi quyết định'),
      roles: ['GV', 'GVU'],
      read: readRevision,
      initial: (s, v) => { const l = signAs(s, v); return s.activeRole === 'GVU' ? { who: 'gvu' } : l.length === 1 ? { who: l[0][0] } : {} },
      path: (v) => `/bm11/${v.id}/sign`,
      fields: (s, v) => [
        Sel('id', 'Hồ sơ', () => (s.xac_nhan_chinh_sua_bm11 || []).map((x) => [String(x.ma_bm11), topicName(s, x.ma_de_tai)])),
        ...(s.activeRole === 'GVU' ? [Sel('who', 'Ký với tư cách', fixed([['gvu', 'Giáo vụ nhận lưu chiểu']]))] : [
          Sel('who', 'Ký với tư cách', () => signAs(s, v)),
          approve('Quyết định (xác nhận rồi thì không rút lại được)', { yes: 'Xác nhận', no: 'Yêu cầu sửa tiếp' }),
          ...(v.approve === '0' ? [F('ly_do', 'Nội dung cần sửa tiếp', { type: 'textarea' })] : []),
        ]),
      ],
      body: ({ id, ...v }, s) => ({ who: s.activeRole === 'GVU' ? 'gvu' : signAs(s, { id })[0]?.[0], ...v, tep: s.xac_nhan_chinh_sua_bm11?.find((x) => String(x.ma_bm11) === id)?.tep_bao_cao_luu_chieu_url }),
    },
    { title: 'Ký duyệt bảng điểm', read: readGrades, submitLabel: 'Ký duyệt', when: (s) => signable(s).length > 0, warn: (s) => `Sẽ ký ${signable(s).length} đề tài đã đủ điểm.`, confirm: 'Chữ ký không có chức năng rút lại.', roles: ['BCN'], path: () => '/grades/sign', fields: [], body: empty },
    { title: 'Xuất bảng điểm', submitLabel: 'Tải Excel', roles: ['GVU'], initial: (s) => ({ ma_dot: s.dot_do_an?.ma_dot }), fields: [Sel('ma_dot', 'Đợt đồ án', (s) => (s.dot || []).map((d) => [d.ma_dot, `${d.ma_dot}${d.ma_dot === s.dot_do_an?.ma_dot ? ' (hiện tại)' : ''}`]))], send: exportGrades },
    { title: 'Khóa sổ học phần', submitLabel: 'Khóa sổ', confirm: 'Khóa sổ cho những bạn đã có kết quả cuối; bạn còn chờ bảo vệ thì khóa sau. Điểm đã khóa không sửa được nữa và không có chức năng mở lại.', roles: ['GVU'], path: (v) => `/topics/${v.id}/lock-grades`, fields: [pickTopic], body: empty },
  ],
}
