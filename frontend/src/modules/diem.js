import { saveXlsx } from '../exports.js'
import { defensesOf, signable } from '../rows.js'
import { person, topic, topicName, students, councils, councilTopics, F, Opt, Sel, fixed, pickTopic, approve, without, empty, collect, topicTable, slotTable } from './chung.js'

// sinh viên có mặt và giảng viên được chấm đề tài đang chọn (không gồm người hướng dẫn)
const board = (s, v) => {
  const gvhd = s.nhom_sv?.find((g) => g.ma_nhom === topic(s, v.topic)?.ma_nhom)?.ma_gvhd
  return s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.thanh_vien.filter((m) => m.ma_gv !== gvhd) || []
}
const isDefense = (s, v) => s.hoi_dong?.find((h) => String(h.ma_hd) === v.hd)?.loai_hd === 'BAO_VE'
const studentList = (s, v) => examinees(s, v).map((sv) => [sv, person(s, sv)])

// lần 2 chỉ chấm người chưa đạt lần 1 (hoặc đã có phiếu ở hội đồng này), khớp với máy chủ
const examinees = (s, v) => {
  const all = students(s, v.topic)
  const first = defensesOf(s, v.topic)[0]
  if (!isDefense(s, v) || !first || String(first.ma_hd) === v.hd) return all
  return all.filter((sv) => s.diem_hoc_phan_sv?.some((d) => String(d.ma_de_tai) === v.topic && d.ma_sv === sv && d.ket_qua_bao_ve === 'KHONG_DAT')
    || s.phieu_cham_hoi_dong?.some((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic && p.ma_sv === sv))
}

// bảng điểm đã khóa sổ, xuất ra tệp .xlsx có định dạng (chức năng 6.12)
function exportGrades(s) {
  const head = ['Mã sinh viên', 'Họ tên', 'Đề tài', 'A11', 'A12', 'A13', 'A14', 'A22', 'Tổng kết', 'Kết quả']
  const rows = (s.diem_hoc_phan_sv || []).filter((d) => d.da_khoa_so_hoc_phan).map((d) => [d.ma_sv, person(s, d.ma_sv), topicName(s, d.ma_de_tai),
    d.a11_5, d.a12_10, d.a13_15, d.a14_15, d.a22_55, d.diem_tong_ket, d.ket_qua_bao_ve === 'DAT' ? 'Đạt' : 'Không đạt'])
  if (!rows.length) return window.alert('Chưa có điểm nào đã khóa sổ.')
  return saveXlsx(`bang-diem-${s.dot_do_an?.ma_dot || 'dot'}`, [head, ...rows], 'Bảng điểm học phần đã khóa sổ')
    .catch((e) => window.alert(e.message))
}

export const diem = {
  name: 'Điểm',
  tables: [
    topicTable,
    slotTable,
    { title: 'Biên bản', rows: (s) => s.bien_ban_hoi_dong, cols: [['Hội đồng', 'ma_hd'], ['Đề tài', 'ma_de_tai'], ['Yêu cầu chỉnh sửa', 'yeu_cau_chinh_sua'], ['Chủ tịch ký', 'ky_chu_tich'], ['Đã đối chiếu', 'giao_vu_doi_chieu_ban_cung']] },
    { title: 'Điểm học phần', rows: (s) => s.diem_hoc_phan_sv, cols: [['Đề tài', 'ma_de_tai'], ['Sinh viên', 'ma_sv'], ['Quá trình 5% (A11)', 'a11_5'], ['Đề cương 10% (A12)', 'a12_10'], ['BC1 15% (A13)', 'a13_15'], ['BC2 15% (A14)', 'a14_15'], ['Bảo vệ 55% (A22)', 'a22_55'], ['Tổng kết', 'diem_tong_ket'], ['Kết quả', 'ket_qua_bao_ve'], ['Khoa ký', 'bcn_ky_duyet'], ['Khóa sổ', 'da_khoa_so_hoc_phan']] },
    { title: 'Giấy xác nhận chỉnh sửa sau bảo vệ', kind: 'bm11', rows: (s) => s.xac_nhan_chinh_sua_bm11, cols: [['Đề tài', 'ma_de_tai'], ['Nội dung đã sửa', 'noi_dung_da_sua'], ['GVHD', 'xac_nhan_gvhd'], ['Thư ký', 'xac_nhan_thu_ky_hd'], ['Giáo vụ', 'giao_vu_nhan_luu_chieu'], ['Cần sửa tiếp', 'yeu_cau_sua_tiep']] },
  ],
  actions: [
    {
      title: 'Phiếu chấm của tôi',
      roles: ['GV'],
      path: (v) => `/councils/${v.hd}/topics/${v.topic}/my-score`,
      fields: (s, v) => [Sel('hd', 'Hội đồng', councils), Sel('topic', 'Đề tài', councilTopics), ...examinees(s, v).map((sv) => F('d:' + sv, `Điểm (0–10): ${person(s, sv)}`, { type: 'number', min: 0, max: 10 }))],
      body: (v) => ({ scores: collect(v, 'd:') }),
    },
    {
      title: 'Thư ký nhập điểm và biên bản',
      roles: ['GV'],
      grid: true,
      path: (v) => `/councils/${v.hd}/topics/${v.topic}/scores`,
      fields: (s, v) => {
        const seats = board(s, v).filter((m) => !v.away?.includes(m.ma_gv))
        const present = examinees(s, v).filter((sv) => !v.vang?.includes(sv))
        // điểm thành viên đã tự ghi: để trống ô thì máy chủ dùng điểm này
        const own = (sv, gv) => s.phieu_cham_hoi_dong?.find((p) => String(p.ma_hd) === v.hd && String(p.ma_de_tai) === v.topic && p.ma_sv === sv && p.ma_gv === gv)?.diem_ca_nhan
        return [
          Sel('hd', 'Hội đồng', councils),
          Sel('topic', 'Đề tài', councilTopics),
          Opt('away', 'Thành viên hội đồng vắng họp', { type: 'multi', options: () => board(s, v).map((m) => [m.ma_gv, person(s, m.ma_gv)]) }),
          Opt('vang', 'Sinh viên vắng', { type: 'multi', options: () => studentList(s, v) }),
          ...present.flatMap((sv) => seats.map((m) => (own(sv, m.ma_gv) != null
            ? Opt(`d:${sv}|${m.ma_gv}`, `${person(s, sv)} · ${person(s, m.ma_gv)} (0–10, đã tự ghi ${own(sv, m.ma_gv)})`, { type: 'number', min: 0, max: 10 })
            : F(`d:${sv}|${m.ma_gv}`, `${person(s, sv)} · ${person(s, m.ma_gv)} (0–10)`, { type: 'number', min: 0, max: 10 })))),
          ...(isDefense(s, v) ? [Opt('failed', 'Sinh viên bảo vệ không đạt', { type: 'multi', options: () => studentList(s, v) })] : []),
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
    { title: 'Nộp bản chỉnh sửa sau bảo vệ', roles: ['SV'], confirm: 'Nộp bản mới thì giảng viên hướng dẫn, Thư ký và Giáo vụ phải xác nhận lại từ đầu.', warn: (s, v) => { const x = s.xac_nhan_chinh_sua_bm11?.find((b) => String(b.ma_de_tai) === v.id); return x?.yeu_cau_sua_tiep ? `Cần sửa tiếp: ${x.yeu_cau_sua_tiep}` : '' }, path: (v) => `/topics/${v.id}/bm11`, fields: [pickTopic, F('noi_dung_da_sua', 'Giải trình chỉnh sửa', { type: 'textarea' }), F('tep_bao_cao_luu_chieu_url', 'Bản lưu chiểu')], body: without('id') },
    {
      title: 'Ký xác nhận chỉnh sửa sau bảo vệ',
      roles: ['GV', 'GVU'],
      path: (v) => `/bm11/${v.id}/sign`,
      fields: (s, v) => [
        Sel('id', 'Hồ sơ', () => (s.xac_nhan_chinh_sua_bm11 || []).map((x) => [String(x.ma_bm11), topicName(s, x.ma_de_tai)])),
        ...(s.activeRole === 'GVU' ? [Sel('who', 'Ký với tư cách', fixed([['gvu', 'Giáo vụ nhận lưu chiểu']]))] : [
          Sel('who', 'Ký với tư cách', fixed([['gvhd', 'Giảng viên hướng dẫn'], ['tk', 'Thư ký hội đồng']])),
          approve('Quyết định (xác nhận rồi thì không rút lại được)', { yes: 'Xác nhận', no: 'Yêu cầu sửa tiếp' }),
          ...(v.approve === '0' ? [F('ly_do', 'Nội dung cần sửa tiếp', { type: 'textarea' })] : []),
        ]),
      ],
      body: ({ id, ...v }, s) => ({ ...v, tep: s.xac_nhan_chinh_sua_bm11?.find((x) => String(x.ma_bm11) === id)?.tep_bao_cao_luu_chieu_url }),
    },
    { title: 'Ký duyệt bảng điểm', when: (s) => signable(s).length > 0, warn: (s) => `Sẽ ký ${signable(s).length} đề tài đã đủ điểm: ${signable(s).map((t) => t.ten_de_tai).join('; ')}.`, confirm: 'Chữ ký không có chức năng rút lại.', roles: ['BCN'], path: () => '/grades/sign', fields: [], body: empty },
    { title: 'Xuất bảng điểm', roles: ['GVU'], run: exportGrades },
    { title: 'Khóa sổ học phần', confirm: 'Sau khi khóa sổ, điểm của đề tài không sửa được nữa và không có chức năng mở lại.', roles: ['GVU'], path: (v) => `/topics/${v.id}/lock-grades`, fields: [pickTopic], body: empty },
  ],
}
