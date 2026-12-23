// Chuông thông báo: sự kiện do người khác làm có liên quan đến mình. "Đã đọc" nhớ theo trình duyệt này.
import { useEffect, useRef, useState } from 'react'
import { api } from './api.js'
import { date } from './labels.js'

export default function Notices({ state }) {
  const key = 'da-doc:' + state.currentUserId + ':' + state.activeRole
  const [list, setList] = useState([])
  const [seen, setSeen] = useState(0)
  const [fresh, setFresh] = useState(0) // mốc để còn tô đậm tin mới trong lúc bảng đang mở
  const box = useRef(null)

  // state đổi sau mỗi lần tải lại; thêm nhịp một phút để thấy việc người khác vừa làm
  useEffect(() => {
    // trang đang bị che thì không hỏi máy chủ; mở lại thì tải ngay
    const load = () => { if (!document.hidden) api('/notifications').then((r) => setList(r.data)).catch(() => {}) }
    setSeen(Number(localStorage.getItem(key) || 0))
    load()
    const timer = setInterval(load, 60000)
    document.addEventListener('visibilitychange', load)
    return () => { clearInterval(timer); document.removeEventListener('visibilitychange', load) }
  }, [state, key])

  useEffect(() => {
    const outside = (e) => { if (box.current?.open && !box.current.contains(e.target)) box.current.open = false }
    document.addEventListener('click', outside)
    return () => document.removeEventListener('click', outside)
  }, [])

  const unread = list.filter((n) => n.ma > seen).length

  function toggle() {
    if (!box.current.open || !list.length) return
    setFresh(seen)
    setSeen(list[0].ma)
    localStorage.setItem(key, String(list[0].ma))
  }

  return (
    <details className="notices" ref={box} onToggle={toggle} onKeyDown={(e) => { if (e.key === 'Escape') { box.current.open = false; box.current.querySelector('summary').focus() } }}>
      <summary className="btn ghost" aria-label={`Thông báo, ${unread} tin chưa đọc`}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.73 21a2 2 0 0 1-3.46 0" />
        </svg>
        <span>Thông báo</span>{unread > 0 && <b>{unread}</b>}
      </summary>
      <ul>
        {list.length === 0 && <li className="muted">Chưa có thông báo.</li>}
        {list.map((n) => (
          <li key={n.ma} className={n.ma > fresh ? 'new' : ''}>{n.noi_dung}<small>{n.doi_tuong} · {date(n.thoi_gian.slice(0, 16))}</small></li>
        ))}
      </ul>
    </details>
  )
}
