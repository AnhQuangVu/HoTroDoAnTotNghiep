import { Fragment, useRef, useState, useEffect } from 'react'
import { api, readXlsx } from './api.js'
import Due, { nextDays } from './due.jsx'
import { saveXlsx } from './exports.js'
import BusyButton from './busy.jsx'
import TopicDetail from './detail.jsx'
import { badge, date, text } from './labels.js'
import { FileField, FileLink } from './files.jsx'
import SimilarityResult, { LevelBadge } from './similarity.jsx'

function cell(v) {
  if (v === true) return <span className="badge green">Có</span>
  if (v === false) return <span className="badge slate">Không</span>
  if (v == null || v === '') return <span className="muted">—</span>
  if (typeof v === 'string' && /^(https?:\/\/|\/api\/files\/)/i.test(v)) return <FileLink url={v} />
  const b = badge(v)
  if (b) return <span className={'badge ' + b[1]}>{b[0]}</span>
  return date(String(v))
}

// Đổi mã (đề tài, hội đồng, người dùng) thành tên để bảng dễ đọc.
function named(state, header, field, v) {
  const person = (id) => state.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id
  if (field === 'ma_de_tai') return state.de_tai?.find((t) => t.ma_de_tai === v)?.ten_de_tai || v
  if (field === 'ma_hd') return state.hoi_dong?.find((h) => h.ma_hd === v)?.ten_hd || v
  if (field === 'ma_sv' || field === 'ma_gvhd' || field === 'ma_gvhd_de_xuat' || field === 'ma_gvhd_du_kien' || (field === 'ma_nd' && header !== 'Mã')) return person(v)
  return v
}

// chữ ngắn giữ một dòng (phòng, mã, ngày); chữ dài có bề rộng tối thiểu để không bị bẻ từng từ
const size = (v) => (typeof v !== 'string' ? undefined : v.length > 24 ? 'long' : 'short')

export function Table({ title, rows, cols, state, rowActions, search, empty }) {
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('')
  const all = rows || []
  const value = (r, f, h) => (typeof f === 'function' ? f(r) : named(state, h, f, r[f]))
  const statusKey = cols.map(([, f]) => f).find((f) => typeof f === 'string' && f.includes('trang_thai'))
  const statuses = statusKey ? [...new Set(all.map((r) => r[statusKey]).filter(Boolean))] : []
  const plain = (v) => (v === true ? 'Có' : v === false ? 'Không' : v == null ? '' : badge(v)?.[0] || date(String(v)))
  const exportRows = () => saveXlsx(title, [cols.map(([h]) => h), ...shown.map((r) => cols.map(([h, f]) => plain(value(r, f, h))))])
  const shown = all.filter((r) => !status || r[statusKey] === status).filter((r) => cols.some(([h, f]) => String(value(r, f, h) ?? '').toLowerCase().includes(query.toLowerCase())))
  return (
    <section className="card">
      <div className="card-head">
        <h2>{title} <span className="count">{all.length}</span></h2>
        <span className="tools">
        {statuses.length > 1 && (
          <select aria-label={'Lọc trạng thái ' + title} value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">Mọi trạng thái</option>
            {statuses.map((v) => <option key={v} value={v}>{plain(v)}</option>)}
          </select>
        )}
        {['ADMIN', 'BCN', 'GVU', 'TBM'].includes(state.activeRole) && shown.length > 0 && <BusyButton run={() => exportRows().catch((e) => alert(e.message))}>Xuất Excel</BusyButton>}
        {(search || all.length > 5) && <input type="search" placeholder="Tìm trong bảng…" aria-label={'Tìm trong ' + title} value={query} onChange={(e) => setQuery(e.target.value)} />}
        </span>
      </div>
      {shown.length === 0 ? (
        <div className="blank">{all.length ? 'Không có dòng nào khớp.' : empty || 'Chưa có dữ liệu.'}</div>
      ) : (
        <div className="scroll">
          <table className={'data' + (cols.length + (rowActions ? 1 : 0) >= 6 ? ' wide' : '')}>
            <thead><tr>{cols.map(([h]) => <th key={h}>{h}</th>)}{rowActions && <th>Thao tác</th>}</tr></thead>
            <tbody>
              {shown.map((r, i) => (
                <tr key={JSON.stringify(r) + i}>
                  {cols.map(([h, f]) => {
                    const v = value(r, f, h)
                    return <td key={h} data-label={h} className={size(v)}>{f === 'ty_le_trung_ai' && r[f] != null ? <LevelBadge percent={r[f]} />
                        : f === 'ten_de_tai' && r.ma_de_tai && r.trang_thai_de_tai ? <TopicDetail topic={r} state={state} /> : cell(v)}
                      {f === 'trang_thai_de_tai' && ['SV', 'GV'].includes(state.activeRole) && <> <Due days={nextDays(state, v)} /></>}</td>
                  })}
                  {rowActions && <td data-label="Thao tác" className="row-actions">{rowActions(r)}</td>}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

// Đổ các dòng của tệp Excel vào ô nhập, để người dùng xem lại trước khi gửi.
function ExcelImport({ header, sample, set }) {
  const [error, setError] = useState('')
  async function pick(e) {
    const file = e.target.files[0]
    e.target.value = ''
    if (!file) return
    setError('')
    try {
      const rows = await readXlsx(file)
      const body = rows[0]?.[0]?.trim().toLowerCase() === header[0].toLowerCase() ? rows.slice(1) : rows
      // dấu phẩy là dấu ngăn cột của ô nhập nên phải bỏ khỏi nội dung từng ô
      set(body.map((r) => r.map((x) => x.replace(/,/g, ' ')).join(', ')).join('\n'))
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <div className="excel">
      <label className="btn small">Chọn tệp Excel<input type="file" accept=".xlsx" onChange={pick} hidden /></label>
      <BusyButton run={() => saveXlsx('mau-danh-sach', [header, sample]).catch((e) => setError(e.message))}>Tải tệp mẫu</BusyButton>
      {error && <span role="alert" className="file-error">{error}</span>}
    </div>
  )
}

function DateField({ f, value, set }) {
  const toDisplay = (iso) => (/^\d{4}-\d{2}-\d{2}$/.test(iso || '') ? `${iso.slice(8, 10)}/${iso.slice(5, 7)}/${iso.slice(0, 4)}` : '')
  const [draft, setDraft] = useState(null)
  const picker = useRef(null)
  const shown = draft !== null ? draft : toDisplay(value)

  function onText(e) {
    const raw = e.target.value
    setDraft(raw)
    if (!raw.trim()) { set(''); return }
    const m = raw.trim().match(/^(\d{2})\/(\d{2})\/(\d{4})$/)
    if (m) {
      const iso = `${m[3]}-${m[2]}-${m[1]}`
      const d = new Date(iso + 'T00:00:00Z')
      if (!isNaN(d) && d.toISOString().slice(0, 10) === iso) { set(iso); setDraft(null) }
    }
  }

  return (
    <div className="date-field">
      <input type="text" placeholder="dd/mm/yyyy" value={shown} required={f.required}
        onChange={onText} onBlur={() => setDraft(null)} />
      <button type="button" className="btn date-btn" aria-label={`Chọn ${f.label}`}
        onClick={() => (picker.current?.showPicker ? picker.current.showPicker() : picker.current?.focus())}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <rect x="3" y="4" width="18" height="18" rx="2" /><line x1="16" y1="2" x2="16" y2="6" /><line x1="8" y1="2" x2="8" y2="6" /><line x1="3" y1="10" x2="21" y2="10" />
        </svg>
      </button>
      <input ref={picker} type="date" className="date-pick" tabIndex={-1} aria-hidden="true" value={value ?? ''} min={f.min}
        onChange={(e) => { setDraft(null); set(e.target.value) }} />
    </div>
  )
}

// Một trường nhập. options: [[giá trị, nhãn]]
function Field({ f, value, set, options, state }) {
  if (f.name.endsWith('_url')) return <FileField f={f} value={value} set={set} />
  if (f.type === 'date') return <label><span>{f.label}{f.required && <em> *</em>}</span><DateField f={f} value={value} set={set} /></label>
  if (f.type === 'multi') {
    const chosen = value || []
    const max = typeof f.max === 'function' ? f.max(state) : f.max
    return (
      <fieldset>
        <legend>{f.label}</legend>
        {options.length === 0 && <span className="muted">Không có lựa chọn.</span>}
        {options.map(([v, l]) => (
          <label key={v} className="check">
            <input type="checkbox" checked={chosen.includes(v)} disabled={max != null && !chosen.includes(v) && chosen.length >= max}
              onChange={(e) => set(e.target.checked ? [...chosen, v] : chosen.filter((x) => x !== v))} />{text(l)}
          </label>
        ))}
      </fieldset>
    )
  }
  const props = { value: value ?? '', onChange: (e) => set(e.target.value), required: f.required }
  let input
  if (f.type === 'select' || f.type === 'bool') {
    const list = f.type === 'bool' ? [['1', f.yes || 'Đồng ý'], ['0', f.no || 'Không đồng ý']] : options
    input = <select {...props}><option value="">-- Chọn --</option>{list.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
  } else if (f.type === 'textarea') input = <textarea rows="2" {...props} />
  else input = <input type={f.type || 'text'} step={f.type === 'number' ? 'any' : undefined} min={f.min} {...props} />
  return <label><span>{f.label}{f.required && <em> *</em>}</span>{input}</label>
}

// Nút thao tác mở hộp thoại nhập liệu: gửi đúng một API, hiện thông báo của máy chủ.
export function Action({ action, state, reload, notify, preset, label, autoOpen }) {
  const dialog = useRef(null)
  const confirmDialog = useRef(null)
  const [values, setValues] = useState({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [check, setCheck] = useState(null) // kết quả kiểm tra trùng và tên đã kiểm tra
  const all = typeof action.fields === 'function' ? action.fields(state, { ...values, ...preset }) : action.fields || []
  const fields = all.filter((f) => !preset || !(f.name in preset)) // trường đã biết từ dòng được bấm

  const current = action.initial?.(state, { ...values, ...preset }) || {}
  const warning = action.warn?.(state, { ...values, ...preset })

  function open() {
    setValues({})
    setError('')
    setCheck(null)
    dialog.current.showModal()
  }

  // mật khẩu được cấp: bật hộp thoại đổi mật khẩu ngay
  useEffect(() => { if (autoOpen) open() }, [autoOpen])

  const title = values.ten_de_tai?.trim() || ''
  const goal = values.muc_tieu?.trim() || ''
  const checked = title + '\n' + goal // kết quả chỉ còn đúng khi tên và mục tiêu chưa đổi

  async function checkTitle() {
    setError('')
    try {
      const { data } = await api('/topics/check-similarity', { ten_de_tai: title, muc_tieu: goal })
      setCheck({ checked, data })
    } catch (err) {
      setError(err.message)
    }
  }

  async function sendRequest() {
    setBusy(true)
    setError('')
    const v = { ...values, ...preset }
    fields.forEach((f) => { if (f.type === 'bool' && v[f.name]) v[f.name] = v[f.name] === '1' })
    try {
      const res = await api(action.path(v), action.body ? action.body(v, state) : v)
      confirmDialog.current?.close()
      dialog.current.close()
      notify(res.message + (res.data?.password ? ' Mật khẩu: ' + res.data.password : ''))
      reload()
    } catch (err) {
      confirmDialog.current?.close()
      setError(err.message)
    }
    setBusy(false)
  }

  async function submit(e) {
    e.preventDefault()
    if (action.check) return checkTitle() // chỉ xem kết quả, hộp thoại giữ nguyên
    const v = { ...values, ...preset }
    if (action.validate) {
      const msg = action.validate(v, state)
      if (msg) { setError(msg); return }
    }
    if (action.confirmSubmit) {
      setError('')
      confirmDialog.current.showModal()
      return
    }
    await sendRequest()
  }

  if (action.run) return <button className="btn" onClick={() => action.run(state)}>{action.title}</button>

  return (
    <>
      <button className={preset ? 'btn small' : 'btn'} onClick={open}>{label || action.title}</button>
      <dialog ref={dialog}>
        <form onSubmit={submit}>
          <h3>{action.title}</h3>
          <div className="fields">
            {fields.map((f) => (
              <Fragment key={f.name}>
                <Field f={f} state={state} value={values[f.name] ?? current[f.name] ?? undefined} options={f.options?.(state, { ...values, ...preset }) || []}
                  set={(x) => setValues((old) => { const next = { ...old, [f.name]: x }; return action.onChange ? action.onChange(f.name, x, next) : next })} />
                {f.excel && <ExcelImport {...f.excel} set={(x) => setValues((old) => ({ ...old, [f.name]: x }))} />}
                {f.name === 'ten_de_tai' && !action.check && (
                  <button type="button" className="btn small" disabled={!title} onClick={checkTitle}>Kiểm tra trùng</button>
                )}
                {f.name === 'ten_de_tai' && check?.checked === checked && <SimilarityResult result={check.data} />}
              </Fragment>
            ))}
            {fields.length === 0 && <p>Xác nhận “{label || action.title}”?</p>}
            {action.confirm && <p className="danger">{action.confirm}</p>}
            {warning && <p role="status" className="warning">{warning}</p>}
          </div>
          {error && <p role="alert" className="alert">{error}</p>}
          <div className="dialog-foot">
            <button type="button" className="btn ghost" onClick={() => dialog.current.close()}>{action.check ? 'Đóng' : 'Hủy'}</button>
            <button className="btn primary" disabled={busy}>{busy ? 'Đang gửi…' : action.check ? 'Kiểm tra' : 'Thực hiện'}</button>
          </div>
        </form>
      </dialog>
      {action.confirmSubmit && (
        <dialog ref={confirmDialog}>
          <div className="assistant">
            <h3>Xác nhận thao tác</h3>
            <p>{typeof action.confirmSubmit === 'function' ? action.confirmSubmit({ ...values, ...preset }, state) : action.confirmSubmit}</p>
            <div className="dialog-foot">
              <button type="button" className="btn ghost" disabled={busy} onClick={() => confirmDialog.current.close()}>Quay lại</button>
              <button type="button" className="btn primary" disabled={busy} onClick={sendRequest}>{busy ? 'Đang gửi…' : 'Xác nhận'}</button>
            </div>
          </div>
        </dialog>
      )}
    </>
  )
}
