// Xuất biểu mẫu BM ra Word cho một đề tài: máy chủ chỉ liệt kê mẫu đã có dữ liệu.
import { useRef, useState } from 'react'
import { api, download } from './api.js'

export default function Forms({ topic }) {
  const dialog = useRef(null)
  const [list, setList] = useState(null)
  const [error, setError] = useState('')

  async function open() {
    setList(null)
    setError('')
    dialog.current.showModal()
    try {
      setList((await api(`/topics/${topic.ma_de_tai}/forms`)).data)
    } catch (e) {
      setError(e.message)
    }
  }

  const save = (ma) => download(`/api/topics/${topic.ma_de_tai}/forms/${ma}`, ma + '.docx').catch((e) => setError(e.message))

  return (
    <>
      <button className="btn small" onClick={open}>Biểu mẫu</button>
      <dialog ref={dialog}>
        <div className="assistant">
          <h3>Xuất biểu mẫu</h3>
          <p><b>{topic.ten_de_tai}</b></p>
          {error && <p role="alert" className="alert">{error}</p>}
          {!list && !error && <p className="muted">Đang tải…</p>}
          {list?.map((f) => (
            <p key={f.ma}><button className="btn small" onClick={() => save(f.ma)}>Tải Word</button> {f.ma} · {f.ten}</p>
          ))}
          <div className="dialog-foot"><button className="btn ghost" onClick={() => dialog.current.close()}>Đóng</button></div>
        </div>
      </dialog>
    </>
  )
}
