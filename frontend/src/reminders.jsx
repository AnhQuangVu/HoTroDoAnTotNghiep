// Xem danh sách người sắp đến hạn hoặc trễ hạn và gửi email nhắc (FR-09.4).
import { useEffect, useRef, useState } from 'react'
import { api } from './api.js'
import { saveXlsx } from './exports.js'

export default function Reminders({ notify }) {
  const [data, setData] = useState(null)
  const [sent, setSent] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const ask = useRef(null)

  async function load() {
    setError('')
    setBusy(true)
    try {
      const res = await api('/admin/reminders')
      setData(res.data)
    } catch (err) {
      setError(err.message)
    }
    setBusy(false)
  }

  useEffect(() => { load() }, [])

  async function send() {
    ask.current.close()
    setError('')
    setBusy(true)
    try {
      const res = await api('/admin/reminders', {})
      setData(res.data)
      setSent(true)
      if (res.data.da_gui > 0) notify(res.message)
      else setError(res.data.smtp ? 'Chưa gửi được thư nào. Người nhận chưa có email hoặc máy chủ thư đang lỗi.' : res.message)
    } catch (err) {
      setError(err.message)
    }
    setBusy(false)
  }

  const list = data?.danh_sach || []

  return (
    <section className="card">
      <div className="card-head">
        <h2>Danh sách nhắc hạn và cảnh báo chậm <span className="count">{list.length}</span></h2>
        <div className="excel">
          <button type="button" className="btn small" disabled={busy} onClick={load}>Tải lại</button>
          {list.length > 0 && (
            <button type="button" className="btn small" onClick={() => saveXlsx('danh-sach-nhac-han', [
              ['Mã', 'Họ tên', 'Email', 'Việc cần làm'],
              ...list.map((r) => [r.ma_nd, r.ho_ten, r.email || '', r.viec.join('; ')]),
            ], 'Danh sách nhắc hạn và cảnh báo chậm').catch((e) => setError(e.message))}>Xuất Excel</button>
          )}
          <button type="button" className="btn small primary" disabled={busy || !list.length} onClick={() => ask.current.showModal()}>
            {busy ? 'Đang xử lý…' : 'Gửi email nhắc hạn'}
          </button>
        </div>
      </div>
      <dialog ref={ask} aria-label="Xác nhận gửi email nhắc hạn">
        <div className="assistant">
          <h3>Gửi email nhắc hạn</h3>
          <p>Gửi email nhắc cho {list.length} người trong danh sách?</p>
          <div className="dialog-foot">
            <button type="button" className="btn ghost" onClick={() => ask.current.close()}>Hủy</button>
            <button type="button" className="btn primary" onClick={send}>Gửi email</button>
          </div>
        </div>
      </dialog>
      <div className="reminders-body">
        {error && <p role="alert" className="alert">{error}</p>}
        {data && (
          <p className="muted">
            Có <b>{data.can_nhac}</b> người cần nhắc.
            {sent && (data.smtp ? ` Đã gửi ${data.da_gui} thư.` : ' Chưa cấu hình máy chủ thư nên chưa gửi được email.')}
          </p>
        )}
      </div>
      {list.length === 0 ? <p className="blank">{busy ? 'Đang tải…' : 'Không có ai trễ hạn hay sắp hết hạn.'}</p> : (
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
    </section>
  )
}
