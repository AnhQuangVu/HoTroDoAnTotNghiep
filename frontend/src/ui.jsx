import { Fragment, useRef, useState, useEffect } from 'react'
import { api, readXlsx } from './api.js'
import Due from './due.jsx'
import { saveXlsx } from './exports.js'
import BusyButton from './busy.jsx'
import TopicDetail from './detail.jsx'
import { badge, date, text } from './labels.js'
import { FileField, FileLink } from './files.jsx'
import { nextDays, oldCohort, waitingFor } from './rows.js'
import SimilarityResult, { LevelBadge } from './similarity.jsx'

// cột ghi một bước sẽ làm sau: chưa có thì là “Chưa”, không phải “Không” (dễ đọc thành bị từ chối)
const STEPS = new Set(['xac_nhan_gvhd', 'xac_nhan_thu_ky_hd', 'giao_vu_nhan_luu_chieu', 'bcn_ky_duyet', 'da_khoa_so_hoc_phan', 'ky_chu_tich',
  'giao_vu_doi_chieu_ban_cung', 'gvhd_xac_nhan_gate', 'du_dieu_kien_ho_so'])
const yesNo = (v, f) => (v ? 'Có' : STEPS.has(f) ? 'Chưa' : 'Không')
// tìm không phân biệt dấu và hoa thường
const fold = (x) => String(x ?? '').normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase()

function cell(v, f) {
  if (typeof v === 'boolean') return <span className={'badge ' + (v ? 'green' : 'slate')}>{yesNo(v, f)}</span>
  if (v == null || v === '') return <span className="muted">—</span>
  if (typeof v === 'string' && /^(https?:\/\/|\/api\/files\/)/i.test(v)) return <FileLink url={v} />
  const b = badge(v)
  if (b) return <span className={'badge ' + b[1]}>{b[0]}</span>
  return date(String(text(v)))
}

// Đổi mã (đề tài, hội đồng, người dùng) thành tên để bảng dễ đọc.
function named(state, header, field, v) {
  const person = (id) => state.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id
  if (field === 'ma_de_tai') return state.de_tai?.find((t) => t.ma_de_tai === v)?.ten_de_tai || v
  if (field === 'ma_hd') return state.hoi_dong?.find((h) => h.ma_hd === v)?.ten_hd || v
  if (field === 'ma_sv' || field === 'ma_gvhd' || field === 'ma_gvhd_de_xuat' || field === 'ma_gvhd_du_kien' || field === 'ma_gvpb' || field === 'ma_gvpb_de_xuat' || (field === 'ma_nd' && header !== 'Mã')) return person(v)
  return v
}

// chữ ngắn giữ một dòng (phòng, mã, ngày); chữ dài có bề rộng tối thiểu để không bị bẻ từng từ
const size = (v) => (typeof v !== 'string' ? undefined : v.length > 24 ? 'long' : 'short')

const PAGE_SIZE = 15

export function Table({ title, rows, cols, state, rowActions, search, empty, focus }) {
  const card = useRef(null)
  const [query, setQuery] = useState('')
  const [picked, setStatus] = useState(focus?.status || '')
  const all = rows || []
  const value = (r, f, h) => (typeof f === 'function' ? f(r) : named(state, h, f, r[f]))
  const statusKey = cols.map(([, f]) => f).find((f) => typeof f === 'string' && f.includes('trang_thai'))
  const statuses = statusKey ? [...new Set(all.map((r) => r[statusKey]).filter(Boolean))] : []
  const status = statuses.includes(picked) ? picked : '' // làm xong hết dòng của trạng thái đang lọc thì bỏ lọc
  const [page, setPage] = useState(() => (focus ? Math.max(0, Math.floor(all.filter((r) => !status || r[statusKey] === status).findIndex(focus.match) / PAGE_SIZE)) : 0))
  useEffect(() => { card.current.querySelector('tr.focus')?.scrollIntoView({ block: 'center' }) }, []) // mở từ “Việc cần làm”
  const plain = (v, f) => (typeof v === 'boolean' ? yesNo(v, f) : v == null ? '' : badge(v)?.[0] || date(String(text(v))))
  const exportRows = () => saveXlsx(title, [cols.map(([h]) => h), ...shown.map((r) => cols.map(([h, f]) => plain(value(r, f, h), f)))], title)
  const shown = all.filter((r) => !status || r[statusKey] === status).filter((r) => cols.some(([h, f]) => fold(plain(value(r, f, h), f)).includes(fold(query.trim()))))
  const totalPages = Math.max(1, Math.ceil(shown.length / PAGE_SIZE))
  const safePage = Math.min(page, totalPages - 1)
  const acting = !!rowActions && all.some((r) => rowActions(r)) // không dòng nào có việc thì bỏ hẳn cột Thao tác
  const paged = shown.length > PAGE_SIZE ? shown.slice(safePage * PAGE_SIZE, (safePage + 1) * PAGE_SIZE) : shown
  // bảng chưa có gì và không có hướng dẫn: chỉ chiếm một dòng
  if (!all.length && !empty) return <section className="card none" ref={card}><div className="card-head"><h2>{title}</h2><span className="muted">Chưa có dữ liệu</span></div></section>
  return (
    <section className="card" ref={card}>
      <div className="card-head">
        <h2>{title} <span className="count">{all.length}</span></h2>
        <span className="tools">
        {statuses.length > 1 && (
          <select aria-label={'Lọc trạng thái ' + title} value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }}>
            <option value="">Mọi trạng thái</option>
            {statuses.map((v) => <option key={v} value={v}>{plain(v)}</option>)}
          </select>
        )}
        {['ADMIN', 'BCN', 'GVU', 'TBM'].includes(state.activeRole) && shown.length > 0 && <BusyButton run={() => exportRows().catch((e) => alert(e.message))}>Xuất Excel</BusyButton>}
        {(search || all.length > 5) && <input type="search" placeholder="Tìm trong bảng…" aria-label={'Tìm trong ' + title} value={query} onChange={(e) => { setQuery(e.target.value); setPage(0) }} />}
        </span>
      </div>
      {shown.length === 0 ? (
        <div className="blank">{all.length ? 'Không có dòng nào khớp.' : empty}</div>
      ) : (
        <>
        <div className="scroll">
          <table className={'data' + (cols.length + (acting ? 1 : 0) >= 6 ? ' wide' : '')}>
            <thead><tr>{cols.map(([h]) => <th key={h}>{h}</th>)}{acting && <th className="row-actions">Thao tác</th>}</tr></thead>
            <tbody>
              {paged.map((r, i) => (
                <tr key={JSON.stringify(r) + i} className={focus?.match(r) ? 'focus' : undefined}>
                  {cols.map(([h, f]) => {
                    const v = value(r, f, h)
                    return <td key={h} data-label={h} className={size(v)}>{f === 'ty_le_trung_ai' && r[f] != null ? <LevelBadge percent={r[f]} state={state} />
                        : f === 'ten_de_tai' && r.ma_de_tai && r.trang_thai_de_tai ? <TopicDetail topic={r} state={state} /> : cell(v, f)}
                      {((f === 'ten_de_tai' && r.trang_thai_de_tai) || (f === 'ten_nhom' && r.thanh_vien)) && oldCohort(state, r) && <small className="muted"> Đợt trước ({oldCohort(state, r)})</small>}
                      {f === 'trang_thai_de_tai' && ['SV', 'GV'].includes(state.activeRole)
                        && !(state.activeRole === 'SV' && nextDays(state, r) < 0 && waitingFor(state, r)) && <> <Due days={nextDays(state, r)} /></>}</td>
                  })}
                  {acting && <td data-label="Thao tác" className="row-actions">{rowActions(r) || <span className="muted">—</span>}</td>}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {shown.length > PAGE_SIZE && (
          <div className="pager">
            <span className="muted">Hiển thị {safePage * PAGE_SIZE + 1}–{Math.min((safePage + 1) * PAGE_SIZE, shown.length)} / {shown.length} dòng</span>
            <div className="pager-btns">
              <button type="button" className="btn small" disabled={safePage === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>← Trước</button>
              <span className="pager-info">Trang {safePage + 1} / {totalPages}</span>
              <button type="button" className="btn small" disabled={safePage >= totalPages - 1} onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}>Sau →</button>
            </div>
          </div>
        )}
        </>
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

// Chọn tệp Excel và xem trước; gửi nguyên các dòng, máy chủ tự nhận cột theo tiêu đề.
function XlsxField({ f, value, set }) {
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  async function pick(e) {
    const file = e.target.files[0]
    e.target.value = ''
    if (!file) return
    setError('')
    try {
      set(await readXlsx(file))
      setName(file.name)
    } catch (err) {
      setError(err.message)
    }
  }
  return (
    <div className="span-full xlsx-field">
      <span>{f.label}{f.required && <em> *</em>}</span>
      <div className="excel">
        <label className="btn small">Chọn tệp Excel<input type="file" accept=".xlsx" onChange={pick} hidden /></label>
        {value && <span>{name}: {value.length - 1} dòng</span>}
        {error && <span role="alert" className="file-error">{error}</span>}
      </div>
      {value && (
        <div className="xlsx-preview">
          <table>
            <thead><tr>{value[0]?.map((h, i) => <th key={i}>{h}</th>)}</tr></thead>
            <tbody>{value.slice(1, 6).map((r, i) => <tr key={i}>{r.map((x, j) => <td key={j}>{x}</td>)}</tr>)}</tbody>
          </table>
        </div>
      )}
    </div>
  )
}

// Ngày kiểu Việt Nam kèm giờ 24, không phụ thuộc ngôn ngữ trình duyệt. Giá trị: yyyy-mm-ddThh:mm
function DateTimeField({ f, value, set }) {
  const [parts, setParts] = useState(() => (value || '').split('T'))
  const [day = '', time = ''] = parts
  const change = (d, t) => { setParts([d, t]); set(d && /^([01]?\d|2[0-3]):[0-5]\d$/.test(t) ? `${d}T${t.padStart(5, '0')}` : '') }
  return (
    <div className="date-time">
      <DateField f={{ ...f, label: f.label }} value={day} set={(d) => change(d, time)} />
      <input type="text" className="time" placeholder="hh:mm" aria-label={`${f.label}: giờ`} value={time} required={f.required} pattern="([01]?[0-9]|2[0-3]):[0-5][0-9]"
        onInvalid={(e) => e.target.setCustomValidity('Vui lòng nhập giờ dạng giờ:phút, ví dụ 08:00 hoặc 13:30.')}
        onChange={(e) => { e.target.setCustomValidity(''); change(day, e.target.value.trim()) }} />
    </div>
  )
}

function DateField({ f, value, set }) {
  const toDisplay = (iso) => (/^\d{4}-\d{2}-\d{2}$/.test(iso || '') ? `${iso.slice(8, 10)}/${iso.slice(5, 7)}/${iso.slice(0, 4)}` : '')
  const [draft, setDraft] = useState(null)
  const picker = useRef(null)
  const shown = draft !== null ? draft : toDisplay(value)
  const input = useRef(null)
  // chữ gõ vào chưa thành ngày thật thì báo, không lặng lẽ trả về ngày cũ
  useEffect(() => { input.current.setCustomValidity(draft?.trim() ? `“${f.label}” chưa đúng ngày. Hãy nhập dạng ngày/tháng/năm, ví dụ 05/09/2026.` : '') })

  function onText(e) {
    const raw = e.target.value
    setDraft(raw)
    if (!raw.trim()) { set(''); return }
    const m = raw.trim().match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$/)
    if (m) {
      const iso = `${m[3]}-${m[2].padStart(2, '0')}-${m[1].padStart(2, '0')}`
      const d = new Date(iso + 'T00:00:00Z')
      if (!isNaN(d) && d.toISOString().slice(0, 10) === iso) { set(iso); setDraft(null) }
    }
  }

  return (
    <div className="date-field">
      <input ref={input} type="text" placeholder="dd/mm/yyyy" value={shown} required={f.required}
        onInvalid={(e) => { if (e.target.validity.valueMissing) e.target.setCustomValidity(`Vui lòng chọn ngày cho mục “${f.label}”.`) }}
        onChange={onText} />
      {draft?.trim() && draft.trim().length >= 8 && <small className="file-error">Chưa đúng ngày</small>}
      <button type="button" className="btn date-btn" aria-label={`Chọn ${f.label}`}
        onClick={() => (picker.current?.showPicker ? picker.current.showPicker() : picker.current?.focus())}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <rect x="3" y="4" width="18" height="18" /><line x1="16" y1="2" x2="16" y2="6" /><line x1="8" y1="2" x2="8" y2="6" /><line x1="3" y1="10" x2="21" y2="10" />
        </svg>
      </button>
      <input ref={picker} type="date" className="date-pick" tabIndex={-1} aria-hidden="true" value={value ?? ''} min={f.min}
        onChange={(e) => { setDraft(null); set(e.target.value) }} />
    </div>
  )
}

// Ô số dạng chữ: ô type="number" của Chrome tiếng Anh bỏ mất dấu phẩy, gõ 1,0 thành 10.
function NumberInput({ f, value, set }) {
  const input = useRef(null)
  const x = String(value ?? '')
  useEffect(() => {
    const ok = x === '' || (/^\d+(\.\d+)?$/.test(x) && Number(x) >= (f.min ?? 0) && Number(x) <= (f.max ?? Infinity) && !(f.decimals && (x.split('.')[1] || '').length > f.decimals))
    input.current.setCustomValidity(ok ? '' : `“${f.label}” phải là số${f.max != null ? ` từ ${f.min ?? 0} đến ${f.max}` : ' không âm'}${f.decimals ? `, lẻ tối đa ${f.decimals} chữ số thập phân` : ''}.`)
  })
  return <input ref={input} type="text" inputMode="decimal" autoComplete="off" aria-label={f.cell && f.label} value={x} required={f.required}
    onInvalid={(e) => { if (e.target.validity.valueMissing) e.target.setCustomValidity(`Vui lòng nhập “${f.label}”.`) }}
    onChange={(e) => { const n = e.target.value.trim().replace(',', '.'); if (/^\d*\.?\d*$/.test(n)) set(n) }} />
}

// Các ô điểm có `cell` xếp thành một bảng: sinh viên theo dòng, thành viên hội đồng theo cột.
function ScoreTable({ cells, valueOf, set }) {
  const uniq = (key) => [...new Map(cells.map((f) => [f.cell[key], f.cell])).values()]
  const cols = uniq('col')
  return (
    <div className="span-full score-table">
      <span>Điểm của từng thành viên hội đồng (0–10)<em> *</em></span>
      <div className="scroll">
        <table>
          <thead><tr><th>Sinh viên</th>{cols.map((c) => <th key={c.col}>{c.seat}<b>{c.colName}</b><small className={c.note === 'đã chấm' ? 'done' : 'wait'}>{c.note}</small></th>)}</tr></thead>
          <tbody>{uniq('row').map((r) => (
            <tr key={r.row}>
              <th scope="row">{r.rowName}</th>
              {cols.map((c) => {
                const f = cells.find((x) => x.cell.row === r.row && x.cell.col === c.col)
                return <td key={c.col}><NumberInput f={f} value={valueOf(f)} set={(x) => set(f, x)} /></td>
              })}
            </tr>
          ))}</tbody>
        </table>
      </div>
    </div>
  )
}

// Mật khẩu vừa cấp: chỉ hiện một lần nên giữ lại tới khi người dùng bấm Đóng.
function NewAccounts({ list }) {
  const cols = [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Email', 'email'], ['Mật khẩu tạm', 'password']].filter(([, k]) => list.some((a) => a[k]))
  return (
    <>
      <p className="warning">Mật khẩu chỉ hiện một lần. Hãy chép hoặc tải về trước khi đóng.</p>
      <div className="xlsx-preview">
        <table>
          <thead><tr>{cols.map(([h]) => <th key={h}>{h}</th>)}</tr></thead>
          <tbody>{list.map((a) => <tr key={a.ma_nd}>{cols.map(([h, k]) => <td key={h}>{a[k]}</td>)}</tr>)}</tbody>
        </table>
      </div>
      <BusyButton run={() => saveXlsx('tai-khoan-moi', [cols.map(([h]) => h), ...list.map((a) => cols.map(([, k]) => a[k]))]).catch((e) => alert(e.message))}>Tải danh sách (Excel)</BusyButton>
    </>
  )
}

// Một trường nhập. options: [[giá trị, nhãn]]
function Field({ f, value, set, options, state }) {
  const [showPw, setShowPw] = useState(false)
  if (f.type === 'xlsx') return <XlsxField f={f} value={value} set={set} />
  if (f.name.endsWith('_url')) return <FileField f={f} value={value} set={set} state={state} />
  if (f.type === 'datetime-local') return <label><span>{f.label}{f.required && <em> *</em>}</span><DateTimeField f={f} value={value} set={set} /></label>
  if (f.type === 'date') return <label><span>{f.label}{f.required && <em> *</em>}</span><DateField f={f} value={value} set={set} /></label>
  if (f.type === 'multi') {
    const chosen = value || []
    const max = typeof f.max === 'function' ? f.max(state) : f.max
    return (
      <fieldset className="span-full">
        <legend>{f.label}{f.required && <em> *</em>}</legend>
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
  const onInvalid = (e) => {
    const val = e.target.validity
    if (val.valueMissing) e.target.setCustomValidity(`Vui lòng nhập hoặc chọn “${f.label}”.`)
    else if (val.typeMismatch && f.type === 'email') e.target.setCustomValidity('Vui lòng nhập đúng định dạng email (ví dụ ten@fit.edu.vn).')
    else e.target.setCustomValidity('')
  }
  const props = { value: value ?? '', onChange: (e) => set(e.target.value), onInvalid, onInput: (e) => e.target.setCustomValidity(''), required: f.required }
  let input
  if (f.type === 'select' || f.type === 'bool') {
    const list = f.type === 'bool' ? [['1', f.yes || 'Đồng ý'], ['0', f.no || 'Không đồng ý']] : options
    input = <select {...props}><option value="">-- Chọn --</option>{list.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
  } else if (f.type === 'textarea') input = <textarea rows="2" {...props} />
  else if (f.type === 'password') {
    input = (
      <div className="pw-field">
        <input type={showPw ? 'text' : 'password'} {...props} />
        <button type="button" className="btn small" onClick={() => setShowPw((s) => !s)}>{showPw ? 'Ẩn' : 'Hiện'}</button>
      </div>
    )
  } else if (f.type === 'number') input = <NumberInput f={f} value={value} set={set} />
  else input = <input type={f.type || 'text'} {...props} />
  return <label className={f.type === 'textarea' ? 'span-full' : undefined}><span>{f.label}{f.required && <em> *</em>}</span>{input}</label>
}

// Nút thao tác mở hộp thoại nhập liệu: gửi đúng một API, hiện thông báo của máy chủ.
export function Action({ action, state, reload, notify, preset, label, autoOpen, primary, about }) {
  const dialog = useRef(null)
  const confirmDialog = useRef(null)
  const discardDialog = useRef(null)
  const [values, setValues] = useState({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState(null) // các dòng máy chủ báo lỗi hoặc cần xem lại
  const [check, setCheck] = useState(null) // kết quả kiểm tra trùng và tên đã kiểm tra
  const all = typeof action.fields === 'function' ? action.fields(state, { ...values, ...preset }) : action.fields || []
  const fields = all.filter((f) => !preset || !(f.name in preset)) // trường đã biết từ dòng được bấm

  const current = action.initial?.(state, { ...values, ...preset }) || {}
  const warning = action.warn?.(state, { ...values, ...preset })
  const reading = action.read?.(state, { ...values, ...preset }) // nội dung cần đọc trước khi quyết định

  // đã nhập gì mà chưa gửi
  const dirty = !result && !action.check && Object.entries(values).some(([k, x]) => String(x ?? '') !== String(current[k] ?? ''))
  const [opened, setOpened] = useState(false)
  const live = useRef(null)
  live.current = { dirty, locked: busy || !!result?.accounts, close }

  // Mở thì thêm một mục vào lịch sử: Back chỉ đóng hộp thoại, đang nhập dở thì hỏi lại. F5 cũng được hỏi.
  useEffect(() => {
    if (!opened) return
    const back = () => {
      if (!dialog.current?.open) return
      confirmDialog.current?.close()
      if (!live.current.dirty && !live.current.locked) return dialog.current.close()
      history.pushState({ dialog: true }, '')
      if (!discardDialog.current.open) live.current.close()
    }
    const unload = (e) => { if (live.current.dirty) e.preventDefault() }
    window.addEventListener('popstate', back)
    window.addEventListener('beforeunload', unload)
    return () => { window.removeEventListener('popstate', back); window.removeEventListener('beforeunload', unload) }
  }, [opened])

  function closed(e) {
    if (e.target !== dialog.current) return
    if (result?.accounts) return dialog.current.showModal() // Chrome vẫn đóng khi bấm Esc lần hai
    setOpened(false)
    if (result) reload() // đã ghi dữ liệu: người dùng đọc xong kết quả mới tải lại
    if (history.state?.dialog) history.back() // đóng bằng nút hoặc Esc: bỏ mục đã thêm
  }

  function open() {
    history.pushState({ dialog: true }, '')
    setOpened(true)
    setValues({})
    setError('')
    setCheck(null)
    setResult(null)
    dialog.current.showModal()
  }

  // đã nhập gì thì hỏi lại trước khi đóng, để lỡ bấm Esc hoặc Hủy không mất dữ liệu
  function close() {
    if (busy) return // đang gửi, không hủy được nữa
    if (result?.accounts) return // mật khẩu chỉ hiện một lần: phải bấm Đóng
    if (dirty) { discardDialog.current.showModal(); discardDialog.current.querySelector('.primary').focus() } // Enter là nhập tiếp
    else dialog.current.close()
  }

  // mật khẩu được cấp: bật hộp thoại đổi mật khẩu ngay
  useEffect(() => { if (autoOpen) open() }, [autoOpen])

  const title = (values.ten_de_tai ?? current.ten_de_tai)?.trim() || ''
  const goal = (values.muc_tieu ?? current.muc_tieu)?.trim() || ''
  const checked = title + '\n' + goal // kết quả chỉ còn đúng khi tên và mục tiêu chưa đổi

  async function checkTitle() {
    setError('')
    try {
      const { data } = await api('/topics/check-similarity', { ten_de_tai: title, muc_tieu: goal, ma_de_tai: preset?.id })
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
      const res = action.send ? await action.send(v, state) : await api(action.path(v), action.body ? action.body(v, state) : v)
      confirmDialog.current?.close()
      const accounts = res.data?.accounts?.length ? res.data.accounts : res.data?.password ? [{ ma_nd: v.id, password: res.data.password }] : null
      if (accounts || res.data?.errors?.length || res.data?.warnings?.length) {
        setResult({ message: res.message, errors: res.data.errors || [], warnings: res.data.warnings || [], accounts })
        setBusy(false)
        return
      }
      dialog.current.close()
      notify(res.message)
      reload()
    } catch (err) {
      confirmDialog.current?.close()
      setError(err.message)
    }
    setBusy(false)
  }

  async function submit(e) {
    e.preventDefault()
    if (result) { setResult(null); dialog.current.close(); reload(); return }
    if (action.check) return checkTitle() // chỉ xem kết quả, hộp thoại giữ nguyên
    const v = { ...values, ...preset }
    for (const f of fields) {
      if (f.type === 'xlsx' && f.required && !v[f.name]) { setError(`Vui lòng chọn tệp cho “${f.label}”.`); return }
      if (f.type === 'multi' && f.required) {
        const chosen = v[f.name] ?? current[f.name] ?? []
        if (!chosen.length) { setError(`Vui lòng chọn ít nhất một mục cho “${f.label}”.`); return }
      }
    }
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

  const hasRequired = fields.some((f) => f.required)
  const cells = fields.filter((f) => f.cell)

  return (
    <>
      <button className={(preset ? 'btn small' : 'btn') + (primary ? ' primary' : '')} onClick={open}>{label || action.title}</button>
      <dialog ref={dialog} onClose={closed} aria-label={action.title}
        onCancel={(e) => { if (e.target === dialog.current) { e.preventDefault(); close() } }}
        onKeyDown={(e) => { if (e.key === 'Escape' && e.target.closest('dialog') === dialog.current) { e.preventDefault(); close() } }}>
        <form onSubmit={submit}>
          <h3>{action.title}</h3>
          {about && <p className="about">{about}</p>}
          {!result && reading && (
            <div className="reading">
              {reading.lines.map(([k, x]) => <p key={k}><b>{k}:</b> {x || '—'}</p>)}
              {reading.file
                ? <div className="file"><b>{reading.file[0]}</b><span className="buttons"><FileLink url={reading.file[1]} /></span></div>
                : reading.empty && <p>{reading.empty}</p>}
            </div>
          )}
          {result && (
            <div className="import-result" role="status">
              <p>{result.message}</p>
              {result.accounts && <NewAccounts list={result.accounts} />}
              {result.errors.length > 0 && <><b>Chưa thực hiện được</b><ul>{result.errors.map((x) => <li key={x}>{x}</li>)}</ul></>}
              {result.warnings.length > 0 && <><b>Cần xem lại</b><ul>{result.warnings.map((x) => <li key={x}>{x}</li>)}</ul></>}
            </div>
          )}
          {!result && hasRequired && <small className="req-note">Các trường có dấu <em>*</em> là bắt buộc.</small>}
          {!result && <div className={'fields' + (action.grid ? ' grid-2' : '')}>
            {fields.map((f) => (f.cell ? f === cells[0] && (
              <ScoreTable key="diem" cells={cells} valueOf={(x) => values[x.name] ?? current[x.name]} set={(x, n) => setValues((old) => ({ ...old, [x.name]: n }))} />
            ) : (
              <Fragment key={f.name}>
                <Field f={f} state={state} value={values[f.name] ?? current[f.name] ?? undefined} options={f.options?.(state, { ...values, ...preset }) || []}
                  set={(x) => setValues((old) => { const next = { ...old, [f.name]: x }; return action.onChange ? action.onChange(f.name, x, next, state, old) : next })} />
                {f.excel && <ExcelImport {...f.excel} set={(x) => setValues((old) => ({ ...old, [f.name]: x }))} />}
                {f.name === 'ten_de_tai' && !action.check && (
                  <button type="button" className="btn small" disabled={!title} onClick={checkTitle}>Kiểm tra trùng</button>
                )}
                {f.name === 'ten_de_tai' && check?.checked === checked && <SimilarityResult result={check.data} state={state} />}
              </Fragment>
            )))}
            {fields.length === 0 && !reading && <p>Xác nhận “{label || action.title}”?</p>}
            {action.confirm && <p className="danger span-full">{action.confirm}</p>}
          </div>}
          {!result && warning && <p role="status" className="warning">{warning}</p>}
          {error && <p role="alert" className="alert">{error}</p>}
          <div className="dialog-foot">
            {!result && <button type="button" className="btn ghost" disabled={busy} onClick={close}>{action.check ? 'Đóng' : 'Hủy'}</button>}
            <button className="btn primary" disabled={busy}>{busy ? 'Đang gửi…' : result ? 'Đóng' : action.check ? 'Kiểm tra' : ((typeof action.submitLabel === 'function' ? action.submitLabel(state, { ...values, ...preset }) : action.submitLabel) || 'Thực hiện')}</button>
          </div>
        </form>
      </dialog>
      <dialog ref={discardDialog}>
        <div className="assistant">
          <h3>Bỏ nội dung đang nhập?</h3>
          <p>Nội dung bạn vừa nhập chưa được gửi. Nếu đóng, bạn sẽ phải nhập lại từ đầu.</p>
          <div className="dialog-foot">
            <button type="button" className="btn ghost" onClick={() => { discardDialog.current.close(); dialog.current.close() }}>Bỏ và đóng</button>
            <button type="button" className="btn primary" onClick={() => discardDialog.current.close()}>Nhập tiếp</button>
          </div>
        </div>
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
