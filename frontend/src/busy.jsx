// Nút cho việc tốn thời gian (xuất, tải tệp): khóa lại và báo đang chạy để không bấm lặp.
import { useState } from 'react'

export default function BusyButton({ run, children }) {
  const [busy, setBusy] = useState(false)
  async function click() {
    setBusy(true)
    try { await run() } finally { setBusy(false) }
  }
  return <button type="button" className="btn small" disabled={busy} onClick={click}>{busy ? 'Đang tải…' : children}</button>
}
