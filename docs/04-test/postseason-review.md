# Review: Play-In và Playoffs (basketball-simulation)

- Phạm vi: `V5__postseason.sql`, `Series`/`SeriesGame`/`SeriesPhase`/`SeasonStatus`, `PostseasonPlanner`, `PostseasonService`, `PostseasonController`, `RegularSeasonService` (đổi trạng thái), 2 template mới, test.
- Người review: subagent độc lập, chỉ đọc.
- **Giới hạn lớn nhất:** không có Java/Docker. **Chưa biên dịch, chưa chạy test, chưa chạy Flyway/MySQL, chưa render Thymeleaf.** Mọi kết luận là đọc code và tính tay.

## Đã kiểm bằng cách chạy tay (reviewer)

12 đội (C=6, P=4, không Play-In), 24 đội (C=12, P=8, có Play-In) và 6 đội (C=3, P=2): tạo series, chọn vòng, điền slot (lẻ vào A, chẵn vào B), Finals (East vào A, West vào B), chuyển trạng thái `PLAY_IN` → `PLAYOFFS` → `COMPLETED`; không thấy vòng lặp vô hạn hay NPE trên đường đi thật. Cột VARCHAR đủ độ dài; không có `LazyInitializationException` vì mọi association là EAGER; replay dùng đúng tham số lúc đá; IDOR bị chặn.

## Phát hiện và xử lý

| Mức | Vấn đề | Xử lý |
|---|---|---|
| Major | Sân nhà Finals so hạt giống Conference trước, trái yêu cầu "theo thành tích mùa thường" | **Đã sửa**: Finals so thẳng thứ hạng mùa thường; trong Conference vẫn theo hạt giống. `betterTeam` tách thành hàm package-private và có test (`PostseasonServiceRulesTest`). |
| Major | Mùa đã đá xong trước V5 vẫn mang `COMPLETED` (nghĩa cũ), không bao giờ bắt đầu được postseason | **Đã sửa**: V5 thêm `UPDATE seasons SET status='REGULAR_COMPLETE' WHERE status='COMPLETED'`. Chỉ đúng nếu V5 **chưa chạy ở DB nào**; nếu đã chạy, phải làm V6 thay vì sửa V5. |
| Minor | `homeCourtTeam == null` sẽ NPE trong `playOut` | **Đã sửa**: guard ném `IllegalStateException`. Hiện không xảy ra. |
| Minor | `UNIQUE` có cột `conference` NULL không chặn trùng Finals trên MySQL | Chấp nhận: chỉ một Finals được tạo, có khóa season bảo vệ. |
| Minor | `ranking()` tính lại ở mỗi lần `advance` | Chấp nhận (chi phí nhỏ). |
| Nit | Trang series không ghi tên vòng | Bỏ qua. |

## Còn lại

- **Chưa test được** các nhánh dùng DB: `start`, `createPlayIn`, `createPlayoffs`, `run`, `advancePlayIn`, `advancePlayoffs`, `view`. Đề xuất sau này: tách logic `advance` thành hàm thuần nhận `List<Series>`, hoặc dùng `@DataJpaTest`.
- Các sửa sau review chưa được review lại.

## Kết luận

Không còn Blocker/Major trên giấy tờ. **Chưa được coi là xong** cho tới khi `docker build --target test .` xanh thật.

## Đề xuất commit message (người dùng tự commit)

```
feat(basketball): add play-in and playoffs

Postseason built from the regular-season conference ranking: NBA-style
Play-In (seeds 7-10) when a conference has at least 10 teams, fixed
best-of-7 bracket sized to the league (2/4/8 seeds per conference),
Finals between conference champions with home court by regular-season
record. Series games keep referee and seed so they can be replayed.
Adds migration V5 (series, series_games, status rename) and tests.

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
