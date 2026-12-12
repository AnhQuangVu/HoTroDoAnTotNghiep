// Thao tác gắn vào từng dòng: nút chỉ hiện khi dòng đó đúng giai đoạn và đúng người.
// Máy chủ vẫn kiểm tra lại mọi điều kiện; phần này chỉ để người dùng không phải chọn nhầm.

// Thứ hạng giai đoạn của đề tài, khớp với TopicRules ở máy chủ.
const RANK = {
  CHO_SUA_DE_CUONG: 1, MOI_DANG_KY: 1, DA_PHAN_GVHD: 2, DANG_THUC_HIEN: 2, DU_DK_BC1: 2, DA_CHAM_BC1: 3,
  DU_DK_BC2: 3, DA_CHAM_BC2: 4, DU_DK_BAO_VE: 5, DA_BAO_VE_CHO_SUA: 6, HOAN_THANH_LUU_CHIEU: 7,
}
export const rank = (t) => RANK[t?.trang_thai_de_tai] || 0

const groupOf = (s, t) => s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)
const supervises = (s, t) => groupOf(s, t)?.ma_gvhd === s.currentUserId
const dossier = (s, t) => s.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === t.ma_de_tai)
const council = (s, id) => s.hoi_dong?.find((h) => h.ma_hd === id)
const minutes = (s, p) => s.bien_ban_hoi_dong?.find((b) => b.ma_hd === p.ma_hd && b.ma_de_tai === p.ma_de_tai)
const bm11Of = (s, t) => s.xac_nhan_chinh_sua_bm11?.find((x) => x.ma_de_tai === t.ma_de_tai)
const secretaryOf = (s, maDeTai) => s.phan_bo_de_tai_hoi_dong?.some((p) => p.ma_de_tai === maDeTai
  && council(s, p.ma_hd)?.thanh_vien.some((m) => m.ma_gv === s.currentUserId && m.vai_tro_hd === 'THU_KY'))

const topic = (label, when) => ({ on: 'topic', label, preset: (t) => ({ id: String(t.ma_de_tai) }), when })
const byId = (on, field, label, when) => ({ on, label, preset: (r) => ({ id: String(r[field]) }), when })
const slot = (label, when) => ({ on: 'slot', label, preset: (p) => ({ hd: String(p.ma_hd), topic: String(p.ma_de_tai) }), when })
const user = (label) => byId('user', 'ma_nd', label, () => true)

// Khóa là tiêu đề thao tác trong modules.js
export const ROW_ACTIONS = {
  'Cập nhật hồ sơ': user('Sửa'),
  'Phân vai trò': user('Vai trò'),
  'Khóa hoặc mở khóa tài khoản': user('Khóa/Mở'),
  'Đặt lại mật khẩu': user('Mật khẩu'),

  'Duyệt đơn BM-01': byId('bm01', 'ma_bm01', 'Duyệt', (d, s) => (s.activeRole === 'GV'
    ? d.trang_thai === 'CHO_GV' && d.ma_gvhd_du_kien === s.currentUserId
    : ['CHO_GV', 'CHO_DUYET'].includes(d.trang_thai))),
  'Rời nhóm hoặc gỡ thành viên': byId('group', 'ma_nhom', 'Gỡ thành viên', () => true),
  'Phân công giảng viên hướng dẫn': byId('group', 'ma_nhom', 'Phân công GVHD', () => true),
  'Duyệt phân công GVHD': byId('group', 'ma_nhom', 'Duyệt GVHD', (g) => !!g.ma_gvhd_de_xuat),
  'Duyệt đề cương': topic('Duyệt đề cương', (t, s) => t.trang_thai_de_tai === 'MOI_DANG_KY' && supervises(s, t)),
  'Nộp lại đề cương': topic('Nộp lại đề cương', (t) => t.trang_thai_de_tai === 'CHO_SUA_DE_CUONG'),
  'Xin đổi tên đề tài': topic('Đổi tên', (t) => rank(t) >= 2 && rank(t) <= 3),
  'Duyệt đổi tên đề tài': byId('rename', 'ma_yc', 'Duyệt', (y, s) => y.trang_thai === (s.activeRole === 'GV' ? 'CHO_GVHD' : 'CHO_KHOA')),

  'Nộp tiến độ, BC1, BC2': topic('Nộp bài', (t) => rank(t) >= 2 && rank(t) <= 4),
  'Xác nhận tiến độ, chấm BC1 và BC2': topic('Xác nhận / chấm', (t, s) => supervises(s, t) && rank(t) >= 2 && rank(t) <= 4),
  'Giáo vụ ký nhận hồ sơ báo cáo': topic('Ký nhận', (t) => rank(t) >= 3),

  'Đăng ký bảo vệ': topic('Đăng ký bảo vệ', (t) => rank(t) === 4 && !t.dk_bao_ve_qt10),
  'Giảng viên cho phép bảo vệ': topic('Cho phép bảo vệ', (t, s) => supervises(s, t) && t.dk_bao_ve_qt10 === 1),
  'Nộp hồ sơ bảo vệ BM-09': topic('Nộp hồ sơ', (t, s) => rank(t) === 4 && t.dk_bao_ve_qt10 === 2 && !dossier(s, t)?.du_dieu_kien_ho_so),
  'Giáo vụ xác nhận hồ sơ': topic('Xác nhận hồ sơ', (t, s) => rank(t) === 4 && !!dossier(s, t) && !dossier(s, t).du_dieu_kien_ho_so),
  'Phân công phản biện': topic('Phân công phản biện', (t, s) => !!dossier(s, t)?.du_dieu_kien_ho_so && rank(t) >= 4 && rank(t) <= 5),
  'Lập phiếu nhận xét và chấm điểm': topic('Nhận xét', (t, s) => !!dossier(s, t)?.du_dieu_kien_ho_so && rank(t) >= 4 && rank(t) <= 5
    && (supervises(s, t) || t.ma_gvpb === s.currentUserId)),

  'Phê duyệt hội đồng': byId('council', 'ma_hd', 'Phê duyệt', (h) => h.trang_thai === 'CHO_PHE_DUYET'),
  'Xếp phòng': byId('council', 'ma_hd', 'Xếp phòng', (h) => ['CHO_XEP_PHONG', 'CHO_PHE_DUYET', 'DA_DUYET_CHO_CONG_BO', 'DA_CONG_BO'].includes(h.trang_thai)),
  'Công bố lịch hội đồng': byId('council', 'ma_hd', 'Công bố', (h) => h.trang_thai === 'DA_DUYET_CHO_CONG_BO'),
  'Thư ký nhập điểm và biên bản': slot('Nhập điểm', (p, s) => {
    const h = council(s, p.ma_hd)
    return h?.loai_hd === 'BAO_VE' && ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(h.trang_thai) && secretaryOf(s, p.ma_de_tai)
  }),
  'Giáo vụ đối chiếu biên bản': slot('Đối chiếu', (p, s) => !!minutes(s, p) && !minutes(s, p).giao_vu_doi_chieu_ban_cung),
  'Hoãn bảo vệ': slot('Hoãn', (p, s) => council(s, p.ma_hd)?.loai_hd === 'BAO_VE' && !minutes(s, p)),

  'Nộp bản chỉnh sửa BM-11': topic('Nộp BM-11', (t) => rank(t) === 6),
  'Ký xác nhận BM-11': byId('bm11', 'ma_bm11', 'Ký xác nhận', (x, s) => {
    if (s.activeRole === 'GVU') return !x.giao_vu_nhan_luu_chieu
    const t = s.de_tai?.find((d) => d.ma_de_tai === x.ma_de_tai)
    return (!x.xac_nhan_gvhd && !!t && supervises(s, t)) || (!x.xac_nhan_thu_ky_hd && secretaryOf(s, x.ma_de_tai))
  }),
  'Khóa sổ học phần': topic('Khóa sổ', (t, s) => {
    const x = bm11Of(s, t)
    return rank(t) === 6 && !!x && x.xac_nhan_gvhd && x.xac_nhan_thu_ky_hd && x.giao_vu_nhan_luu_chieu
  }),
}
