// Kiểm tra trùng tên đề tài (FR-09.1): mức trùng và các đề tài giống nhất.
// Ngưỡng chỉ để cảnh báo; máy chủ chỉ liệt kê đề tài giống từ mức “Cần xem lại” trở lên.
import { overlapLimits } from './overlap.js'

export function level(percent, limits) {
  if (percent >= limits.trung_cao) return ['red', 'Trùng cao']
  if (percent >= limits.trung_can_xem) return ['amber', 'Cần xem lại']
  return ['green', 'Thấp']
}

export function LevelBadge({ percent, state }) {
  const [color, text] = level(percent, overlapLimits(state))
  return <span className={'badge ' + color}>{Number(percent)}% · {text}</span>
}

export default function SimilarityResult({ result, state }) {
  return (
    <div className="similarity" role="status">
      <p>Mức trùng cao nhất: <LevelBadge percent={result.max_similarity} state={state} /></p>
      {result.matches.length === 0 ? (
        <p>Không có đề tài nào giống từ {overlapLimits(state).trung_can_xem}% trở lên.</p>
      ) : (
        <table className="grid">
          <thead><tr><th>Đề tài giống</th><th>Đợt</th><th>Mức trùng</th></tr></thead>
          <tbody>
            {result.matches.map((m) => (
              <tr key={m.ma_de_tai}><td>{m.ten_de_tai}</td><td>{m.ma_dot}</td><td><LevelBadge percent={m.similarity} state={state} /></td></tr>
            ))}
          </tbody>
        </table>
      )}
      {result.ngu_nghia?.length > 0 && (
        <>
          <p>Đề tài gần nghĩa nhất do AI tìm (điểm giống nghĩa, thang 100):</p>
          <ul>{result.ngu_nghia.map((m) => <li key={m.ma_de_tai}>{m.ten_de_tai} ({m.ma_dot}): {Number(m.similarity)}</li>)}</ul>
        </>
      )}
      {result.ai === false && <p>Chưa so được ý nghĩa bằng AI, kết quả trên chỉ so từ.</p>}
      <p className="muted">Mức trùng tính theo từ khóa trong tên và mục tiêu đề tài. Kết quả chỉ để tham khảo, giảng viên hướng dẫn quyết định.</p>
    </div>
  )
}
