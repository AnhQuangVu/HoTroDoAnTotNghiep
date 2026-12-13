// Tải dữ liệu đang hiển thị về máy: CSV (mở bằng Excel) và lịch .ics (Google Calendar, Outlook).
function save(name, type, content) {
  const link = document.createElement('a')
  link.href = URL.createObjectURL(new Blob([content], { type }))
  link.download = name
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}

export function saveCsv(name, rows) {
  // ô bắt đầu bằng = + - @ sẽ bị Excel hiểu là công thức
  const cell = (x) => '"' + String(x ?? '').replace(/^[=+\-@]/, "'$&").replace(/"/g, '""') + '"'
  save(name + '.csv', 'text/csv;charset=utf-8', '\ufeff' + rows.map((r) => r.map(cell).join(',')).join('\r\n'))
}

// Giờ họp lưu theo giờ Việt Nam không kèm múi giờ, ghi nguyên vào lịch (giờ địa phương).
export function saveIcs(council) {
  const esc = (x) => String(x || '').replace(/[\\;,]/g, '\\$&').replace(/\n/g, '\\n')
  const stamp = (d) => d.toLocaleString('sv-SE').replace(/[-:]/g, '').replace(' ', 'T')
  const start = new Date(council.ca_hop)
  const end = new Date(start.getTime() + 2 * 3600000)
  save(`lich-hoi-dong-${council.ma_hd}.ics`, 'text/calendar;charset=utf-8', [
    'BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//FITHOU//Do an tot nghiep//VI', 'BEGIN:VEVENT',
    `UID:hoi-dong-${council.ma_hd}@fithou`, `DTSTAMP:${stamp(new Date())}`, `DTSTART:${stamp(start)}`, `DTEND:${stamp(end)}`,
    `SUMMARY:${esc(council.ten_hd)}`, `LOCATION:${esc(council.phong_hoc)}`, `DESCRIPTION:${esc(council.members)}`,
    'END:VEVENT', 'END:VCALENDAR', '',
  ].join('\r\n'))
}
