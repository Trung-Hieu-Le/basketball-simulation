# Review: Guild và Thống kê

Reviewer: subagent độc lập, chỉ đọc (máy không có Java/Docker, không biên dịch/chạy được).

## Kết luận
Không có Blocker, không có Major. Coi là xong ở mức đọc code; **chưa build, chưa chạy test**.

## Phát hiện
| Mức | Vị trí | Vấn đề | Xử lý |
|---|---|---|---|
| Minor | `head-to-head.html` | Lỗi "chọn hai đội khác nhau" hiện 2 lần (layout `flash` đã hiện `error`) | **Đã sửa:** bỏ alert riêng trong trang |
| Minor | `StatisticsService` | Mỗi lần xem thống kê nạp điểm mọi trận mọi mùa vào RAM | Chấp nhận (app cá nhân); nếu dữ liệu lớn thì lọc theo đội trong query |
| Nit | `StatisticsService.headToHead` | `aId`/`bId` null gây NPE nếu gọi ngoài controller | Controller đã chặn null |
| Nit | `GuildService.save` | Hai request đồng thời tạo trùng tên guild → 500 | Bỏ qua |

Đã soi và thấy ổn: JPQL constructor expression với record `ScoreLine`, `join fetch ... order by`, SpEL trên record/Map/Long, merge guild detached, V7, `TeamForm` không xóa guild, tính tay `StatisticsCalculatorTest`, XSS (chỉ `th:text`).

## Không kiểm được
Biên dịch/chạy test; chạy Flyway V7 trên MySQL/TiDB thật; đối chiếu từng cột giữa `database/basketball-simulation-tidb.sql` và V7.

## Gợi ý commit message (bạn tự commit)
```
feat(basketball): guilds (team grouping) and statistics pages (all-time, champions, head-to-head)

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
