// Các nhóm dự kiến gom theo mã nhóm trên form: Giáo vụ xem trước rồi mới lập.
// Chưa đổi dấu chọn nào thì value để trống, máy chủ tự lập các nhóm khớp.
import { useEffect, useState } from 'react'
import { api } from './api.js'

const KET_QUA = { KHOP: ['green', 'Khớp'], CAN_XEM: ['amber', 'Cần xem lại'], CHUA_DUOC: ['red', 'Chưa lập được'] }
const THU_TU = ['CHUA_DUOC', 'CAN_XEM', 'KHOP']

export default function NhomDuKien({ value, set }) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => {
    api('/groups/from-form', { xem_truoc: true }).then((r) => setData(r.data)).catch((e) => setError(e.message))
  }, [])
  if (error) return <p role="alert" className="alert span-full">{error}</p>
  if (!data) return <p className="muted span-full">Đang tải…</p>

  const dem = (k) => data.nhom.filter((n) => n.ket_qua === k).length
  const chon = value || data.nhom.filter((n) => n.ket_qua === 'KHOP').map((n) => n.khoa)
  const list = [...data.nhom].sort((a, b) => THU_TU.indexOf(a.ket_qua) - THU_TU.indexOf(b.ket_qua))
  return (
    <div className="span-full nhom-khung">
      <p>
        <b>{data.nhom.length} mã nhóm:</b> {dem('KHOP')} khớp, {dem('CAN_XEM')} cần xem lại, {dem('CHUA_DUOC')} chưa lập được.
        {data.chua_co_nhom > 0 && ` Còn ${data.chua_co_nhom} sinh viên chưa khai nhóm.`} Đang chọn lập <b>{chon.length}</b> nhóm.
      </p>
      <div className="scroll nhom-du-kien">
        <table className="grid">
          <thead><tr><th>Lập</th><th>Mã nhóm</th><th>Thành viên</th><th>Giảng viên mong muốn</th><th>Đề tài dự kiến</th><th>Kết quả đối chiếu</th></tr></thead>
          <tbody>{list.map((n) => (
            <tr key={n.khoa}>
              <td data-label="Lập"><input type="checkbox" aria-label={`Lập nhóm ${n.ma_nhom}`} disabled={n.ket_qua === 'CHUA_DUOC'} checked={chon.includes(n.khoa)}
                onChange={(e) => set(e.target.checked ? [...chon, n.khoa] : chon.filter((x) => x !== n.khoa))} /></td>
              <td data-label="Mã nhóm"><b>{n.ma_nhom}</b></td>
              <td data-label="Thành viên">{n.thanh_vien.map((u) => <div key={u.ma_sv}>{u.ho_ten} <small className="muted">{[u.ma_sv, u.lop].filter(Boolean).join(' · ')}</small></div>)}</td>
              <td data-label="Giảng viên mong muốn">{n.giang_vien || 'Không có'}</td>
              <td data-label="Đề tài dự kiến">{n.de_tai.length ? n.de_tai.map((t) => <div key={t}>{t}</div>) : 'Chưa có'}</td>
              <td data-label="Kết quả đối chiếu"><span className={'badge ' + KET_QUA[n.ket_qua][0]}>{KET_QUA[n.ket_qua][1]}</span>
                {[...n.ly_do, ...n.ghi_chu].map((t) => <div key={t}>{t[0].toUpperCase() + t.slice(1)}.</div>)}</td>
            </tr>
          ))}</tbody>
        </table>
      </div>
    </div>
  )
}
