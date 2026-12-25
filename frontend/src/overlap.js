// Hai mức cảnh báo trùng đề tài của đợt hiện tại, do Quản trị viên đặt ở “Cấu hình quy định đợt”.
export const overlapLimits = (s) => ({
  trung_can_xem: s.dot_do_an?.cau_hinh_trong_so_json?.trung_can_xem ?? 15,
  trung_cao: s.dot_do_an?.cau_hinh_trong_so_json?.trung_cao ?? 50,
})
