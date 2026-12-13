// Xem danh sách người sắp đến hạn hoặc trễ hạn và gửi email nhắc (FR-09.4).
import { useRef, useState } from 'react'
import { api } from './api.js'
import { saveXlsx } from './exports.js'

export default function Reminders({ notify }) {
  const dialog = useRef(null)
  const [data, setData] = useState(null)
  const [sent, setSent] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function open() {
    setError('')
    setSent(false)
    setBusy(true)
    dialog.current.showModal()
    try {
      const res = await api('/admin/reminders')
      setData(res.data)
    } catch (err) {
      setError(err.message)
    }
    setBusy(false)
  }

  async function send() {
    setError('')
    setBusy(true)
    try {
      const res = await api('/admin/reminders', {})
      setData(res.data)
      setSent(true)
      notify(res.message)
    } catch (err) {
      setError(err.message)
    }
    setBusy(false)
  }

  const list = data?.danh_sach || []

  return (
    <>
      <button className="btn" onClick={open}>Gửi email nhắc hạn và cảnh báo chậm</button>
      <dialog ref={dialog} className="preview">
        <div className="detail">
          <h3 tabIndex={-1}>Danh sách nhắc hạn và cảnh báo chậm</h3>
          {error && <p role="alert" className="alert">{error}</p>}
          {data && (
            <>
              <p>
                Có <b>{data.can_nhac}</b> người cần nhắc.
                {!data.smtp && <span className="muted"> (Chưa cấu hình máy chủ thư SMTP trong .env nên chỉ xem danh sách, chưa gửi được email.)</span>}
                {sent && data.smtp && <span> Đã gửi <b>{data.da_gui}</b> thư.</span>}
              </p>
              {list.length === 0 ? <p className="blank">Không có ai trễ hạn hay sắp hết hạn.</p> : (
                <div className="scroll">
                  <table className="data">
                    <thead>
                      <tr>
                        <th>Mã</th>
                        <th>Họ tên</th>
                        <th>Email</th>
                        <th>Việc cần làm / Trễ hạn</th>
                        {sent && <th>Trạng thái</th>}
                      </tr>
                    </thead>
                    <tbody>
                      {list.map((r) => (
                        <tr key={r.ma_nd}>
                          <td>{r.ma_nd}</td>
                          <td>{r.ho_ten}</td>
                          <td>{r.email || '—'}</td>
                          <td className="long">{r.viec.join('; ')}</td>
                          {sent && <td><span className={'badge ' + (r.da_gui ? 'green' : 'slate')}>{r.da_gui ? 'Đã gửi' : 'Chưa gửi'}</span></td>}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
          <div className="dialog-foot">
            <button type="button" className="btn ghost" onClick={() => dialog.current.close()}>Đóng</button>
            {list.length > 0 && (
              <button type="button" className="btn" onClick={() => saveXlsx('danh-sach-nhac-han', [
                ['Mã', 'Họ tên', 'Email', 'Việc cần làm'],
                ...list.map((r) => [r.ma_nd, r.ho_ten, r.email || '', r.viec.join('; ')]),
              ]).catch((e) => setError(e.message))}>Xuất Excel</button>
            )}
            <button type="button" className="btn primary" disabled={busy || !list.length} onClick={send}>
              {busy ? 'Đang xử lý…' : 'Gửi email nhắc hạn'}
            </button>
          </div>
        </div>
      </dialog>
    </>
  )
}
