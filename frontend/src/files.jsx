// Đường dẫn tài liệu: tệp trên máy chủ thì tải về, liên kết ngoài thì mở tab mới.
import BusyButton from './busy.jsx'
import { useEffect, useRef, useState } from 'react'
import { blobUrl, download, upload } from './api.js'

// Đóng hộp thoại thì giải phóng địa chỉ tạm.
function Preview({ url, onError }) {
  const dialog = useRef(null)
  const [src, setSrc] = useState('')
  async function open() {
    try {
      setSrc(await blobUrl(url))
      dialog.current.showModal()
    } catch (e) {
      onError(e.message)
    }
  }
  return (
    <>
      <BusyButton run={open}>Xem</BusyButton>
      <dialog ref={dialog} className="preview" onClose={() => { URL.revokeObjectURL(src); setSrc('') }}>
        {src && <iframe title="Xem tài liệu" src={src} />}
        <div className="dialog-foot"><button type="button" className="btn ghost" onClick={() => dialog.current.close()}>Đóng</button></div>
      </dialog>
    </>
  )
}

export function FileLink({ url }) {
  const [error, setError] = useState('')
  if (url.startsWith('/api/files/')) {
    return (
      <>
        {/\.pdf$/i.test(url) && <Preview url={url} onError={setError} />}
        <BusyButton run={() => { setError(''); return download(url).catch((e) => setError(e.message)) }}>Tải tệp</BusyButton>
        {error && <span role="alert" className="file-error">{error}</span>}
      </>
    )
  }
  return /^https?:\/\//i.test(url) ? <a href={url} target="_blank" rel="noreferrer">Mở liên kết</a> : url
}

// Ô nộp tài liệu: chọn tệp để tải lên, hoặc kéo thả.
export function FileField({ f, value, set, state }) {
  const [status, setStatus] = useState('')
  const [ok, setOk] = useState(false)
  const [busy, setBusy] = useState(false)
  const [drag, setDrag] = useState(false)
  const holder = useRef(null)
  // địa chỉ tệp do mã đặt vào nên trình duyệt không tự xóa lỗi “chưa chọn tệp” cũ
  useEffect(() => { if (value) holder.current.setCustomValidity(''); else if (ok) { setOk(false); setStatus('') } }, [value])

  const cfg = state?.dot_do_an?.cau_hinh_trong_so_json || {}
  const maxPdf = cfg.max_pdf_mb ?? 50
  const maxZip = cfg.max_zip_mb ?? 200
  const isSource = f.name.includes('source')
  const hint = isSource
    ? `Chấp nhận .zip (tối đa ${maxZip} MB) hoặc kéo thả tệp vào đây.`
    : `Chấp nhận .pdf, .doc, .docx, .ppt, .pptx (tối đa ${maxPdf} MB), .zip (tối đa ${maxZip} MB) hoặc kéo thả tệp vào đây.`

  async function send(file, input) {
    if (!file || busy) return
    setBusy(true)
    setOk(false)
    setStatus('Đang tải lên…')
    try {
      const data = await upload(file, (p) => setStatus(`Đang tải lên… ${p}%`))
      set(data.url)
      const kb = data.size ? ` (${Math.max(1, Math.round(data.size / 1024))} KB)` : ''
      setOk(true)
      setStatus('Đã tải lên: ' + data.originalName + kb)
    } catch (err) {
      setOk(false)
      setStatus(err.message)
    }
    if (input) input.value = '' // để chọn lại đúng tệp này vẫn được nhận
    setBusy(false)
  }

  return (
    <div className={'file-field' + (drag ? ' drag' : '')} onDragOver={(e) => { e.preventDefault(); setDrag(true) }} onDragLeave={() => setDrag(false)}
      onDrop={(e) => { e.preventDefault(); setDrag(false); send(e.dataTransfer.files[0]) }}>
      <label><span>{f.label}{f.required && <em> *</em>}</span>
        <input type="file" accept={isSource ? '.zip' : '.pdf,.doc,.docx,.ppt,.pptx,.zip'} aria-label={'Chọn tệp: ' + f.label} disabled={busy} onChange={(e) => send(e.target.files[0], e.target)} />
      </label>
      <input ref={holder} type="text" className="sr-file" tabIndex={-1} value={value ?? ''} required={f.required}
        onInvalid={(e) => e.target.setCustomValidity(e.target.validity.valueMissing ? `Vui lòng chọn tệp cho mục “${f.label}”.` : '')}
        onInput={(e) => e.target.setCustomValidity('')}
        onChange={() => {}} />
      {status ? <small role="status" className={ok ? 'badge green' : 'file-error'}>{status}</small> : <small>{hint}</small>}
    </div>
  )
}
