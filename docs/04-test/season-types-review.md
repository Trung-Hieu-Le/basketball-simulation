# Review: season types (League/Cup/Region), ELO, soft delete, 4×3 conferences, court bracket

**Chưa build, chưa chạy test.** Máy không có Java/Maven/Docker. Mọi kết luận dưới đây dựa trên đọc code và trace tay. Review chạy bằng subagent chỉ-đọc, độc lập với người viết. **Phần Region (double elimination), Top ELO ở trang chủ và cột Champion chưa được subagent review** (viết sau báo cáo của nó); chỉ có người viết tự rà.

## Tóm tắt theo 5 chiều

| Chiều | Nhận xét |
|---|---|
| Correctness | Không thấy Blocker về compile, derived query, JPQL hay Thymeleaf. Bracket, Play-In, Cup, lịch single round robin, ELO một lần mỗi trận, soft delete đều trace đúng. Còn vài lỗi nhỏ (bảng dưới). |
| Security | Không có secret trong code/doc. Mọi POST đi qua form có `th:action`. Chưa thấy vấn đề mới. Một số POST thủ công trái loại season đã được chặn bằng kiểm tra loại. |
| Performance | `TeamLookupAdvice` gọi `teams.findAll()` mỗi request (có từ trước, chưa đo). Season tối đa 84 đội nên chấp nhận. |
| Maintainability | Hằng số ở đầu file, planner thuần tách khỏi service. `PostseasonService` giờ phục vụ cả Playoffs, Cup và Region (qua `playOut`, `scoreText`, `previewIds`). |
| Testability | Có test cho planner, lịch, ELO, soft delete, Cup, Region planner. Không có test service chạm DB (chưa có Testcontainers). |

**Kết luận:** chưa thể coi là xong cho tới khi `docker build --target test .` xanh và đã mở thử các trang bằng mắt.

## Phát hiện

| Mức | file:dòng | Chiều | Vấn đề | Kịch bản | Đề xuất | Trạng thái |
|---|---|---|---|---|---|---|
| Major (quy trình) | `V12__season_types_elo_soft_delete.sql:4-9` | Correctness | Migration `DELETE` toàn bộ dữ liệu season. | Chạy trên DB có dữ liệu thật thì mất hết, không hoàn tác. | Chỉ chạy khi DB là dữ liệu test (đã nêu rõ trong README). | Chấp nhận theo yêu cầu |
| Minor | `RegularSeasonService.lockActive` | Correctness | Không kiểm tra loại season. | POST tay `/seasons/{cupId}/simulate-round` làm Cup đang `ACTIVE` thành `REGULAR_COMPLETE`. | Ném lỗi nếu không phải LEAGUE. | **Đã sửa** |
| Minor (mới) | `PostseasonService.run` | Correctness | Không kiểm tra loại season; series phase REGION khác CUP nên bị coi là series postseason. | POST tay `/seasons/{regionId}/postseason/simulate-round` chạy các trận region sai luồng. | Ném lỗi nếu không phải LEAGUE. | **Đã sửa** |
| Minor | `seasons/show.html` | Correctness | Chú giải Play-In luôn hiện kể cả khi không có Play-In (dưới 48 đội). | League 24 hoặc 36 đội thấy chú giải thừa. | Chỉ hiện khi `teamCount >= 48`. | **Đã sửa** |
| Minor | `CupService.ranking` | Correctness | Tie-break thứ tư dùng ELO hiện tại, không phải ELO lúc cup diễn ra. | Hai đội hòa ba tiêu chí đầu: cờ wild-card hiển thị lại sau này có thể khác thực tế. | Lưu seed knockout (đã có `seedA/seedB`). | Chưa sửa (hiếm) |
| Minor | `StatisticsService.overview` (type null) | Correctness | Bảng W/L gộp cả league lẫn cup dù chữ ghi "never summed". | `/statistics` không có `type`. | Đổi câu chữ hoặc tách bảng. | **Đã sửa** (đổi câu chữ) |
| Minor | `StatisticsService.overview`, `byGuild` | Correctness | Hiện cả đội xóa mềm chưa có trận; guild cộng thành tích đội đã xóa. | Đội xóa mềm chưa chơi vẫn có hàng 0-0. | Lọc đội xóa không có game (cố ý giữ lịch sử). | Chưa sửa |
| Nit | `EloRatingService:30` | Maintainability | Javadoc nói làm tròn trên phần thắng, code làm tròn `homeChange`. | Chỉ lệch comment. | Sửa comment. | **Đã sửa** |
| Nit | `match-preview.js` | Correctness | Dùng `mouseout` nên preview nhấp nháy khi chuột đi qua phần tử con. | Rê chuột trong card bracket. | Dùng `mouseleave`. | **Đã sửa** (kiểm `relatedTarget`) |
| Nit | `basketball.css` | Maintainability | `bb-slot-team`, `bb-podium-wrap` chưa có style. | Chỉ hiển thị. | Thêm style nếu cần. | **Đã sửa** |

## Region (người viết tự rà, chưa có reviewer độc lập)

- Port topology của football; test `RegionBracketPlannerTest` kiểm: mỗi slot (trừ Winner round 1) được feed đúng một lần vào ô A và một lần vào ô B với K = 4, 8, 16, 32; số trận 14 (8 đội) và 6 (4 đội). Trace tay K = 4, 8, 16, 32 đều khớp, **nhưng chưa chạy**.
- Không có trận reset ở Grand Final (football mặc định cũng là 1 trận).
- `SeasonTeam.conference` bắt buộc không null nên Region lưu EAST / division 1 làm giá trị giữ chỗ; seed nằm ở cột mới `seed` (V13). Các trang nhóm theo conference không được dùng cho Region.
- Thống kê all-time cho Region dùng lại "slot huy chương Cup" của `StatisticsCalculator` (không thêm cột mới); trang `/statistics?type=REGION` tách riêng, không cộng vào League/Cup. Cột "Cup titles" của bảng Guild khi xem Region thực chất là danh hiệu Region.
- Tên enum `SeriesStage` dài tối đa 6 ký tự cho giá trị mới, nằm trong cột 12 ký tự; `series.phase` cột 10 ký tự chứa `REGION`.

## Không kiểm được

- Compile thật, khởi động Hibernate/Flyway, migration V12/V13 trên MySQL.
- Render Thymeleaf thật (đặc biệt `champions.get(s.id)` trong `seasons/index.html`, `region.html`, `new.html` với input số).
- JS (`match-preview.js`, `modal-form.js`), CSS và bố cục bracket.
- Chưa đo hiệu năng.
- Subagent không đọc kỹ: `TeamForm`, `RefereeInput`, `GuildController`, `RivalryController`, seed data V2/V10, test cũ.

## Tự phản biện

- Có thể báo nhầm: mục `StatisticsService` về đội xóa mềm là cố ý (giữ lịch sử).
- Vùng chưa nhìn kỹ: luồng Play-In → Winner round 1 của Region với số đội lẻ (ví dụ 5, 7, 9) chỉ trace tay bằng ví dụ 6 và 12 đội.
