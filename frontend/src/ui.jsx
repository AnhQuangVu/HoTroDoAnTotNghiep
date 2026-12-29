import { Fragment, useRef, useState, useEffect } from 'react'
import { api, download, readXlsx } from './api.js'
import Due from './due.jsx'
import { saveXlsx } from './exports.js'
import BusyButton from './busy.jsx'
import TopicDetail from './detail.jsx'
import { badge, date, fold, text } from './labels.js'
import { FileField, FileLink } from './files.jsx'
import { nextDays, oldCohort, waitingFor } from './rows.js'
import SimilarityResult, { LevelBadge } from './similarity.jsx'
import NhomDuKien from './nhomDuKien.jsx'
import Icon, { IconButton } from './icon.jsx'
import { Panel, PanelSlot, usePanel } from './panel.jsx'

// cột ghi một bước sẽ làm sau: chưa có thì là “Chưa”, không phải “Không” (dễ đọc thành bị từ chối)
const STEPS = new Set(['xac_nhan_gvhd', 'xac_nhan_thu_ky_hd', 'giao_vu_nhan_luu_chieu', 'bcn_ky_duyet', 'da_khoa_so_hoc_phan', 'ky_chu_tich',
  'giao_vu_doi_chieu_ban_cung', 'gvhd_xac_nhan_gate', 'du_dieu_kien_ho_so'])
const yesNo = (v, f) => (v ? 'Có' : STEPS.has(f) ? 'Chưa' : 'Không')

// phiếu do hệ thống lập từ dữ liệu đã nhập, không phải tệp sinh viên nộp
const FORM = /^\/api\/topics\/\d+\/forms\//

function cell(v, f) {
  if (typeof v === 'boolean') return <span className={'badge ' + (v ? 'green' : 'slate')}>{yesNo(v, f)}</span>
  if (v == null || v === '') return <span className="muted">—</span>
  if (Array.isArray(v)) return v.length ? <ul className="lines">{v.map((x, i) => <li key={i}>{x}</li>)}</ul> : <span className="muted">—</span>
  if (typeof v === 'string' && /^(https?:\/\/|\/api\/files\/)/i.test(v)) return <FileLink url={v} />
  if (FORM.test(v)) return <><span className="badge green">Đã có</span> <BusyButton icon="pdf" label="Tải phiếu PDF" run={() => download(v, 'Phiếu nhận xét hướng dẫn.pdf').catch((e) => alert(e.message))} /></>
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
const size = (v) => (typeof v === 'number' ? 'num' : Array.isArray(v) ? 'long' : typeof v !== 'string' ? undefined : v.length > 24 && v.includes(' ') ? 'long' : 'short')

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
  const plain = (v, f) => (Array.isArray(v) ? v.join('; ') : FORM.test(v) ? 'Đã có' : typeof v === 'boolean' ? yesNo(v, f) : v == null ? '' : badge(v)?.[0] || date(String(text(v))))
  const exportRows = () => saveXlsx(title, [cols.map(([h, , sub]) => (sub ? `${h} (${sub})` : h)), ...shown.map((r) => cols.map(([h, f]) => plain(value(r, f, h), f)))], title)
  const shown = all.filter((r) => !status || r[statusKey] === status).filter((r) => cols.some(([h, f]) => fold(plain(value(r, f, h), f)).includes(fold(query.trim()))))
  const totalPages = Math.max(1, Math.ceil(shown.length / PAGE_SIZE))
  const safePage = Math.min(page, totalPages - 1)
  const acting = !!rowActions && all.some((r) => rowActions(r)) // không dòng nào có việc thì bỏ hẳn cột Thao tác
  const paged = shown.length > PAGE_SIZE ? shown.slice(safePage * PAGE_SIZE, (safePage + 1) * PAGE_SIZE) : shown
  // bảng chưa có gì và không có hướng dẫn: chỉ chiếm một dòng
  if (!all.length && !empty) return <><section className="card none" ref={card}><div className="card-head"><h2>{title}</h2><span className="muted">Chưa có dữ liệu</span></div></section><PanelSlot /></>
  return (
    <>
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
        {['ADMIN', 'BCN', 'GVU', 'TBM'].includes(state.activeRole) && shown.length > 0 && <BusyButton icon="excel" label={'Xuất Excel: ' + title} run={() => exportRows().catch((e) => alert(e.message))} />}
        {(search || all.length > 5) && <input type="search" placeholder="Tìm trong bảng…" aria-label={'Tìm trong ' + title} value={query} onChange={(e) => { setQuery(e.target.value); setPage(0) }} />}
        </span>
      </div>
      {shown.length === 0 ? (
        <div className="blank">{all.length ? 'Không có dòng nào khớp.' : empty}</div>
      ) : (
        <>
        <div className="scroll">
          <table className={'data' + (cols.length + (acting ? 1 : 0) >= 6 ? ' wide' : '')}>
            <thead><tr>{cols.map(([h, , sub]) => <th key={h}>{h}{sub && <small>{sub}</small>}</th>)}{acting && <th className="row-actions">Thao tác</th>}</tr></thead>
            <tbody>
              {paged.map((r, i) => (
                <Fragment key={JSON.stringify(r) + i}>
                <tr className={focus?.match(r) ? 'focus' : undefined}>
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
                <tr className="panel-row"><td colSpan={cols.length + (acting ? 1 : 0)} /></tr>
                </Fragment>
              ))}
            </tbody>
          </table>
        </div>
        {shown.length > PAGE_SIZE && (
          <div className="pager">
            <span className="muted">Hiển thị {safePage * PAGE_SIZE + 1}–{Math.min((safePage + 1) * PAGE_SIZE, shown.length)} / {shown.length} dòng</span>
            <div className="pager-btns">
              <IconButton name="sangtrai" label="Trang trước" disabled={safePage === 0} onClick={() => setPage((p) => Math.max(0, p - 1))} />
              <span className="pager-info">Trang {safePage + 1} / {totalPages}</span>
              <IconButton name="sangphai" label="Trang sau" disabled={safePage >= totalPages - 1} onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))} />
            </div>
          </div>
        )}
        </>
      )}
    </section>
    <PanelSlot />
    </>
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
      <BusyButton icon="tai" label="Tải tệp mẫu" run={() => saveXlsx('mau-danh-sach', [header, sample]).catch((e) => setError(e.message))} />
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
  // ngày điền sẵn đổi theo ô khác (loại hội đồng, đề tài) thì ô này phải hiện đúng ngày sẽ gửi
  const [seen, setSeen] = useState(value)
  if (value !== seen) {
    setSeen(value)
    if (value && value !== `${day}T${time.padStart(5, '0')}`) setParts(value.split('T'))
  }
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

// Các ô có `cell` xếp thành một bảng: mỗi sinh viên một dòng. Cột là thành viên hội đồng hoặc loại điểm.
function ScoreTable({ cells, valueOf, set }) {
  const uniq = (key) => [...new Map(cells.map((f) => [f.cell[key], f.cell])).values()]
  const cols = uniq('col')
  return (
    <div className="span-full score-table">
      <span>{cells[0].cell.title || 'Điểm của từng thành viên hội đồng (0–10)'}{cells[0].required && <em> *</em>}</span>
      <div className="scroll">
        <table>
          <thead><tr><th>Sinh viên</th>{cols.map((c) => <th key={c.col}>{c.seat}<b>{c.colName}</b>{c.note && <small className={c.note === 'đã chấm' ? 'done' : c.note.includes('chấm') || c.note === 'bạn nhập' ? 'wait' : ''}>{c.note}</small>}</th>)}</tr></thead>
          <tbody>{uniq('row').map((r) => (
            <tr key={r.row}>
              <th scope="row">{r.rowName}<small>{r.row}</small></th>
              {cols.map((c) => {
                const f = cells.find((x) => x.cell.row === r.row && x.cell.col === c.col)
                return <td key={c.col}>{f && <NumberInput f={f} value={valueOf(f)} set={(x) => set(f, x)} />}</td>
              })}
            </tr>
          ))}</tbody>
        </table>
      </div>
    </div>
  )
}

/** Bảng chỉ xem trong khung: { title, head, rows }. Đầu cột có thể là [tên, chú thích]. */
export function MiniTable({ title, head, rows }) {
  return (
    <div className="score-table">
      {title && <span>{title}</span>}
      <div className="scroll">
        <table>
          <thead><tr>{head.map((h, i) => <th key={i}>{Array.isArray(h) ? <><b>{h[0]}</b><small>{h[1]}</small></> : <b>{h}</b>}</th>)}</tr></thead>
          <tbody>{rows.map((r, i) => <tr key={i}>{r.map((x, j) => (j ? <td key={j} className={typeof x === 'number' ? 'num' : undefined}>{x ?? '—'}</td> : <th key={j} scope="row">{x}</th>))}</tr>)}</tbody>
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
      <BusyButton icon="excel" label="Tải danh sách Excel" run={() => saveXlsx('tai-khoan-moi', [cols.map(([h]) => h), ...list.map((a) => cols.map(([, k]) => a[k]))]).catch((e) => alert(e.message))} />
    </>
  )
}

// Một trường nhập. options: [[giá trị, nhãn]]
function Field({ f, value, set, options, state }) {
  const [showPw, setShowPw] = useState(false)
  if (f.type === 'nhom') return <NhomDuKien value={value} set={set} />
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
  else if (f.suggest) input = <><input type="text" list={'goi-y-' + f.name} {...props} /><datalist id={'goi-y-' + f.name}>{f.suggest(state).map((x) => <option key={x} value={x} />)}</datalist></>
  else input = <input type={f.type || 'text'} {...props} />
  return <label className={f.type === 'textarea' ? 'span-full' : undefined}><span>{f.label}{f.required && <em> *</em>}</span>{input}</label>
}

// Nút thao tác mở khung nhập liệu ngay dưới dòng hoặc dưới nút: gửi đúng một API, hiện thông báo của máy chủ.
// icon: hình đứng trước chữ; iconOnly: chỉ có hình, chữ thành tên khi rê chuột.
export function Action({ action, state, reload, notify, preset, label, autoOpen, primary, about, icon, iconOnly }) {
  const button = useRef(null)
  const [values, setValues] = useState(action.start || {}) // start: việc cần làm đã nói rõ loại nào thì mở đúng loại đó
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [asking, setAsking] = useState(false) // đang hỏi lại trước khi gửi (confirmSubmit)
  const [result, setResult] = useState(null) // các dòng máy chủ báo lỗi hoặc cần xem lại
  const [check, setCheck] = useState(null) // kết quả kiểm tra trùng và tên đã kiểm tra
  const all = typeof action.fields === 'function' ? action.fields(state, { ...values, ...preset }) : action.fields || []
  const fields = all.filter((f) => !preset || !(f.name in preset)) // trường đã biết từ dòng được bấm

  const current = action.initial?.(state, { ...values, ...preset }) || {}
  const warning = action.warn?.(state, { ...values, ...preset })
  const reading = action.read?.(state, { ...values, ...preset }) // nội dung cần đọc trước khi quyết định

  // đã nhập gì mà chưa gửi
  const dirty = !result && !action.check && Object.entries(values).some(([k, x]) => String(x ?? '') !== String(current[k] ?? ''))
  // mật khẩu chỉ hiện một lần và lúc đang gửi thì không đóng được
  const locked = busy || !!result?.accounts
  const panel = usePanel({ dirty, locked, onClose: () => { if (result) reload() } }) // đã ghi dữ liệu: đọc xong kết quả mới tải lại

  function open() {
    if (!panel.open(button.current)) return
    setValues(action.start || {})
    setError('')
    setCheck(null)
    setResult(null)
    setAsking(false)
  }

  // mật khẩu được cấp: mở khung đổi mật khẩu ngay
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
      setAsking(false)
      const accounts = res.data?.accounts?.length ? res.data.accounts : res.data?.password ? [{ ma_nd: v.id, password: res.data.password }] : null
      if (accounts || res.data?.errors?.length || res.data?.warnings?.length) {
        setResult({ message: res.message, errors: res.data.errors || [], warnings: res.data.warnings || [], accounts })
        setBusy(false)
        return
      }
      panel.finish()
      notify(res.message)
      reload()
    } catch (err) {
      setAsking(false)
      setError(err.message)
    }
    setBusy(false)
  }

  async function submit(e) {
    e.preventDefault()
    if (result) return panel.finish()
    if (action.check) return checkTitle() // chỉ xem kết quả, khung giữ nguyên
    if (asking) return sendRequest()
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
    // hàm trả về chuỗi rỗng: lựa chọn này không cần hỏi lại
    if (typeof action.confirmSubmit === 'function' ? action.confirmSubmit({ ...values, ...preset }, state) : action.confirmSubmit) {
      setError('')
      setAsking(true)
      return
    }
    await sendRequest()
  }

  const hasRequired = fields.some((f) => f.required)
  const cells = fields.filter((f) => f.cell)
  const name = label || action.title

  return (
    <>
      <button ref={button} type="button" className={(preset ? 'btn small' : 'btn') + (iconOnly ? ' icon-btn' : '') + (primary ? ' primary' : '')} aria-expanded={!!panel.host}
        title={iconOnly ? name : undefined} aria-label={iconOnly ? name : undefined} onClick={open}>{icon && <Icon name={icon} />}{!iconOnly && name}</button>
      <Panel p={panel} title={action.title} about={about} fixed={!!result?.accounts}>
        <form onSubmit={submit}>
          {!result && reading && (
            <div className="reading">
              {reading.lines?.map(([k, x]) => <p key={k}><b>{k}:</b> {x || '—'}</p>)}
              {reading.tables?.map((x, i) => <MiniTable key={i} {...x} />)}
              {reading.file
                ? <div className="file"><b>{reading.file[0]}</b><span className="buttons"><FileLink url={reading.file[1]} /></span></div>
                : reading.empty && <p>{reading.empty}</p>}
              {reading.files?.map(([l, url]) => <div key={l} className="file"><b>{l}</b><span className="buttons">{url ? <FileLink url={url} /> : 'Chưa có'}</span></div>)}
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
          {!result && <fieldset className={'fields plain' + (action.grid ? ' grid-2' : '')} disabled={asking}>
            {fields.map((f) => (f.cell ? f === cells[0] && (
              <ScoreTable key="diem" cells={cells} valueOf={(x) => values[x.name] ?? current[x.name]} set={(x, n) => setValues((old) => ({ ...old, [x.name]: n }))} />
            ) : (
              <Fragment key={f.name}>
                <Field f={f} state={state} value={values[f.name] ?? current[f.name] ?? undefined} options={f.options?.(state, { ...values, ...preset }) || []}
                  set={(x) => { setError(''); setValues((old) => { const next = { ...old, [f.name]: x }; return action.onChange ? action.onChange(f.name, x, next, state, old) : next }) }} />
                {f.excel && <ExcelImport {...f.excel} set={(x) => setValues((old) => ({ ...old, [f.name]: x }))} />}
                {f.name === 'ten_de_tai' && !action.check && (
                  <button type="button" className="btn small" disabled={!title} onClick={checkTitle}><Icon name="tim" />Kiểm tra trùng</button>
                )}
                {f.name === 'ten_de_tai' && check?.checked === checked && <SimilarityResult result={check.data} state={state} />}
              </Fragment>
            )))}
            {fields.length === 0 && !reading && <p>Xác nhận “{name}”?</p>}
            {action.confirm && <p className="warning span-full">{action.confirm}</p>}
          </fieldset>}
          {!result && warning && <p role="status" className="warning">{warning}</p>}
          {asking && <p role="alert" className="warning">{typeof action.confirmSubmit === 'function' ? action.confirmSubmit({ ...values, ...preset }, state) : action.confirmSubmit}</p>}
          {error && <p role="alert" className="alert">{error}</p>}
          <div className="dialog-foot">
            {!result && hasRequired && !asking && <small className="req-note"><em>*</em> bắt buộc</small>}
            {!result && <button type="button" className="btn ghost" disabled={busy} onClick={() => (asking ? setAsking(false) : panel.close())}>{asking ? 'Quay lại' : action.check ? 'Đóng' : 'Hủy'}</button>}
            <button className="btn primary" disabled={busy}>{busy ? 'Đang gửi…' : result ? 'Đóng' : asking ? 'Xác nhận' : action.check ? 'Kiểm tra' : ((typeof action.submitLabel === 'function' ? action.submitLabel(state, { ...values, ...preset }) : action.submitLabel) || 'Thực hiện')}</button>
          </div>
        </form>
      </Panel>
    </>
  )
}
