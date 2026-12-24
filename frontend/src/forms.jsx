// Xuất biểu mẫu ra Word cho một đề tài: máy chủ chỉ liệt kê mẫu đã có dữ liệu.
import { useRef, useState } from 'react'
import { api, download } from './api.js'
import BusyButton from './busy.jsx'

export default function Forms({ topic }) {
  const dialog = useRef(null)
  const [list, setList] = useState(null)
  const [error, setError] = useState('')

  async function open() {
    setList(null)
    setError('')
    dialog.current.showModal()
    dialog.current.querySelector('h3').focus()
    try {
      setList((await api(`/topics/${topic.ma_de_tai}/forms`)).data)
    } catch (e) {
      setError(e.message)
    }
  }

  const save = (f, kind) => download(`/api/topics/${topic.ma_de_tai}/forms/${f.ma}?format=${kind}`, `${f.ten}.${kind}`).catch((e) => setError(e.message))

  return (
    <>
      <button className="btn small" onClick={open}>Biểu mẫu</button>
      <dialog ref={dialog}>
        <div className="assistant">
          <h3 tabIndex={-1}>Xuất biểu mẫu</h3>
          <p><b>{topic.ten_de_tai}</b></p>
          {error && <p role="alert" className="alert">{error}</p>}
          {!list && !error && <p className="muted">Đang tải…</p>}
          {list?.map((f) => (
            <p key={f.ma}><BusyButton run={() => save(f, 'docx')}>Word</BusyButton> <BusyButton run={() => save(f, 'pdf')}>PDF</BusyButton> {f.ten}</p>
          ))}
          <div className="dialog-foot"><button className="btn ghost" onClick={() => dialog.current.close()}>Đóng</button></div>
        </div>
      </dialog>
    </>
  )
}
