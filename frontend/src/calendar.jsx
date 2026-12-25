// Lịch tháng cho mốc hạn và buổi hội đồng. events: [{ key, day: 'yyyy-mm-dd', time, title, tone, detail }]
import { useMemo, useState } from 'react'
import { IconButton } from './icon.jsx'

const pad = (n) => String(n).padStart(2, '0')
const WEEK = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']

export default function Calendar({ events, label, compact, legend }) {
  const today = new Date().toLocaleDateString('sv-SE')
  const days = events.map((e) => e.day).sort()
  // mở ở tháng có việc gần nhất sắp tới, không có thì tháng của việc cuối cùng
  const [month, setMonth] = useState(() => (days.find((d) => d >= today) || days.at(-1) || today).slice(0, 7))
  const [picked, setPicked] = useState(null)
  const [y, m] = month.split('-').map(Number)
  const move = (n) => { const d = new Date(Date.UTC(y, m - 1 + n, 1)); setMonth(d.toISOString().slice(0, 7)); setPicked(null) }
  const weeks = useMemo(() => {
    const lead = (new Date(Date.UTC(y, m - 1, 1)).getUTCDay() + 6) % 7, count = new Date(Date.UTC(y, m, 0)).getUTCDate()
    const cells = [...Array(lead).fill(null), ...Array.from({ length: count }, (_, i) => `${month}-${pad(i + 1)}`)]
    while (cells.length % 7) cells.push(null)
    return Array.from({ length: cells.length / 7 }, (_, i) => cells.slice(i * 7, i * 7 + 7))
  }, [month])
  const chosen = events.find((e) => e.key === picked)
  return (
    <div className={'calendar' + (compact ? ' compact' : '')}>
      <div className="calendar-head">
        <IconButton name="sangtrai" label="Tháng trước" onClick={() => move(-1)} />
        <b aria-live="polite">Tháng {m}/{y}</b>
        <IconButton name="sangphai" label="Tháng sau" onClick={() => move(1)} />
        {month !== today.slice(0, 7) && <button type="button" className="btn small ghost" onClick={() => setMonth(today.slice(0, 7))}>Hôm nay</button>}
        {legend && <span className="calendar-legend">{legend.map(([tone, text]) => <span key={text}><i className={'dot ' + tone} />{text}</span>)}</span>}
      </div>
      <table aria-label={label}>
        <thead><tr>{WEEK.map((d) => <th key={d}>{d}</th>)}</tr></thead>
        <tbody>
          {weeks.map((w, i) => (
            <tr key={i}>{w.map((d, j) => (
              <td key={j} className={!d ? 'off' : d === today ? 'today' : undefined}>
                {d && <time dateTime={d}>{Number(d.slice(8))}</time>}
                {d && events.filter((e) => e.day === d).sort((a, b) => (a.time || '').localeCompare(b.time || '')).map((e) => (
                  <button type="button" key={e.key} className={'event ' + e.tone} aria-pressed={picked === e.key} title={[e.time, e.title].filter(Boolean).join(' ')}
                    onClick={() => setPicked(picked === e.key ? null : e.key)}>{e.time && <b>{e.time}</b>} <span>{e.title}</span></button>
                ))}
              </td>
            ))}</tr>
          ))}
        </tbody>
      </table>
      {chosen && <div className="calendar-detail" role="status">{chosen.detail || chosen.title}</div>}
    </div>
  )
}
