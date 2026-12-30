// Số liệu điều hành cho Ban Chủ nhiệm, Trưởng bộ môn, Giáo vụ: tính từ dữ liệu đợt hiện tại trong /state.
import { load as countLoad, nextDays } from '../rows.js'
import { Table } from '../ui.jsx'

const percent = (n, total) => (total ? Math.round((n * 100) / total) + '%' : '—')

export default function Insights({ state }) {
  const dot = state.dot_do_an?.ma_dot
  const me = state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)
  const mine = (bm) => state.activeRole !== 'TBM' || bm === me?.ma_bo_mon
  const people = state.nguoi_dung || []
  const groups = (state.nhom_sv || []).filter((g) => g.ma_dot === dot)
  const topics = (state.de_tai || []).filter((t) => groups.some((g) => g.ma_nhom === t.ma_nhom && mine(g.ma_bo_mon)))
  // sinh viên thường chưa ghi bộ môn: đã có nhóm thì tính theo bộ môn của nhóm
  const deptOf = (u) => groups.find((g) => g.thanh_vien.some((m) => m.ma_sv === u.ma_nd))?.ma_bo_mon || u.ma_bo_mon
  const students = people.filter((u) => u.dk_ma_dot === dot && u.dk_trang_thai !== 'THOI_LAM' && mine(deptOf(u)))
  const inGroup = new Set(groups.flatMap((g) => g.thanh_vien.map((m) => m.ma_sv)))
  const withTopic = new Set(groups.filter((g) => topics.some((t) => t.ma_nhom === g.ma_nhom)).flatMap((g) => g.thanh_vien.map((m) => m.ma_sv)))
  const noGroup = students.filter((u) => !inGroup.has(u.ma_nd)).length
  const noTopic = students.filter((u) => !withTopic.has(u.ma_nd)).length
  const groupOf = (t) => groups.find((g) => g.ma_nhom === t.ma_nhom)
  const late = topics.filter((t) => nextDays(state, t) < 0)

  const departments = (state.bo_mon || []).filter((b) => mine(b.ma_bo_mon))
  const gvList = people.filter((u) => u.roles.includes('GV') && (mine(u.ma_bo_mon) || groups.some((g) => g.ma_gvhd === u.ma_nd && mine(g.ma_bo_mon))))
  const dupNames = new Set(gvList.filter((u, i) => gvList.some((x, j) => i !== j && x.ho_ten === u.ho_ten)).map((u) => u.ho_ten))
  const load = gvList.map((u) => {
    const b = state.bo_mon?.find((x) => x.ma_bo_mon === u.ma_bo_mon)
    const { taken, waiting } = countLoad(state, u.ma_nd)
    const display = dupNames.has(u.ho_ten) ? `${u.ho_ten} (${u.ma_nd})` : u.ho_ten
    return { ho_ten: display, bo_mon: b?.ten_bo_mon || '—', tai: b ? `${taken}/${b.dinh_muc_duyet}${taken > b.dinh_muc_duyet ? ` (vượt ${taken - b.dinh_muc_duyet})` : ''}${waiting ? ` · ${waiting} chờ duyệt` : ''}` : String(taken), vuot: b ? taken - b.dinh_muc_duyet : 0 }
  }).sort((a, b) => b.vuot - a.vuot)
  const grades = departments.map((b) => {
    const scores = (state.diem_hoc_phan_sv || []).filter((d) => d.diem_tong_ket != null
      && topics.some((t) => t.ma_de_tai === d.ma_de_tai && groups.find((g) => g.ma_nhom === t.ma_nhom)?.ma_bo_mon === b.ma_bo_mon))
    const count = (lo, hi) => scores.filter((d) => d.diem_tong_ket >= lo && d.diem_tong_ket < hi).length
    return {
      bo_mon: b.ten_bo_mon, tong: scores.length, kem: count(0, 4), trung_binh: count(4, 6.5), kha: count(6.5, 8), gioi: count(8, 11),
      dat: percent(scores.filter((d) => d.ket_qua_bao_ve === 'DAT').length, scores.length), // hội đồng kết luận không đạt thì điểm trên 4 vẫn là không đạt,
    }
  })

  return (
    <>
      <div className="stats">
        {[['SV chưa có nhóm', percent(noGroup, students.length), `${noGroup}/${students.length}`],
          ['SV chưa có đề tài', percent(noTopic, students.length), `${noTopic}/${students.length}`],
          ['Đề tài quá hạn mốc', late.length, `trên ${topics.length} đề tài`]].map(([label, n, note]) => (
          <div className="stat" key={label}><b>{n}</b><span>{label} ({note})</span></div>
        ))}
      </div>
      <Table title="Đề tài đang trễ hạn" state={state} cols={[['Đề tài', 'ten_de_tai'], ['Nhóm', (t) => groupOf(t)?.ten_nhom], ['Giảng viên hướng dẫn', (t) => people.find((u) => u.ma_nd === groupOf(t)?.ma_gvhd)?.ho_ten], ['Trạng thái', 'trang_thai_de_tai'], ['Trễ (ngày)', (t) => -nextDays(state, t)]]} rows={late} />
      <Table title="Tải hướng dẫn của giảng viên" state={state} cols={[['Giảng viên', 'ho_ten'], ['Bộ môn', 'bo_mon'], ['Số nhóm / định mức', 'tai']]} rows={load} />
      <Table title="Phổ điểm theo bộ môn" state={state} cols={[['Bộ môn', 'bo_mon'], ['Đã có điểm', 'tong'], ['Dưới 4', 'kem'], ['4 đến dưới 6,5', 'trung_binh'], ['6,5 đến dưới 8', 'kha'], ['Từ 8', 'gioi'], ['Tỷ lệ đạt', 'dat']]} rows={grades} />
    </>
  )
}
