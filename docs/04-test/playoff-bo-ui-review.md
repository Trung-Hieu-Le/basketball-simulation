# Review: Playoff BO3 / Cup BO5, giao diện Season–Cup–New, header dính, badge trọng tài, bảng Statistics cuộn

Phương pháp: `sdlc-review` (5 chiều). Reviewer chỉ đọc, không sửa code. Không có JDK/Docker nên chưa build hay chạy. Mọi kết luận về compile, Thymeleaf, JS, CSS đều rút ra từ việc đọc mã. Báo cáo này không lặp lại các finding của `ui-engine-tuning-review.md`.

## 1. Tóm tắt

| Chiều | Điểm | Ghi chú |
|---|---|---|
| Correctness (30) | 28 | Không thấy lỗi compile hay logic ở chuỗi BO3/BO5. `winsNeeded`, `hostsGame`, `advanceBracket`, `scoreText` và `previewIds` đều chạy đúng với độ dài series bất kỳ. Region vẫn BO1. Trận hạng 3 vẫn BO1. Series đã lưu giữ nguyên `best_of`. Không thấy Thymeleaf/JS sai. |
| Security (25) | 24 | Không có `th:utext`. Màu của badge trọng tài đi vào `th:style`, nhưng `RefereeInput` ép regex hex `^#[0-9a-fA-F]{6}$` nên không có CSS injection. |
| Performance (15) | 14 | Series dài hơn nghĩa là nhiều game và nhiều lần `elo.applyResult` hơn. Mỗi ván vẫn là một `save` đơn lẻ, giống trước. Mỗi request vẫn gọi `findBySeriesSeasonId...` hai lần (`scoreText`, `previewIds`), nhưng đó là thiết kế cũ. |
| Maintainability (15) | 11 | Nhiều tài liệu và comment còn nói "trận đơn"/"best-of-7" (README, `CupPlanner`, `CupService`). Class CSS `pp-sticky-head` trùng tên với quy tắc cũ trong `pitchpulse.css`. |
| Testability (15) | 11 | `SeriesTest` có thêm test cho `hostsGame` 3/5. Nhưng `PostseasonServiceRulesTest` vẫn dùng bestOf 1 cho CUP và 7 cho PLAYOFFS (hard-code). Không test nào gắn hằng số mới (`PLAYOFF_BEST_OF`, `KNOCKOUT_BEST_OF`) với bracket được tạo, và không test chạy một bracket BO5 qua `advanceBracket`. |
| **Tổng** | **88/100** | |

**Verdict: Approve with minor changes.** Không có Blocker hay Major.

### Minor 2–5 của review trước: đã xử lý chưa?

| Mục | Kết quả |
|---|---|
| 2 (comparator dùng chung) | **Đã sửa.** `SeasonService.byDivisionThenConference(Function<T,Conference>, ToIntFunction<T>)` dùng ở `SeasonService:217`, `RegularSeasonService:202` và `CupService:318`. Compile được: `T` suy ra từ method-ref, `Conference` là enum nên `thenComparing` hợp lệ. |
| 3 (test cho hằng engine) | **Chưa thấy.** Không có test mới cho trọng số engine (ngoài phạm vi review này). |
| 4 (README số liệu) | **Sửa một phần.** README:207 đã ghi "ước lượng từ bản port Node, chưa đo bằng Java" cho phần cân lại 8 chỉ số. Nhưng câu "Giờ đội +10 thắng khoảng 65%, 75 thắng 35 khoảng 95%" ở đầu cùng đoạn vẫn như số tuyệt đối. |
| 5 (`StatisticsController` / `hasSeasons` / `existsByType`) | **Đã sửa.** `StatisticsController:28` gọi `statistics.hasSeasons(REGION)`. `StatisticsService:76` gọi `seasons.existsByType`. `SeasonRepository:16` khai báo `existsByType`. |

## 2. Findings

| Mức | file:dòng | Chiều | Vấn đề | Kịch bản gây lỗi cụ thể | Đề xuất sửa |
|---|---|---|---|---|---|
| Minor | `README.md:164,165,170` | Maintainability | README còn mô tả cũ: "Knock-out trận đơn… `best_of = 1`", "Playoffs … series best-of-7; Cup … trận đơn", "thẻ là series (Playoffs) hoặc trận đơn (Cup)… rê chuột vào thẻ trận đơn". Mâu thuẫn với README:154 vừa sửa (BO3/BO5). | Người đọc README lúc xử lý lỗi sẽ tin Cup vẫn là 1 trận. Họ kiểm tra `best_of` trong DB và thấy 5. | Sửa 3 dòng: Cup knockout là BO5, Playoffs BO3, chỉ Region/Play-In/trận hạng 3 là trận đơn. |
| Minor | `service/CupPlanner.java:13-14`, `service/CupService.java:38-39`, `templates/fragments/court-bracket.html:4` | Maintainability | Javadoc "fixed single-game bracket" (`CupPlanner`). `CupService` ghi "knockout = 8 single games (… best of 5 …)", tự mâu thuẫn. Comment `court-bracket` ghi "one game (Cup)". | Người sửa sau này theo comment, giả định Cup là BO1, rồi viết `previewGameId` hay `scoreText` sai. | Đổi thành "best-of-5 series (third place: one game)". |
| Minor | `test/.../PostseasonServiceRulesTest.java:90,105,136,160,179` + `SeriesTest` | Testability | Các test bracket truyền bestOf theo giá trị cũ (CUP = 1, PLAYOFFS = 7). Không test nào khẳng định luồng thật dùng 3 và 5. `playRound` (dòng 115) mô phỏng bằng một lần thắng, nên không chạy một bracket nhiều ván qua `advanceBracket`. | Ai đó đổi nhầm `PLAYOFF_BEST_OF` hoặc `KNOCKOUT_BEST_OF` (hay làm `createPlayoffs` bỏ qua hằng số) thì test vẫn xanh. | Thêm test khẳng định `PostseasonPlanner.PLAYOFF_BEST_OF == 3` và `CupPlanner.KNOCKOUT_BEST_OF == 5`, và `buildBracket(..., CupPlanner.KNOCKOUT_BEST_OF, ...)` cho best-of của Finals, semi và conference, riêng trận hạng 3 phải là 1. Thêm một test `playOut`/`recordWin` BO5 đi 3–2 rồi gọi `advanceBracket`. |
| Minor | `templates/fragments/layout.html:30` + `static/js/nav-active.js` | Correctness (UX) | Server vẫn đánh dấu **League** `active` cho mọi path `/seasons…` (`startsWith(currentPath,'/seasons')`). Chỉ JS sau `DOMContentLoaded` mới bỏ `active` và bật đúng Cup/Region. Với Cup/Region có một lúc League sáng trước, và khi JS lỗi hay bị chặn thì lỗi cũ "luôn sáng Season" quay lại. | Mở `/seasons/5/cup`: League nháy sáng rồi chuyển sang Cup. Tắt JS thì League sáng mãi. | Tính "section" ở server (vd `@ModelAttribute("navSection")` dựa trên loại season, hoặc đọc `data-competition`) và dùng `th:classappend` trên cả 3 link. Giữ JS làm dự phòng. Hoặc xóa điều kiện `startsWith('/seasons')` khỏi League để JS quyết định hoàn toàn. |
| Nit | `static/css/basketball.css:197` vs `static/css/pitchpulse.css:927,1030` | Maintainability | `.pp-sticky-head` đã có sẵn ở `pitchpulse.css` (`.pp-sticky-head thead th`, `.pp-scroll-y .pp-sticky-head th`) để ghim `<th>`. Lớp cùng tên nay còn bọc header trang (`position: sticky`). Hiện không có phần tử nào bị ảnh hưởng, vì nav không có `thead`/`th`. Grep `templates/` không thấy chỗ nào khác dùng. | Sau này ai gắn `class="pp-sticky-head"` lên `<table>` để ghim tiêu đề sẽ thấy cả bảng thành `position: sticky` + `z-index: 1030`. | Đổi tên lớp header trang thành `pp-site-head` (cả `layout.html:18` và `basketball.css:197`). |
| Nit | `templates/seasons/cup.html:67`, `seasons/show.html:138`, `seasons/cup.html:104` | Maintainability | Chữ nút trong HTML luôn là "Hide …". Khi collapse đang đóng (vd Cup đã sang KNOCKOUT), chữ đúng chỉ có sau khi `collapse-label.js` chạy. Trạng thái mở/đóng của "Round X of Y" không được nhớ khi bấm Previous/Next (trang tải lại, luôn mở). | Cup ở KNOCKOUT, nút ghi "Hide group stage" một thoáng rồi chuyển "Show group stage". Bấm Next sau khi đã Hide thì games mở lại. | Dùng `th:text` theo điều kiện cho chữ nút (như `aria-expanded`). Muốn nhớ trạng thái thì lưu `sessionStorage`, giống `tab-remember.js`. |
| Nit | `service/PostseasonService.java:460-468`, `templates/fragments/court-bracket.html:6` | Correctness (UX) | Hover preview chỉ có cho series `bestOf == 1` (Play-In, Region, trận hạng 3). Thẻ Cup knockout/Playoffs hiện là BO3/BO5 nên không còn preview, đúng như comment. Tuy vậy trước đây Cup hiển thị preview ở mọi thẻ và README:170 vẫn nói như vậy. | Rê chuột vào thẻ Finals của Cup (trước đây ra preview) không ra gì nữa. Phải bấm "Detail →". | Chấp nhận được. Nếu muốn, preview ván gần nhất của series đã chơi. Nếu giữ nguyên thì cập nhật README:170. |
| Nit | `static/css/pitchpulse.css:757-758` + `templates/seasons/new.html:61,81` | Correctness (cần xác minh trình duyệt) | `#team-selection-list` bị ép 5 cột cố định từ ≥1200px. Danh sách này nay nằm trong `col-lg-9` (≈75% bề rộng), nên mỗi thẻ hẹp hơn trước khoảng 25%. Badge có tên dài có thể bị cắt hoặc xuống dòng. | Viewport 1200–1300px: 5 thẻ mỗi thẻ ~150px. Tên đội dài như "Something United" bị cắt. | Xem bằng trình duyệt. Nếu chật thì dùng `repeat(auto-fill, minmax(150px, 1fr))` cho khoảng 1200–1500px, hoặc chỉ ép 5 cột từ `xxl`. |
| Nit | `templates/fragments/match-detail.html:39` | Correctness | Badge trọng tài dùng trực tiếp `badge(...)`, không có nhãn "deleted" như `teamTag` cho team đã xóa mềm (`Referee.deletedAt`). Referee bị xóa mềm vẫn hiện như referee đang hoạt động trong lịch sử. | Xóa mềm một trọng tài rồi mở chi tiết trận cũ: badge hiện bình thường, không phân biệt được. | Thêm `<span class="badge text-bg-light border ms-1" th:if="${d.referee().deletedAt != null}">deleted</span>`. |
| Nit | `src/main/resources/db/migration/V5__postseason.sql:1`, `V6__nba_cup.sql:2` | Maintainability | Comment đầu file vẫn ghi "best-of-7" và "best_of = 1". Đây là lịch sử đúng với thời điểm đó. | Nếu ai sửa lại comment này thì checksum Flyway đổi và `flyway validate` fail khi khởi động. | **Đừng sửa** hai file này. Ghi chú "chỉ là lịch sử" trong README nếu cần. |
| Nit | `static/js/collapse-label.js:10` | Maintainability | `btn.textContent = ...` ghi đè mọi phần tử con của nút. Đã nhắc ở review trước và vẫn còn. Giờ có thêm 3 nút dùng nó (roundSection ×2, groupStageSection). | Thêm icon vào nút sẽ bị xóa khi chạy. | Giữ nguyên nếu nút chỉ có chữ. Nếu không thì dùng `<span data-label>`. |

## 3. Đã kiểm và không thấy lỗi

### 3.1 Độ dài series (BO3 / BO5)

- `Series.java:150-157`. `hostsGame(5)` trả `true` cho ván 1, 2, 5. `hostsGame(3)` rơi vào nhánh `gameNo % 2 == 1`, nên ván 1 và 3 ở đội hạt giống tốt hơn. `hostsGame(7)` giữ 2-2-1-1-1. Series BO1 (Play-In, Region, trận hạng 3) vẫn ở đội tốt hơn.
- Series cũ trong DB (best_of 7 hoặc 1) vẫn chạy đúng vì `bestOf` lấy từ cột, không lấy từ hằng số.
- `PostseasonService.buildBracket` (dòng 143-178): conference stage, bán kết và Finals dùng `bestOf` truyền vào. Trận hạng 3 dùng `THIRD_PLACE_BEST_OF = 1`. `CupService:231` gọi với `CupPlanner.KNOCKOUT_BEST_OF`, còn `createPlayoffs` (dòng 134) gọi với `PLAYOFF_BEST_OF`. Region dùng `RegionBracketPlanner.BEST_OF = 1` qua code riêng.
- `playOut` (dòng 260-280) lặp đến khi có người thắng nên đúng với mọi độ dài. `advanceBracket` chỉ đọc `isComplete`/`getWinner`/`loser`, không giả định độ dài.
- `scoreText`/`previewIds` (dòng 459-490): series BO>1 trả `winsA–winsB` (rỗng khi chưa có ván), BO1 trả điểm ván đơn. Trận hạng 3 trong Cup là BO1 nên hiện điểm ván và có preview, cũng khớp `BracketView.Card` Javadoc.
- `BracketView` không phụ thuộc độ dài. Top 4/podium: `StatisticsService.podiums` đọc Finals + THIRD đã `findDecided`, nên không bị ảnh hưởng.
- `series.html:15-16`: `bestOf == 1` hiển thị "single game", ngược lại "best of N" và `series score`. Đúng cho BO3/BO5.
- Grep `src/test`: mọi test series truyền bestOf tường minh; không test nào phụ thuộc hằng số mới. Sẽ không vỡ khi đổi hằng số.
- `SeriesTest.bestOfFiveUsesTwoTwoOneAndBestOfThreeAlternates` đúng với cài đặt: BO5 = {T,T,F,F,T}, BO3 = {T,F,T}, `winsNeeded` 3 và 2.

### 3.2 Template và JS

- **`show.html`**: `#roundSection` (collapse `show`) bọc `.bb-scroll`. Số `<div>` mở/đóng khớp. Nút có `data-label-*` + `data-bs-target="#roundSection"` khớp selector của `collapse-label.js`. `#game-detail` nằm ngoài collapse nên hiện kể cả khi bảng bị ẩn.
- **`cup.html`**: `#roundSection` lồng trong `#groupStageSection`. `collapse-label.js` lọc `e.target === target`, nên sự kiện nổi bọt của collapse lồng không đổi nhầm nhãn nút cha. `th:attr="aria-expanded=${A or B}"` render `true`/`false`. `#game-detail` nằm trong `#groupStageSection` và section này mở khi `detailGameId != null`, nên neo `#game-detail` luôn thấy. Hai `div` mở/đóng khớp (dòng 69 đến 134).
- **`new.html`**: hai cột `col-lg-3` (cài đặt + nút) và `col-lg-9` (picker), cùng nằm trong một `.row` bên trong `<form>`. JS `grid.closest('#picker')` hợp lệ vì `#picker` bọc `#team-selection-list`. `document.querySelector('form')` trả form của season, vì `nav`/`flash` không có `<form>`, còn form modal nằm sau (trong footer). Nút "Create season" nằm trong form nên vẫn submit `teamIds`. Các id `teamCount`/`regionSelect` giữ nguyên nên `isRegion = !select` vẫn đúng.
- **`layout.html`**: `<div th:fragment="nav" class="pp-sticky-head">` bọc `.pp-ribbon` + `<nav data-nav-path>`. Các trang dùng `<nav th:replace="~{fragments/layout :: nav}">`, tức thay phần tử `nav` bằng `div`, hợp lệ. `data-nav-section` có trên League/Cup/Region. `nav-active.js` chỉ chạy khi path bắt đầu `/seasons`. Mọi trang season (`index`, `new`, `show`, `cup`, `region`, `postseason`, `series`) có `main[data-competition]`. `statistics/*` cũng có `main[data-competition]` nhưng JS bỏ qua vì path là `/statistics`.
- **CSS sticky**: `.pp-sticky-head` là con trực tiếp của `body`, không có tổ tiên nào `overflow: hidden`, nên sticky hoạt động. `z-index: 1030` nằm trên `.bb-scroll thead th` (z-index 2), nằm dưới `.bb-preview` (1080) và trên dropdown Bootstrap (1000, nằm trong cùng stacking context). `scroll-padding-top: 5.5rem` ≈ chiều cao ribbon + navbar một dòng; trên màn hình hẹp khi menu mở rộng thì hơi thiếu (không lỗi).
- **`match-detail.html:38-40`**: `<th:block th:if="${d.referee() != null}">` bọc `th:replace` badge, nhánh `none (neutral)` cho referee null. `Referee` có `@Getter` cho `name`, `color1`, `color2`, `color3`, `shirtType`; `ShirtType.getCssClass()` có ở `ShirtType.java:48` (fragment `badge` dùng `shirt.cssClass`). `MatchService.Detail` có `referee()` kiểu `Referee`. `badge(text, c1, c2, c3, shirt)` nhận 5 tham số, khớp lời gọi.
- **`statistics/*.html`**: `index.html` (8 bảng, 4 `.bb-scroll` bọc bảng có `table-responsive`, 4 bảng nhỏ bọc bằng `<div class="bb-scroll"><table>…</table></div>`), `season.html` (5 bảng), `head-to-head.html` (1 bảng). Mọi bảng đều nằm trong `.bb-scroll`. Số `<div>` mở/đóng khớp ở cả ba file (index 16/16, season 25/25, head-to-head 7/7; đếm thô bằng grep, không phải trình phân tích HTML). `data-sortable` ở bảng Region (index:147) không bị ảnh hưởng vì `table-sort.js` làm việc trên `<table>`, không phụ thuộc wrapper. `<th data-nosort>` giữ nguyên.
- **`basketball.css:192-198`**: `.bb-scroll` (`max-height: 26rem; overflow-y: auto`), `.bb-scroll > table { margin-bottom: 0 }`, `.bb-scroll thead th { position: sticky; top: 0 }`. Selector `> table` đúng với cả hai kiểu bọc (`.table-responsive.bb-scroll` và `div.bb-scroll > table`).
- Region (`region.html`) không đổi và vẫn BO1, vẫn có Play-In collapse + tab Winner/Lower.

## 4. Không kiểm được

- Chưa build, chưa chạy `mvn test`, nên "không lỗi compile" và "test xanh" là suy luận từ việc đọc mã. `Comparator.comparingInt(division).thenComparing(conference)` ở `SeasonService:204` được cho là suy luận kiểu đúng, nhưng chưa được trình biên dịch xác nhận.
- Chưa chạy giao diện. Mọi nhận xét về sticky header, `scroll-padding-top`, 5 cột trong `col-lg-9`, nháy nhãn collapse là suy luận từ CSS/JS, cần xem bằng trình duyệt.
- Chưa mô phỏng một mùa thật. Chưa đo ELO dao động khi series BO3/BO5 cộng dồn `elo.applyResult` mỗi ván (một series BO5 áp tối đa 5 lần), và cũng chưa đo tỉ lệ đội hạt giống thấp thắng series. Đây là hệ quả thiết kế, không phải lỗi.
- Chưa kiểm dữ liệu DB cũ: mùa đang dở với series `best_of` hỗn hợp (Play-In xong sang Playoffs sau khi đổi hằng số sẽ ra BO3, trong khi Cup đang chạy BO1 vẫn BO1). Logic không phụ thuộc, nhưng chưa quan sát thực tế.
- Phía `docs/` ngoài `postseason-review.md` (lịch sử) không rà thêm.
