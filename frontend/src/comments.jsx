// Trao đổi ngắn giữa sinh viên, giảng viên hướng dẫn và phản biện của một đề tài.
import { useEffect, useState } from 'react'
import { api } from './api.js'
import { date } from './labels.js'
import Icon, { IconButton } from './icon.jsx'

export default function Comments({ id }) {
  const [list, setList] = useState(null)
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const load = () => api(`/topics/${id}/comments`).then((r) => { setList(r.data); setError('') }).catch((e) => setError(e.message))
  useEffect(() => { load() }, [id])

  async function send(e) {
    e.preventDefault()
    setBusy(true)
    try {
      await api(`/topics/${id}/comments`, { noi_dung: text })
      setText('')
      await load()
    } catch (err) {
      setError(err.message)
    }
    setBusy(false)
  }

  return (
    <section>
      <h4>Trao đổi</h4>
      {list?.length === 0 && <p className="muted">Chưa có tin nào.</p>}
      <ul className="chat">
        {list?.map((c) => <li key={c.ma_td}><b>{c.ho_ten}</b> <small>{date(c.thoi_gian.slice(0, 16))}</small><p>{c.noi_dung}</p></li>)}
      </ul>
      {error && <p role="alert" className="alert">{error}</p>}
      <form onSubmit={send}>
        <textarea rows="2" maxLength="1000" aria-label="Nội dung trao đổi" placeholder="Hỏi hoặc trả lời ngắn…" value={text} onChange={(e) => setText(e.target.value)} />
        <div className="chat-foot">
          <IconButton name="tailai" label="Tải tin mới" className="ghost" onClick={load} />
          <button className="btn primary small" disabled={busy || !text.trim()}><Icon name="gui" />Gửi</button>
        </div>
      </form>
    </section>
  )
}
