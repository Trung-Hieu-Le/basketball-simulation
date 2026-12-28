# Review: Regular Season (basketball-simulation)

- Phạm vi: migration `V4__regular_season.sql`, `Game`/`GameStatus`, `GameRepository`, `SeasonRepository.lockById`, `ScheduleGenerator`, `StandingsCalculator`, `RegularSeasonService`, `SeasonController`, `RefereeController`, `seasons/show.html`, `matches/result.html`, 3 test mới.
- Người review: subagent độc lập, chỉ đọc. Người viết code không tự review.
- **Giới hạn lớn nhất:** không có Java/Docker. **Chưa biên dịch, chưa chạy test, chưa chạy Flyway/MySQL, chưa render Thymeleaf.** Reviewer chưa đọc `MatchEngine` nên không ước được thời gian `simulateAll`.

## Tóm tắt 5 chiều

| Chiều | Nhận xét |
|---|---|
| Correctness | Không Blocker/Major. `ScheduleGenerator` được chứng minh tay (n=4, n=6 và tổng quát). Lazy loading không có đường gây `LazyInitializationException`. Replay đi cùng đường RNG với lúc đá. |
| Security | Chặn IDOR ở trang chi tiết; tham số sai kiểu trả 400, id không có trả 404. CSRF không có (không có Spring Security), đã có từ trước. |
| Performance | Chạy được, chưa tối ưu (xem Minor). |
| Maintainability | Logic thuần tách riêng (`ScheduleGenerator`, `StandingsCalculator`). |
| Testability | Phần thuần được test; nhánh cần DB chưa có test. |

## Phát hiện và xử lý

| Mức | Vấn đề | Xử lý |
|---|---|---|
| Minor | "Simulate next round" bấm đúp/2 tab sẽ đá 2 vòng, bỏ qua 1 vòng | **Đã sửa**: form gửi `expectedRound`; service từ chối nếu vòng thấp nhất còn mở khác. |
| Minor | Lock timeout của `simulateAll` ra 500 | **Đã sửa**: bắt `PessimisticLockingFailureException`, báo "season is busy". Khóa vẫn giữ suốt `simulateAll` (xem dưới). |
| Minor | Mỗi lần "next round" tải toàn bộ trận chưa đá | **Đã sửa**: `firstOpenRound` + `findOpenInRound`. `findOpen` chỉ còn cho `simulateAll`. |
| Minor | Guard replay chỉ so tổng điểm | **Đã sửa một phần**: so thêm số hiệp phụ; thông báo nêu cả trọng tài. Điểm theo hiệp không so. |
| Minor | Season bị xóa giữa chừng cho 500 | **Đã sửa**: `NoSuchElementException` thành 404 trong 3 POST. |
| Minor | Flash "Played 0 games (round 0)" | **Đã sửa**: thông báo riêng. |
| Nit | Tỉ số hòa bị bỏ qua im lặng trong standings | **Đã sửa**: `Game.markPlayed` từ chối tỉ số hòa, kèm test. |
| Minor | `standings()` tải toàn bộ Game đã đá (tới 3540 entity, kèm Team và region EAGER) mỗi lần xem trang | **Chưa sửa**, ghi nhận: nên dùng projection khi chạy 60 đội. |
| Minor | `simulateAll` là một transaction dài giữ khóa, không bật JDBC batching (IDENTITY) | **Chưa sửa**, ghi trong README. Cần đo bằng chạy thật. |
| Minor | Thiếu test cho nhánh cần DB (SETUP→ACTIVE→COMPLETED, từ chối sinh lịch lần hai, lock), gom nhóm Conference>Division, và replay qua `MatchService` | **Chưa sửa**: cần `@DataJpaTest`/Testcontainers hoặc Mockito; dự án chưa có hạ tầng test DB. |
| Nit | Lặp việc duyệt `SeasonTeam` ở hai chỗ | Bỏ qua. |
| Nit, có từ trước | `th:style` ghép `color1` thô; POST không có CSRF | Ngoài phạm vi. |

## Kết luận

Không còn Blocker/Major. **Chưa được coi là xong** theo gate cho tới khi `docker build --target test .` xanh thật. Các Minor "chưa sửa" nên xử lý hoặc chấp nhận có chủ đích trước khi dùng 60 đội.

## Không kiểm được

- Biên dịch, chạy test, Flyway, Thymeleaf runtime (SpEL gọi `r.name()` trên record, `@{${backUrl}}`, `th:classappend` không else), hành vi `FOR UPDATE`/timeout trên MySQL thật.
- Thời gian thật của `simulateAll` với 60 đội.
- Các sửa sau review (expectedRound, bắt lock, `findOpenInRound`, guard hòa/hiệp phụ) **chưa được review lại**.

## Đề xuất commit message (người dùng tự commit)

```
feat(basketball): add regular season schedule, simulation and standings

Double round-robin schedule (circle method, home games balanced within 1
per leg), referee and seed fixed at generation so every game can be
replayed. Simulate next round / all under a season row lock, standings
computed from played games (wins, point diff, points scored, name).
Adds migration V4 (games), game detail by replay, and tests for the
schedule, standings and the play-once rule.

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
