// Kiểm tra trùng tên đề tài (FR-09.1): mức trùng và các đề tài giống nhất.
// Ngưỡng chỉ để hiển thị; máy chủ chỉ liệt kê đề tài giống từ 15% trở lên.
export function level(percent) {
  if (percent >= 50) return ['red', 'Trùng cao']
  if (percent >= 15) return ['amber', 'Cần xem lại']
  return ['green', 'Thấp']
}

export function LevelBadge({ percent }) {
  const [color, text] = level(percent)
  return <span className={'badge ' + color}>{Number(percent)}% · {text}</span>
}

export default function SimilarityResult({ result }) {
  return (
    <div className="similarity" role="status">
      <p>Mức trùng cao nhất: <LevelBadge percent={result.max_similarity} /></p>
      {result.matches.length === 0 ? (
        <p>Không có đề tài nào giống từ 15% trở lên.</p>
      ) : (
        <table>
          <thead><tr><th>Đề tài giống</th><th>Đợt</th><th>Mức trùng</th></tr></thead>
          <tbody>
            {result.matches.map((m) => (
              <tr key={m.ma_de_tai}><td>{m.ten_de_tai}</td><td>{m.ma_dot}</td><td><LevelBadge percent={m.similarity} /></td></tr>
            ))}
          </tbody>
        </table>
      )}
      {result.ngu_nghia?.length > 0 && (
        <>
          <p>Đề tài gần nghĩa nhất (so bằng AI, điểm tương đồng vector):</p>
          <ul>{result.ngu_nghia.map((m) => <li key={m.ma_de_tai}>{m.ten_de_tai} ({m.ma_dot}): {Number(m.similarity)}</li>)}</ul>
        </>
      )}
      <p className="muted">Mức trùng ở bảng trên so theo từ khóa trong tên và mục tiêu đề tài. Kết quả chỉ để tham khảo, giảng viên hướng dẫn quyết định.</p>
    </div>
  )
}
