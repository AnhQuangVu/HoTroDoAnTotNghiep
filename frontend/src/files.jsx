// Đường dẫn tài liệu: tệp trên máy chủ thì tải về, liên kết ngoài thì mở tab mới.
import BusyButton from './busy.jsx'
import Icon from './icon.jsx'
import { useEffect, useRef, useState } from 'react'
import { blobUrl, download, fileBlob, upload } from './api.js'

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
      <BusyButton icon="xem" label="Xem tệp" run={open} />
      <dialog ref={dialog} className="preview" onClose={() => { URL.revokeObjectURL(src); setSrc('') }}>
        {src && <iframe title="Xem tài liệu" src={src} />}
        <div className="dialog-foot"><button type="button" className="btn" onClick={() => dialog.current.close()}><Icon name="dong" />Đóng</button></div>
      </dialog>
    </>
  )
}

// Tệp Word do người khác nộp nên hiện trong khung không cho chạy mã. Thư viện đọc Word chỉ tải khi bấm Xem.
function WordPreview({ url, onError }) {
  const dialog = useRef(null)
  const [data, setData] = useState(null)
  const [status, setStatus] = useState('')
  async function open() {
    try {
      setData(await fileBlob(url))
      setStatus('Đang mở tài liệu…')
      dialog.current.showModal()
    } catch (e) {
      onError(e.message)
    }
  }
  async function render(e) {
    const doc = e.target.contentDocument
    try {
      const { renderAsync } = await import('docx-preview')
      await renderAsync(data, doc.body, doc.head, { renderAltChunks: false })
      // trang giấy rộng hơn khung xem (điện thoại, trang ngang) thì thu nhỏ cho vừa
      const pages = [...doc.querySelectorAll('section')].map((x) => [x, x.offsetWidth])
      const room = doc.documentElement.clientWidth
      pages.forEach(([x, width]) => { x.style.zoom = Math.min(1, room / (width + 60)) })
      // chỉ cho nhảy trong tài liệu (mục lục), không mở trang ngoài ngay trong khung xem
      doc.addEventListener('click', (ev) => {
        const link = ev.target.closest('a')
        if (!link) return
        ev.preventDefault()
        const to = link.getAttribute('href') || ''
        if (to.startsWith('#')) doc.getElementById(decodeURIComponent(to.slice(1)))?.scrollIntoView()
      })
      setStatus('Ngắt trang và hình vẽ có thể khác bản gốc. Cần xem chính xác thì tải tệp về.')
    } catch {
      setStatus('Không mở được tài liệu này trên web. Vui lòng tải tệp về để xem.')
    }
  }
  return (
    <>
      <BusyButton icon="xem" label="Xem tệp" run={open} />
      <dialog ref={dialog} className="preview" onClose={() => setData(null)}>
        {data && <p role="status" className="muted">{status}</p>}
        {data && <iframe title="Xem tài liệu" sandbox="allow-same-origin" srcDoc="<!doctype html><body style='margin:0'></body>" onLoad={render} />}
        <div className="dialog-foot"><button type="button" className="btn" onClick={() => dialog.current.close()}><Icon name="dong" />Đóng</button></div>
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
        {/\.docx$/i.test(url) && <WordPreview url={url} onError={setError} />}
        <BusyButton icon="tai" label="Tải tệp" run={() => { setError(''); return download(url).catch((e) => setError(e.message)) }} />
        {error && <span role="alert" className="file-error">{error}</span>}
      </>
    )
  }
  return /^https?:\/\//i.test(url) ? <a href={url} target="_blank" rel="noreferrer" className="btn small icon-btn" title="Mở liên kết" aria-label="Mở liên kết"><Icon name="mo" /></a> : url
}

// Ô nộp tài liệu: chọn tệp để tải lên, hoặc kéo thả.
export function FileField({ f, value, set, state }) {
  const [status, setStatus] = useState('')
  const [ok, setOk] = useState(false)
  const [busy, setBusy] = useState(false)
  const [drag, setDrag] = useState(false)
  const holder = useRef(null)
  const saved = useRef(value).current // tệp đã có trên hệ thống, dùng lại nếu không chọn tệp khác
  // địa chỉ tệp do mã đặt vào nên trình duyệt không tự xóa lỗi “chưa chọn tệp” cũ
  useEffect(() => { if (value) holder.current.setCustomValidity(''); else if (ok) { setOk(false); setStatus('') } }, [value])

  const cfg = state?.dot_do_an?.cau_hinh_trong_so_json || {}
  const maxPdf = cfg.max_pdf_mb ?? 50
  const maxZip = cfg.max_zip_mb ?? 200
  const isSource = f.name.includes('source')
  // sau bảo vệ chỉ nhận PDF; trước đó nhận cả Word, slide nhận cả PowerPoint
  const exts = isSource ? ['.zip'] : f.name.includes('luu_chieu') ? ['.pdf'] : f.name.includes('slide') ? ['.pdf', '.ppt', '.pptx'] : ['.pdf', '.doc', '.docx']
  const hint = isSource
    ? `Chấp nhận .zip (tối đa ${maxZip} MB) hoặc kéo thả tệp vào đây.`
    : `Chấp nhận ${exts.join(', ')} (tối đa ${maxPdf} MB) hoặc kéo thả tệp vào đây.`

  async function send(file, input) {
    if (!file || busy) return
    if (!exts.some((x) => file.name.toLowerCase().endsWith(x))) {
      setOk(false)
      setStatus(`Tệp không đúng định dạng. Mục này chỉ nhận ${exts.join(', ')}.`)
      set('')
      if (input) input.value = ''
      return
    }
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
        <input type="file" accept={exts.join(',')} aria-label={'Chọn tệp: ' + f.label} disabled={busy} onChange={(e) => send(e.target.files[0], e.target)} />
      </label>
      <input ref={holder} type="text" className="sr-file" tabIndex={-1} value={value ?? ''} required={f.required}
        onInvalid={(e) => e.target.setCustomValidity(e.target.validity.valueMissing ? `Vui lòng chọn tệp cho mục “${f.label}”.` : '')}
        onInput={(e) => e.target.setCustomValidity('')}
        onChange={() => {}} />
      {saved && value === saved && <small className="file-saved"><span className="badge green">Dùng tệp đã có</span> {f.savedNote || 'Chọn tệp khác nếu muốn thay.'} <span className="buttons"><FileLink url={saved} /></span></small>}
      {status ? <small role="status" className={ok ? 'badge green' : busy ? '' : 'file-error'}>{status}</small> : !(saved && value === saved) && <small>{hint}</small>}
    </div>
  )
}
