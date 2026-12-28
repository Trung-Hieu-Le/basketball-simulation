# Review: Season Meta (basketball-simulation)

- Phạm vi: `engine/SeasonMeta`, `MetaModifiers`, `MatchContext`, `MatchEngine`, migration `V3__season_meta.sql`, `Season`, `SeasonService`, `MatchService`, 2 controller, 5 template, `SeasonMetaTest`.
- Người review: subagent độc lập, chỉ đọc (context sạch). Người viết code không tự review.
- **Giới hạn lớn nhất:** không có Java/Docker nên **chưa biên dịch, chưa chạy test, chưa chạy Flyway/MySQL, chưa render Thymeleaf**. Mọi kết luận "biên dịch được" và các con số điểm/đội là suy luận tay.

## Tóm tắt 5 chiều

| Chiều | Nhận xét |
|---|---|
| Correctness | Không thấy lỗi biên dịch hay logic chặn. 1 Major (đã sửa), 2 Minor (đã ghi chú). |
| Security | Sạch trong phạm vi thay đổi: enum lạ trả 400, rỗng thành null, `th:text` tự escape, không mass assignment. |
| Performance | Không đáng kể (vài phép nhân mỗi possession). |
| Maintainability | Hệ số gói trong `TABLE`; đã đổi sang fail-fast khi hệ số ngoài [0.75, 1.25]. |
| Testability | 2 test gần như tautology (đã sửa 1, giới hạn còn lại của 1 nêu bên dưới). |

## Phát hiện

| Mức | file | Vấn đề | Xử lý |
|---|---|---|---|
| Major | `MetaModifiers.java` (DEFENSIVE_GRIND) | Giảm 4 thứ, vi phạm "mỗi meta giảm 2-3 thứ" | **Đã sửa**: `twoPointAccuracy` về 1.00 (giảm: pace, 3rate, 3acc). Thêm test đếm tăng/giảm cho mọi meta. |
| Minor | `MatchEngine.java:125` | `pace` quy về số possession nguyên: 1.10 và 1.12 đều ra 28; 0.95 ra 24 (-4%) | **Đã ghi chú** trong javadoc `MetaModifiers` và README. Không đổi hành vi. |
| Minor | `MatchEngine.java` (turnover, offensive rebound) | Hệ số nhân sau clamp cũ nên có thể vượt `TURNOVER_MAX`/`OFFENSIVE_REBOUND_MAX` (3-point share thì kẹp lại) | **Chấp nhận**, đã ghi chú trong javadoc. |
| Minor | `SeasonMetaTest` | `everyMetaHasFactorsInsideTheClamp` vô nghĩa vì constructor kẹp ngầm | **Đã sửa**: constructor ném `IllegalArgumentException` khi ngoài biên (kể cả NaN); test mới kiểm điều đó. |
| Minor | `SeasonMetaTest` | Test "BALANCED = không meta" đi qua cùng `NEUTRAL`, không chứng minh "y hệt trước khi sửa" | **Chưa xử lý được**: không có bản cũ hay golden value. Bất biến chỉ được chứng minh bằng suy luận (nhân 1.0 chính xác trong IEEE 754, không đổi thứ tự gọi RNG). Xem "Không kiểm được". |
| Nit | `SeasonService.randomMeta()` | `ThreadLocalRandom` không tiêm được nên nhánh `meta == null` khó test | Để nguyên (ưu tiên thấp). |
| Nit, có từ trước | `seasons/show.html:27`, `SeasonController` delete | `th:style` ghép `color1` thô; POST delete không có CSRF | Ngoài phạm vi, chỉ ghi nhận. Đáng bàn nếu mở app ra ngoài localhost. |

## Kết luận

Không còn Blocker/Major chưa xử lý trên giấy tờ. **Chưa được coi là xong** theo gate của skill cho tới khi `docker build --target test .` chạy xanh thật, vì chưa có lần biên dịch hay chạy test nào.

## Không kiểm được

- Không biên dịch/chạy test/Flyway/Thymeleaf.
- Bất biến "BALANCED/không meta = kết quả cũ": chưa đối chiếu với bản engine cũ (không có VCS). Cần xác minh: thứ tự nhân trong `foulFactor` cũ là `referee * discipline` (nay `referee * meta * discipline`; nhân với 1.0 không đổi giá trị nhưng cần chạy mới chắc).
- Điểm/đội ước tính: DEFENSIVE_GRIND khoảng 0.89x baseline, TRANSITION khoảng 1.115x baseline; chỉ vỡ ngưỡng 90-135 nếu baseline ngoài khoảng ~101-121. Baseline chưa đo.
- Làm tròn `Math.round(10 * 0.95)` trong hiệp phụ chưa tính tới bit.
- Sau lần sửa cuối (DEFENSIVE_GRIND, constructor fail-fast, test mới) **chưa chạy lại review**; các sửa này nhỏ nhưng chưa có người thứ hai xem.

## Đề xuất commit message (người dùng tự commit)

```
feat(basketball): add season meta that nudges match probabilities

Each season has a meta (8 styles) with per-meta multipliers applied
equally to both teams: pace, 3-point rate/accuracy, 2-point accuracy,
turnovers, offensive rebounds, fouls. BALANCED / no meta leaves the
engine unchanged. Adds migration V3 (seasons.meta), a meta picker on
new season and quick match, and SeasonMetaTest.

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
