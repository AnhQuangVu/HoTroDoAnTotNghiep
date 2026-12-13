// Đường dẫn tài liệu: tệp trên máy chủ thì tải về, liên kết ngoài thì mở tab mới.
import BusyButton from './busy.jsx'
import { useState } from 'react'
import { download, upload } from './api.js'

export function FileLink({ url }) {
  const [error, setError] = useState('')
  if (url.startsWith('/api/files/')) {
    return (
      <>
        <BusyButton run={() => { setError(''); return download(url).catch((e) => setError(e.message)) }}>Tải tệp</BusyButton>
        {error && <span role="alert" className="file-error">{error}</span>}
      </>
    )
  }
  return /^https?:\/\//i.test(url) ? <a href={url} target="_blank" rel="noreferrer">Mở liên kết</a> : url
}

// Ô nộp tài liệu: chọn tệp để tải lên, hoặc dán liên kết.
export function FileField({ f, value, set }) {
  const [status, setStatus] = useState('')
  const [busy, setBusy] = useState(false)

  async function pick(e) {
    const file = e.target.files[0]
    if (!file) return
    setBusy(true)
    setStatus('Đang tải lên…')
    try {
      const data = await upload(file)
      set(data.url)
      setStatus('Đã tải lên: ' + data.originalName)
    } catch (err) {
      setStatus(err.message)
      e.target.value = ''
    }
    setBusy(false)
  }

  return (
    <div className="file-field">
      <label><span>{f.label}{f.required && <em> *</em>}</span>
        <input type="text" placeholder="Dán liên kết hoặc chọn tệp bên dưới" value={value ?? ''} required={f.required} onChange={(e) => set(e.target.value)} />
      </label>
      <input type="file" accept=".pdf,.doc,.docx,.pptx,.zip" aria-label={'Chọn tệp: ' + f.label} disabled={busy} onChange={pick} />
      {status && <small role="status">{status}</small>}
    </div>
  )
}
