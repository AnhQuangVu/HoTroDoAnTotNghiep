// Nút cho việc tốn thời gian (xuất, tải tệp): khóa lại và báo đang chạy để không bấm lặp. Có `icon` thì chỉ hiện hình, `label` là tên nút.
import { useState } from 'react'
import Icon from './icon.jsx'

export default function BusyButton({ run, children, icon, label }) {
  const [busy, setBusy] = useState(false)
  async function click(e) {
    setBusy(true)
    try { await run(e) } finally { setBusy(false) }
  }
  if (icon) return <button type="button" className={'btn small icon-btn' + (busy ? ' busy' : '')} disabled={busy} title={label} aria-label={busy ? 'Đang tải…' : label} onClick={click}><Icon name={busy ? 'hoan' : icon} /></button>
  return <button type="button" className="btn small" disabled={busy} onClick={click}>{busy ? 'Đang tải…' : children}</button>
}
