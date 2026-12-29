# Review: UI (court CSS, Play-In/tabs, Statistics) + chỉnh engine + StatContribution

Phương pháp: `sdlc-review` (5 chiều). Reviewer chỉ đọc, không sửa code. Chưa build/chạy gì (không có JDK/Docker), mọi kết luận về compile/Thymeleaf/JS/CSS đều rút ra từ việc đọc mã.

## 1. Tóm tắt

| Chiều | Điểm | Ghi chú |
|---|---|---|
| Correctness (30) | 27 | Không thấy lỗi compile. Hằng số engine chỉ đổi giá trị, không đổi thứ tự gọi RNG. Chưa chạy nên chưa đo được tỉ lệ thắng thật. |
| Security (25) | 24 | Chỉ có `th:text`/`th:attr` với dữ liệu server. JS dùng `sessionStorage` cho selector tab nhưng dùng trong `querySelector` có bao dấu nháy (chỉ ảnh hưởng chính người dùng). Không thấy `th:utext`. |
| Performance (15) | 14 | Trang Statistics "all types" gọi thêm một `overview(REGION)` mỗi request. |
| Maintainability (15) | 12 | Cùng một comparator division-major lặp ở 3 nơi; vài quy tắc CSS thừa hoặc không khớp. |
| Testability (15) | 10 | Không có test cho trọng số mới (tách turnover, referee giảm nửa). Không có test web/template. Chưa có số đo Java cho các hằng mới. |
| **Tổng** | **87/100** | |

**Verdict: Approve with minor changes.** Không có Blocker hay Major. Rủi ro chính là chưa build, nên phải chạy `mvn test` và `scripts/stat-contribution.sh` trước khi tin các con số trong README.

## 2. Findings

| Mức | file:dòng | Chiều | Vấn đề | Kịch bản gây lỗi cụ thể | Đề xuất sửa |
|---|---|---|---|---|---|
| Minor | `templates/seasons/region.html:~38` + `static/css/basketball.css:170,187` | Maintainability | Quy tắc style tiêu đề là `.bb-region-band > h2` (selector con trực tiếp). Tiêu đề "Play-In" nay nằm trong `.bb-section-head` nên không khớp, còn "Grand Final" thì khớp. | Mở trang Region: "Play-In" hiện chữ thường, to, đen. "Grand Final" hiện chữ hoa, nhỏ, màu accent. Hai band cạnh nhau không đồng nhất. | Đổi thành `.bb-region-band h2` hoặc thêm `.bb-section-head > h2` cùng kiểu chữ. |
| Minor | `service/SeasonService.java:210`, `RegularSeasonService.java:202`, `CupService.java:318` | Maintainability | Cùng comparator "division, rồi conference" lặp 3 lần với 3 kiểu dữ liệu. Compile được: `comparingInt(SeasonTeam::getDivision)` là method-ref chính xác nên suy luận T đúng, `Conference` là enum nên `thenComparing` hợp lệ. | Sau này đổi thứ tự hiển thị (vd conference-major) ở một nơi quên hai nơi kia, grid Teams/Standings/Cup lệch nhau. | Tách `static Comparator` hoặc hàm `groupOrder(Conference, int)` trong `SeasonService`, dùng chung. |
| Minor | `engine/MatchEngine.java:38-75`, `test/.../EngineCalibrationTest.java:73`, `MatchEngineTest.java:76` | Testability / Correctness | Các hằng mới chưa được đo bằng Java (README tự ghi "chưa chạy lại bằng Java"). Phân tích bằng tay cho thấy các ngưỡng test vẫn khả thi (xem mục 3), nhưng không chắc chắn. | Đội +10 có thể ra ngoài 58–74%. Khi đó `aTenPointRatingEdgeIsWorthRoughlyTwoThirdsOfGames` đỏ. Biên 1 pp là đủ để trượt. | Chạy `mvn test` và `scripts/stat-contribution.sh`. Thêm test dùng `ENGINE` kiểm: đội trung bình có turnover ≈ 13.5 và mono-stat slope nằm trong 0,8–1,3× trung bình. |
| Minor | `README.md:207` | Maintainability (tài liệu) | README nêu "+10 thắng khoảng 65%", "75 thắng 35 khoảng 95%", "tất cả trong 0,89–1,23×". Các số này lấy từ bản port Node và đo trước một số thay đổi, không phải Java hiện tại. | Người đọc tin vào số liệu, nhưng khi chạy `stat-contribution.sh` ra số khác thì không biết số nào đúng. | Sau khi chạy Java, cập nhật số hoặc ghi rõ "ước lượng từ port Node". |
| Minor | `README.md:156` | Maintainability (tài liệu) | Dòng "Trang postseason chia tầng bằng tiêu đề + `<hr>`: Play-In, rồi sân…" chưa nói Play-In nay nằm trong collapse (mục 139 đã nói). | Đọc lẫn lộn giữa hai đoạn. | Thêm "(Play-In có nút Show/Hide)" hoặc xóa một chỗ. |
| Minor | `web/StatisticsController.java:30` | Performance | Mỗi lần mở `/statistics` (all types) gọi thêm `overview(REGION)`, vốn gom team, game, series. Hiện cũng gọi cả khi chưa có mùa Region nào. | Dữ liệu lớn (nhiều mùa) làm trang chậm gấp đôi một phần. | Chấp nhận được. Nếu chậm thì chỉ tính khi tồn tại mùa Region, hoặc cache. |
| Minor | `scripts/stat-contribution.sh:14-19` (cần xác minh) | Correctness | Trên Git Bash/Windows, `-w /workspace` và `-v` có thể bị MSYS đổi đường dẫn. Cùng mẫu với `scripts/mvn.sh` nên nếu `mvn.sh` chạy được thì script này cũng chạy được. | Chạy trên Windows báo lỗi `invalid working directory`. | Nếu xảy ra, thêm `MSYS_NO_PATHCONV=1` trước `docker run` (cả hai script). |
| Nit | `scripts/StatContribution.java:243-245,49` | Correctness | `Integer.parseInt` ném `NumberFormatException` (stack trace) khi đối số không phải số. `toUpperCase()` phụ thuộc locale (Turkish `i`). | `stat-contribution.sh abc` in stack trace thay vì Usage. | Bắt `NumberFormatException` in Usage, `toUpperCase(Locale.ROOT)`. |
| Nit | `static/css/basketball.css:120,133` | Maintainability | `color: var(--bb-court-line)` trên `.bb-court` không được phần tử nào dùng (con đã đặt lại `color`). `.bb-half.is-right { flex-direction: row }` trùng mặc định. | Không lỗi, chỉ gây nhiễu. | Xóa hai quy tắc. |
| Nit | `static/css/basketball.css:123-130` | Correctness | Hoop `<span>` (z-index 0) nằm trước `::after` trong thứ tự vẽ nên vùng sơn 12% alpha phủ lên hoop bên phải. Hai hoop không đối xứng về màu. | Gần như không thấy (alpha thấp), có thể hoop bên phải nhạt hơn một chút. | `z-index: 0` cho cả pseudo-element, hoặc cho hoop `z-index: 1`. Cần xem trên trình duyệt. |
| Nit | `static/js/tab-remember.js:14-20` | Correctness | Khôi phục tab bằng `.show()` sau khi trang đã render nên tab Winner nháy rồi chuyển sang Lower (có hiệu ứng `fade`). Listener `shown.bs.tab` đăng ký sau `show()` nhưng sự kiện async nên vẫn ghi được. | Sau khi bấm Play ở tab Lower, trang tải lại hiện Winner một thoáng. | Chấp nhận được. Muốn mượt thì thêm `data-bs-toggle` không fade hoặc đặt class active sớm bằng script inline. |
| Nit | `static/js/collapse-label.js:7` | Maintainability | `btn.textContent` ghi đè mọi phần tử con của nút (icon/span). Hiện nút chỉ có chữ nên chưa lỗi. | Nếu sau này thêm icon vào nút sẽ mất. | Ghi chú trong comment hoặc dùng `<span data-label>`. |

## 3. Chi tiết các mục được yêu cầu kiểm

### 3.1 Template / CSS
- Đếm thẻ mở/đóng (`div`, `section`, `table`, `th:block`, `tbody`, `tr`) trong `region.html`, `postseason.html`, `cup.html`, `statistics/index.html`, `teams/form.html`, `referees/form.html`, `court-bracket.html`: cân bằng. Đây là kiểm tra thô, không phải trình phân tích HTML.
- `region.html`: `th:classappend="${...} ? 'show'"` hợp lệ (nhánh else bỏ trống). `th:attr="aria-expanded=${bool}"` hiển thị `true`/`false` vì `aria-expanded` không phải thuộc tính boolean của Thymeleaf. Nút ban đầu ghi "Hide Play-In" nhưng `collapse-label.js` đặt lại đúng theo `.show` khi tải. Các `id` (`playInSection`, `winner-bracket`, `lower-bracket`, `winner-tab`, `lower-tab`) không trùng trong một trang. `view.playIn()` là `List<Column>` (RegionService.java:67) nên `col.cards()` đúng.
- `postseason.html`: `view.playIn()` là `Map`, dùng `#maps.isEmpty` và `entry.key/value` đúng. `cup.html`: `detailGameId` thiếu trong model thì SpEL trả `null`, không lỗi. Mở collapse khi `detailGameId != null` nên neo `#game-detail` vẫn thấy.
- `statistics/index.html` + controller: `regionOverview`, `regionTeams` có trong model khi `t == null`. `Overview` có `champions/cupBoard/teamsById/teamsByName` (StatisticsService.java:39-41). `teamsByName().get(...)` trả null nếu đội bị xóa hoàn toàn khỏi bảng: cùng rủi ro với bảng đã có sẵn (không phải hồi quy).
- CSS court thuần: `.bb-court` dùng gradient làm đường giữa sân, `::before/::after` làm vùng sơn, `.bb-half/.bb-centre` có `z-index:1` nên nằm trên. `.bb-card::after` (đường nối) bị ẩn trong `.bb-playin-grid`. Không thấy lỗi cú pháp CSS. Hiển thị thực tế cần xem bằng trình duyệt.
- `.bb-scroll thead th { position: sticky }` đi cùng `.table-responsive` (cùng một phần tử cuộn) nên sticky hoạt động. `th.is-sortable` (table-sort.js) không xung đột.

### 3.2 JS
- `layout.html:138-144`: `bootstrap.bundle.min.js` nạp trước `collapse-label.js` và `tab-remember.js`; cả hai chờ `DOMContentLoaded` và `tab-remember` còn kiểm `window.bootstrap`.
- `collapse-label.js`: sự kiện `shown/hidden.bs.collapse` nổi bọt nên kiểm `e.target === target` là đúng (tránh collapse lồng nhau). Selector `[data-label-show][data-label-hide][data-bs-target]` khớp cả ba template.
- `tab-remember.js`: `sessionStorage` bọc `try/catch`. Khóa theo `region-<seasonId>` nên không lẫn giữa các mùa. Nếu giá trị lưu không còn nút khớp thì `btn` null và bỏ qua.

### 3.3 Java
- Comparator compile: `Comparator.comparingInt(SeasonTeam::getDivision).thenComparing(SeasonTeam::getConference)` ổn (`@Getter` Lombok trên `SeasonTeam`, `Conference` enum). `Row::division`, `Row::conference` là accessor của record. `Collections.sort` ổn định nên thứ hạng trong nhóm được giữ.
- Phụ thuộc thứ tự cũ: grep `groupedTeams` và `standings(` trong `src/test` và `templates`: không test nào dùng. Template `seasons/show.html:110` và `cup.html` chỉ lặp theo `entry`. `CupService.java:105` vẫn tạo game theo conference-major nhưng chỉ ảnh hưởng thứ tự lưu DB, không ảnh hưởng hiển thị.

### 3.4 Engine
- `grep TURNOVER_RATING_WEIGHT`: chỉ còn trong README:207 (nhắc lịch sử). Không còn trong `src`.
- RNG: các thay đổi chỉ là hằng số và công thức tính xác suất, không thêm/bớt lệnh `rng.next*`; khớp yêu cầu "thứ tự gọi RNG không đổi". Tuy vậy, kết quả từng seed vẫn khác trước (xác suất đổi). Hệ quả: các trận đã lưu bị "chạy lại" ở trang chi tiết sẽ khác. README đã nói chi tiết trận được chạy lại từ seed, nên cần xác minh có cơ chế phát hiện lệch (README:174 nói có cảnh báo khi chỉ số đổi, nhưng không nhắc đổi hằng engine).
- Turnover: ở rating 50 cả hai thành phần bằng 0 nên trung bình giữ 0.125. Cực trị (offence 1, defence 100 đối lập) nằm trong 0.068..0.181, không chạm clamp 0.06/0.22. Dấu đúng (phòng thủ cao tăng turnover, tấn công cao giảm).
- Test (lập luận, chưa chạy):
  - `averageTeamsLookLikeTheNba`: đội trung bình không đổi ở turnover, discipline (hệ số 1.0), offensive rebound base (đổi weight không ảnh hưởng tại 50). Ngưỡng rộng nên khó vỡ.
  - `aTenPointRatingEdgeIsWorthRoughlyTwoThirdsOfGames` (58–74%): turnover tăng nhẹ lợi cho đội mạnh, discipline giảm, rebound tăng. Tổng hiệu ứng gần như bù nhau theo README. Đây là test rủi ro nhất vì biên hẹp.
  - `strongerTeamWinsMostGames` (>80%, 75 vs 35): README nói ~95%, còn dư.
  - `homeCourtIsAtMostASmallEdge` (45–62%): không đổi.
  - `strictRefereeCallsMoreFoulsThanLenientOne`: hệ số strict 1.0815 và lenient 0.9215 (chênh ~17%), 300 trận cùng seed: dư nhiều so với nhiễu.
  - `defaultRefereeStatsAreExactlyNeutral`, `refereeFactorsStayWithinTheirClamp`: tham chiếu hằng nên tự theo giá trị mới. Cực trị 1.0815/0.9215 thì clamp 0.88–1.12 không bị chạm (điều này nghĩa là clamp chỉ có tác dụng với jitter ở consistency 0; vẫn đúng).
  - `RivalryTest`: so sánh tương đối, rivalry giữ nguyên (0.06/0.03), không phụ thuộc referee.

### 3.5 `StatContribution.java` / `stat-contribution.sh`
- API khớp: `MatchEngine.simulate(TeamRatings, TeamRatings, MatchContext, long)`, `MatchResult.isHomeWin()`, `MetaModifiers.of(SeasonMeta)`, `SeasonMeta.getDisplayName()`, `TeamRatings` 9 tham số (tên + 8 chỉ số), tất cả `public`. `MatchEngine` không có trạng thái chung (`SplittableRandom` cục bộ) nên `parallel()` an toàn. `i` truyền vào `long seed` là chuyển rộng hợp lệ. Lambda chỉ bắt biến effectively-final.
- Java 21 chạy file đơn: `java -cp target/classes scripts/StatContribution.java` hợp lệ (lớp ở package không tên). `record Result` lồng trong lớp `private` hợp lệ. Biến `meta` trong vòng `for` ở khối `if` không xung đột với `SeasonMeta meta` khai báo sau.
- `sh -c '…"$@"' sh "$@"` truyền đúng đối số. File không có CRLF. Quyền thực thi có.
- Trường hợp biên: `tiers` luôn chứa `baseline` nên `baseIdx` không bằng -1. Lệnh `System.exit(2)` rồi `return` hợp lệ.

## 4. Không kiểm được
- Biên dịch (javac/Lombok), `mvn test`, Flyway: chưa chạy.
- Hiển thị thật của court CSS, sticky header, collapse/tab, trên trình duyệt thật và viewport nhỏ.
- Tỉ lệ thắng thật của đội +10 và độ đóng góp 8 chỉ số với hằng mới (cần `scripts/stat-contribution.sh` và `EngineCalibrationTest`).
- Hành vi `-w /workspace` của Git Bash trên Windows (xem Minor về MSYS).
- Việc trang chi tiết trận (chạy lại từ seed) có báo lệch sau khi đổi hằng engine hay không (README:174 chỉ nói về chỉ số đội/trọng tài/rivalry).
- Kiểm cân bằng thẻ HTML bằng đếm chuỗi, không phải parser; không thấy lỗi nhưng không chắc tuyệt đối.
