# Review: NBA Cup

Reviewer: subagent độc lập, chỉ đọc (không biên dịch/chạy được: máy không có Java/Docker). Mọi kết luận dựa trên đọc code và tính tay.

## Kết luận
Không có Blocker, không có Major. Coi là xong ở mức đọc code; **chưa build, chưa chạy test**.

## Tóm tắt 5 chiều
- **Correctness:** chạy tay 12/18/30 đội đúng (round-robin một lượt, qualifiers, bracket 4 đội/Conference, sân nhà Final theo xếp hạng cup). Refactor `PostseasonService` không làm hỏng Playoffs/Play-In (lọc theo phase).
- **Biên dịch/SpEL:** không thấy lỗi (cần xác minh khi build thật).
- **Schema V6:** độ dài cột đủ (`cup_status` 12, `phase` 10).
- **Bảo mật/trạng thái:** có kiểm tra IDOR, khóa season, bắt lock timeout, clamp số vòng.
- **Testability:** test mới tính tay đúng; thiếu test cho `CupService`/`advanceBracket`.

## Phát hiện
| Mức | Vị trí | Vấn đề | Xử lý |
|---|---|---|---|
| Minor | `PostseasonService.createBracket`, `playOut` | Package-private gọi qua proxy CGLIB có thể NPE nếu classloader tách (cần xác minh) | **Đã sửa:** đổi thành `public` |
| Minor | test | Không có test cho `advanceBracket`/`createBracket`/`CupService` | Chưa làm (ghi nhận) |
| Nit | `cup.html` | Ô điểm knockout hiện "1–0" thay vì tỉ số thật | Để nguyên |
| Nit | `series.html` | Series CUP vẫn ghi "best of 1 · series 1–0" | Để nguyên |
| Nit | `CupController.show` | `?round=abc` trả 400 mặc định | Bỏ qua |

## Không kiểm được
Biên dịch, chạy test, Flyway V6 trên MySQL/TiDB thật, hành vi CGLIB thật, import đầy đủ của `CupController`/`CupService`.

## Gợi ý commit message (bạn tự commit)
```
feat(basketball): NBA Cup (group stage + single-game knockout) and TiDB SQL dump

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
