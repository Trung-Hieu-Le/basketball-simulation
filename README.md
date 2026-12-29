# Basketball Simulation

Mô phỏng bóng rổ **cấp đội** (không có cầu thủ), thể thức lấy cảm hứng từ NBA. Cùng ý tưởng với `football-simulation`, nhưng là dự án riêng viết bằng **Java 21 + Spring Boot 3.3 + Thymeleaf + MySQL 8**, build và chạy hoàn toàn trong **Docker** (máy không cần cài Java, Maven hay MySQL).

> **Trạng thái:** đây là *khung dự án* (giai đoạn 1). Đã có CRUD, engine mô phỏng một trận và tạo season. Chưa có lịch thi đấu, bảng xếp hạng, playoff. Xem mục [Lộ trình](#lộ-trình).

---

## 1. Chạy nhanh

Yêu cầu: **Docker Desktop** (Docker Compose **2.20 trở lên**, vì `docker-compose.yml` ở thư mục gốc dùng `include`). Cách tổ chức Docker theo `bank_project`: cấu hình thật nằm ở `deploy/compose/`, app chạy bằng user không phải root, cổng chỉ mở trên `127.0.0.1`, có healthcheck.

```powershell
# 1. Tạo file cấu hình (sửa các giá trị CHANGE_ME thành mật khẩu của bạn)
Copy-Item .env.example .env

# 2. Build và chạy app + MySQL
docker compose up --build
```

Lần đầu mất vài phút vì Maven tải thư viện. Khi thấy `Started BasketballSimulationApplication`, mở:

**http://localhost:8080**

Linux/macOS: thay `Copy-Item` bằng `cp .env.example .env`.

| Việc | Lệnh |
|---|---|
| Chạy nền | `docker compose up --build -d` |
| Xem log app | `docker compose logs -f app` |
| Dừng (giữ dữ liệu) | `docker compose down` |
| Dừng và **xóa sạch DB** | `docker compose down -v` |
| Build lại sau khi sửa code | `docker compose up --build` |

Nếu không muốn dùng file ở thư mục gốc, chạy thẳng file thật:
`docker compose --env-file .env -f deploy/compose/docker-compose.yml up --build`.

MySQL cũng mở ra máy bạn ở cổng **3307** (không phải 3306, để khỏi đụng MySQL của XAMPP): host `127.0.0.1`, port `3307` (đổi bằng `DB_PORT`), user/password trong `.env`. Web mặc định ở cổng 8080 (đổi bằng `APP_PORT`).

### Chạy test (trong Docker)

```powershell
docker build --target test .
```

Lệnh này chạy `mvn test` (test engine và test chia đội) và báo lỗi nếu có. Không cần DB.

Muốn chạy Maven lệnh khác (không cần JDK cục bộ), dùng script giống bank_project (Git Bash/Linux/macOS, cần Docker): `scripts/mvn.sh test`, `scripts/mvn.sh -DskipTests package`. Thư viện được cache ở `~/.m2/docker-cache`.

Kiểm tra độ đồng đều của 8 chỉ số: `scripts/stat-contribution.sh [số_trận] [baseline] [min] [max] [meta|ALL] [step]` (mặc định 4000 trận, baseline 50, quét 20..90). Mỗi lần chỉ đổi một rating, đấu với đội toàn-baseline, in win%, độ dốc (pp/điểm), % đóng góp và gợi ý hệ số cân bằng; chỉ đọc, không sửa engine (`scripts/StatContribution.java`).

---

## 2. Cấu hình

Mọi bí mật đi qua biến môi trường, **không** có mật khẩu trong code. `.env` đã nằm trong `.gitignore`.

| Biến (`.env`) | Ý nghĩa |
|---|---|
| `DB_NAME` | Tên database (mặc định `basketball`) |
| `DB_USER`, `DB_PASSWORD` | Tài khoản app dùng để kết nối. **Bắt buộc đặt** `DB_PASSWORD` |
| `DB_ROOT_PASSWORD` | Mật khẩu root của MySQL trong container. **Bắt buộc đặt** |
| `DB_PORT` | Cổng MySQL mở ra máy (mặc định 3307) |
| `APP_PORT` | Cổng web (mặc định 8080) |

Schema do **Flyway** quản lý (`src/main/resources/db/migration`). Lần chạy đầu tự tạo bảng và nạp dữ liệu mẫu hư cấu: 6 region, 92 đội, 3 trọng tài (V2 có 12 đội mẫu; V10 thay bằng 92 đội lấy từ football-simulation: cùng tên, màu, kiểu áo, region; 4 đội dùng kiểu áo CARBON của football không có trong shirt.css nên đổi thành SOLID; chỉ số suy ra từ chỉ số bóng đá, thang 35–88). Hibernate chỉ đọc/ghi dữ liệu, không tự sửa schema (`ddl-auto: none`).

---

## 3. Quy tắc và quyết định thiết kế

| Chủ đề | Quyết định |
|---|---|
| Mô hình | **Cấp đội**: mỗi đội có 8 chỉ số (1–100, 50 là trung bình): `insideScoring`, `outsideShooting`, `playmaking`, `ballSecurity`, `rebounding`, `perimeterDefense`, `interiorDefense`, `discipline`. Không có cầu thủ |
| Đội và trọng tài (ảnh hưởng của trọng tài đã giảm một nửa: tối đa ±5% xác suất lỗi từ độ nghiêm, kẹp 0,88–1,12; `MatchContext`) | Hư cấu. Có trang thêm, sửa, xóa **Teams**, **Regions**, **Referees** |
| Trọng tài | **1 trọng tài đại diện** mỗi trận (không phải tổ 3 người), 4 chỉ số 0–10: `strictness`, `advantage`, `consistency`, `technicalTendency`. 5 là trung tính. Ảnh hưởng đối xứng cho cả hai đội |
| Lợi thế sân nhà | Rất nhỏ: ±0,1% xác suất ném trúng (`HOME_EDGE`, trước là 0,5%); hai đội ngang nhau thì đội nhà thắng khoảng 51% (trước ~54,6%, ước lượng từ bản port Node). Ngoài ra, ở series đội hạt giống tốt hơn được đá nhiều ván sân nhà hơn |
| Cấu trúc league | 2 Conference × 3 Division, nên **số đội phải chia hết cho 6** (không cố định 30). Lấy N đội mạnh nhất rồi chia theo kiểu "rắn" để 6 nhóm cân bằng |
| Thời gian | 4 hiệp, mỗi đội 25 lượt tấn công mỗi hiệp (khoảng 100 lượt/trận). Hòa thì đấu hiệp phụ (10 lượt/đội), lặp lại đến khi phân thắng bại |
| Hằng số | Mọi hệ số nằm ở **đầu file**: `MatchEngine` (engine) và `MatchContext` (trọng tài) |

### Lỗi và ném phạt (vì không có cầu thủ)

Không có "cầu thủ đủ 6 lỗi bị loại". Thay vào đó mọi lỗi đều quy về **hình phạt ở cấp đội**:

| Tình huống | Hình phạt |
|---|---|
| Lỗi khi đang ném 2 điểm | 2 quả ném phạt. Nếu bóng vẫn vào thì tính điểm và thêm **1** quả (and-one) |
| Lỗi khi đang ném 3 điểm | 3 quả ném phạt. Nếu vào thì 3 điểm và thêm 1 quả |
| Lỗi không trong pha ném, khi đội phòng ngự đã quá **4 lỗi trong hiệp** (từ lỗi thứ 5, "bonus") | 2 quả ném phạt |
| Lỗi không trong pha ném, còn dưới ngưỡng bonus | Không ném phạt, chỉ ném biên, lượt tấn công tiếp tục |
| Lỗi kỹ thuật | 1 quả ném phạt, đội tấn công giữ bóng |
| Quả ném phạt cuối trượt | Tranh bóng bật bảng như một cú ném trượt |

Số lỗi của đội tính lại từ 0 ở đầu mỗi hiệp và mỗi hiệp phụ. Ngưỡng và số quả nằm ở `BONUS_FOUL_LIMIT`, `BONUS_FREE_THROWS`, `FREE_THROWS_*` trong `MatchEngine`.

### Một lượt tấn công

```
lỗi kỹ thuật? -> mất bóng? -> lỗi không ném (bonus hoặc ném biên)
  -> chọn ném 2 hay 3 điểm -> lỗi khi ném? (ném phạt) -> vào / trượt -> bật bảng
```

Cùng seed và cùng đầu vào cho ra cùng một trận (`SplittableRandom`).

### Loại season: League, Cup và Region

Từ migration `V12`, mỗi season có một **loại** (`seasons.type`): **LEAGUE** (mùa thường + Play-In + Playoffs) hoặc **CUP** (vòng bảng + knock-out, không có mùa thường). Hai loại tách riêng giống football: menu **League** (Seasons, All-time Statistics), menu **Cup** (Seasons, All-time Statistics), menu **Statistics** (all-time mọi loại, League và Cup nằm ở hai cột riêng, không cộng gộp). Danh sách season của mỗi loại có nút **Delete All Seasons** (hộp xác nhận, chỉ xóa season thuộc loại đó, giống `POST /seasons/destroy-all` của football). Xóa season **không hoàn ELO**.

### Cấu trúc: 4 conference × 3 division, chia theo ELO

- 4 conference **EAST, WEST, NORTH, SOUTH**, mỗi conference 3 division = **12 nhóm**. Số đội là bội của 12, tối thiểu **24** (2 đội/division), tối đa **84**; dropdown: 24, 36, 48, 60, 72, 84 (không vượt số đội đang hoạt động).
- Chia nhóm theo **ELO** (không dùng `overall()` cố định): lấy N đội (chọn tay, hoặc N đội ELO cao nhất; hòa ELO thì xét `overall()` rồi tên), xếp ELO giảm dần rồi **snake** qua 12 nhóm theo thứ tự EAST D1–D3, WEST D1–D3, NORTH D1–D3, SOUTH D1–D3. Áp dụng cho cả League và Cup.
- **ELO** (`teams.elo`, mặc định 1000): `EloRatingService` dùng K = 28 và công thức như football (`K × (kết quả − kỳ vọng)`, không có thưởng cách biệt điểm). Cập nhật **một lần cho mỗi trận đã đá** (mùa thường, Play-In, playoffs, trận hạng 3, cup), cùng transaction với kết quả. ELO **không** đi vào `MatchEngine`, nên replay không đổi. Nút **Reset ELO** ở trang Teams đặt mọi đội (kể cả đã xóa) về 1000 (`POST /teams/reset-elo`).

### Soft delete đội và trọng tài

Xóa Team/Referee chỉ đặt `deleted_at` (`V12`). Trang danh sách có checkbox **Show deleted** (`?show_deleted=1`, chỉ hiện bản ghi đã xóa kèm nút **Restore**). Bản ghi đã xóa không xuất hiện ở form tạo season, picker (rivalry, guild), dropdown Quick match/Head-to-head, và không được chọn làm trọng tài khi sinh lịch; vẫn hiện trong dữ liệu lịch sử (kèm nhãn "deleted"). Tên trùng với bản ghi đã xóa thì báo "hãy Restore" (tên là duy nhất). Region chỉ xóa được khi không còn đội nào (tính cả đội đã xóa). Không dùng `@SQLRestriction` (nó lọc cả quan hệ ManyToOne của Game/Series); repository có các hàm `...DeletedAtIsNull` tường minh.

**Khác prompt (cố ý):** rivalry/guild vẫn tính hiệu ứng cho đội đã xóa khi *chạy lại* trận cũ, vì bỏ qua sẽ làm replay lệch tỉ số đã lưu. Đội đã xóa không còn nằm trong season mới nên không ảnh hưởng trận mới.

### Regular Season (League)

Trang `/seasons/{id}`: nút **Generate schedule** (cần ít nhất 1 trọng tài), sau đó **Simulate next round** và **Simulate all**. Trạng thái: `SETUP` → `ACTIVE` (đã có lịch) → `REGULAR_COMPLETE` (mọi trận đã đá) → Play-In/Playoffs → `COMPLETED`.

- **Lịch: vòng tròn MỘT lượt trong conference.** Mỗi đội gặp mỗi đội cùng conference đúng 1 trận (không phân biệt division) và không gặp conference khác. `n = N/4` đội/conference nên mỗi đội đá `n − 1` trận:

  | N | trận/đội | tổng |
  |---|---|---|
  | 24 | 5 | 60 |
  | 36 | 8 | 144 |
  | 48 | 11 | 264 |
  | 60 | 14 | 420 |
  | 72 | 17 | 612 |
  | 84 | 20 | 840 |

  Mỗi đội ≤ 1 trận/vòng (n lẻ thì mỗi vòng một đội nghỉ), số trận sân nhà chênh nhau ≤ 1. Vòng r của cả 4 conference đá cùng lúc. Division chỉ dùng để chia nhóm và cho Cup.
- **Trọng tài và seed** gán ngẫu nhiên lúc sinh lịch (độc lập với đội), lưu ở `games`, nên mỗi trận chạy lại được y hệt.
- **Simulate all** chạy theo lô: mỗi vòng một transaction (và một lần khóa season), thay vì một transaction khổng lồ. Chỉ áp dụng cho vòng bảng/mùa thường: Cup "Simulate all" dừng khi vòng bảng xong; Play-In/Playoffs/Cup knockout/Region chơi từng series bằng nút **Play**. Bảng Teams có sắp xếp theo cột (`static/js/table-sort.js`, thuộc tính `data-sortable`). Play-In (Season/Region) và vòng bảng Cup có nút Show/Hide (`collapse-label.js`); Region chia nhánh Winner/Lower bằng tab (nhớ tab đang mở, `tab-remember.js`); sân Playoffs/Cup vẽ bằng CSS (không dùng ảnh cố định); danh sách trận của vòng đang xem (Season/Cup) cuộn dọc trong khung cố định và có nút Show/Hide; mọi bảng ở trang Statistics cuộn dọc (`bb-scroll`); header dính trên cùng và menu League/Cup/Region sáng đúng loại season (`nav-active.js`); trang tạo season chia 2 cột (thông tin season col-3, chọn đội col-9); trang chi tiết trận hiện badge trọng tài (màu + kiểu áo); trang Statistics "all types" có thêm mục Region.
- **Bảng xếp hạng** tính từ các trận đã đá (không lưu): bảng theo **conference** (đây là thứ tự hạt giống) và bảng theo division (thu gọn). Thứ tự: số thắng, hiệu số điểm, tổng điểm ghi, tên. Khi mùa thường xong, bảng conference tô nền xanh đội vào Playoffs (`--bb-qualified-bg`), xanh vàng nhạt đội vào Play-In (`--bb-playin-bg`), có chú giải và đường `<hr>` nét đứt giữa các tầng (màu là biến CSS ở `basketball.css`).
- **Đồng thời:** mọi thao tác ghi khóa dòng season (`SELECT ... FOR UPDATE`); nút "Simulate next round" gửi kèm số vòng gợi ý nên bấm đúp không bỏ qua một vòng.

### Play-In và Playoffs (League)

Trang `/seasons/{id}/postseason`. Với mỗi conference có n đội (`n = N/4`):

| n | Vào playoffs | Play-In | Cây trong conference |
|---|---|---|---|
| < 12 (N = 24…44) | 4 đội | không | 1v4, 2v3 → chung kết conference |
| ≥ 12 (N = 48…84) | 8 đội (hạng 1–6 vào thẳng) | **có**, hạng 7–10 kiểu NBA | 1v8, 4v5, 2v7, 3v6 → bán kết → chung kết conference |

- **Play-In (n ≥ 12):** 7v8 (thắng = hạt giống 7), 9v10 (thua bị loại); thua 7v8 gặp thắng 9v10, thắng = hạt giống 8. Trận đơn, hạt giống cao hơn làm chủ nhà.
- **Giai đoạn cuối chung cho 4 conference:** 4 nhà vô địch conference → bán kết chéo **EAST v WEST** và **NORTH v SOUTH** (cố định, không đổi theo thành tích) → **Finals**; hai đội thua bán kết đá **một trận tranh hạng 3** (trận đơn). Sân nhà các vòng chéo conference theo thành tích mùa thường (vì hạt giống ở hai conference không so sánh được).
- Series playoffs best-of-3 (hằng số `PLAYOFF_BEST_OF` ở đầu `PostseasonPlanner`; Cup knockout best-of-5 qua `CupPlanner.KNOCKOUT_BEST_OF`; Region vẫn best-of-1). Chủ nhà: best-of-3 luân phiên (ván 1, 3 ở đội hạt giống tốt hơn), best-of-5 theo 2-2-1, best-of-7 vẫn 2-2-1-1-1. Season đã tạo giữ nguyên `best_of` đã lưu.
- **Top 4** của season: hạng 1 = thắng Finals, hạng 2 = thua Finals, hạng 3 = thắng trận hạng 3, hạng 4 = thua trận hạng 3. `StatisticsCalculator` tính từ Finals và trận hạng 3 (cột `series.stage` = `FINAL`/`THIRD`, không có cột lưu thứ hạng), chỉ khi season `COMPLETED`. Hiện ở khối **Final standings** trên trang season/postseason/cup và đầu trang thống kê của season.
- Trang postseason chia tầng bằng tiêu đề + `<hr>`: Play-In (có nút **Show/Hide Play-In**, tự mở khi đang đánh Play-In và thu gọn khi xong), rồi sân bóng rổ chứa toàn bộ bracket.

### Cup (loại season CUP)

Season loại CUP không có mùa thường: tạo xong là có thể **Start the cup** (trang `/seasons/{id}/cup`, cần ≥ 24 đội và ít nhất 1 trọng tài). Trạng thái `cup_status`: `NOT_STARTED → GROUP_STAGE → KNOCKOUT → COMPLETED`.

- **Vòng bảng:** 12 bảng theo division, vòng tròn một lượt (N = 24 thì mỗi bảng 1 trận). Xếp hạng cup: thắng, hiệu số, điểm ghi, **ELO**, tên.
- **Vào knock-out:** mỗi conference đúng **4 đội** = 3 nhất bảng + 1 wild card (đội nhì bảng tốt nhất của conference), hạt giống 1–4 theo thành tích vòng bảng. Bảng vòng bảng tô nền xanh nhất bảng, vàng nhạt wild card.
- **Knock-out best-of-5:** bán kết conference (1v4, 2v3) → chung kết conference → bán kết chéo EAST–WEST / NORTH–SOUTH → Final + trận hạng 3. Dùng lại bảng `series` với `phase = CUP`, `best_of = 5` (trận hạng 3 vẫn một trận).
- **Logic chung / khác với Playoffs:** bracket, chọn đội thắng, đưa đội thắng/thua sang vòng sau và trận hạng 3 là **một đoạn code** (`PostseasonService.buildBracket/advanceBracket`) và một component giao diện (`court-bracket`). Chỉ khác cách vào bracket: Playoffs lấy theo xếp hạng mùa thường + Play-In + series best-of-3; Cup lấy theo vòng bảng division + trận đơn.
- Hằng số (đội/bảng tối thiểu, đội/conference) ở đầu `CupPlanner`.

### Bracket sân bóng rổ dùng chung

Component `fragments/court-bracket` nhận `BracketView` (`left` = EAST trên + WEST dưới, `right` = NORTH trên + SOUTH dưới, `semis`, `finale`, `thirdPlace`), dùng cho cả Playoffs và Cup. Bố cục giống "Winner Bracket" của football: cột đối xứng (nửa phải đảo thứ tự cột), **Finals ở giữa trên vòng tròn giữa sân**, trận hạng 3 ngay dưới. Nền sân là SVG + CSS (màu qua biến `--bb-court-*`); trên màn hình hẹp thì cuộn ngang. Thẻ là series (Playoffs) hoặc trận đơn (Cup): hai badge, tỉ số, "Detail →", đội thắng in đậm; rê chuột vào thẻ trận đơn hiện preview. **Đường nối chỉ là các nét ngắn giữa các cột**, chưa có đường nối dọc ghép cặp như football.

### Trang series và chi tiết trận (gộp)

`/seasons/{id}/series/{seriesId}` hiện header series + danh sách trận; bấm **Details** của một trận thì chi tiết hiện ngay dưới trong cùng trang (`?game=`, server-side). Tương tự trận mùa thường (`/seasons/{id}?round=&game=`) và trận vòng bảng cup (`/seasons/{id}/cup?round=&game=`). Các URL cũ (`series-games/{id}`, `games/{id}`, `cup-games/{id}`) chuyển hướng sang trang mới. **Rê chuột vào tỉ số** hiện preview (điểm theo hiệp, FG%/3P%/rebounds/turnovers, trọng tài, rivalry) lấy từ endpoint `.../preview` trả HTML fragment, cache phía client (`static/js/match-preview.js`). Chi tiết trận dùng một fragment chung (`fragments/match-detail`: scoreboard + badge + nhãn Winner, bảng điểm theo hiệp, 8 chỉ số hai đội dạng thanh so sánh trái/phải) cho quick match, mùa thường, series và cup. Chi tiết được **chạy lại** từ seed/trọng tài/meta đã lưu; nếu chỉ số đội, trọng tài hoặc rivalry đổi sau đó thì hiện cảnh báo thay vì hiển thị sai.

### Region (loại season REGION)

- Chọn tay từ 4 đội trở lên (không giới hạn trên) (hoặc để trống picker: lấy các đội ELO cao nhất). Không có conference, không vòng loại, không regular season.
- Seed 1 là đội ELO cao nhất lúc tạo season; seed quyết định cặp đấu và sân nhà (seed tốt hơn làm chủ nhà).
- Số đội không phải lũy thừa của 2 thì có **Play-In** (trận đơn, seed tốt nhất gặp seed kém nhất; ví dụ 87 đội: bracket lấy 64, có 23 cặp Play-In của các đội ELO thấp nhất) để lấy các suất còn lại; sau đó bracket **double elimination** gồm **Winner bracket** và **Lower bracket** (port từ football, `RegionBracketPlanner`).
- Thua ở Winner bracket thì rơi xuống Lower bracket; thua ở Lower là hết. Người thắng Winner Final chờ ở Grand Final, gặp người thắng Lower Final (một trận, không có trận reset).
- Top 4: nhất/nhì từ Grand Final, hạng 3 là đội thua Lower Final, hạng 4 là đội thua trận tranh hạng 4. Mọi trận là trận đơn trong bảng `series` (phase REGION, stage PLAYIN/WINNER/LOWER/FOURTH/LFINAL/GRAND) nên trang series, preview và chi tiết trận dùng chung.
- "Simulate next round" chơi mọi trận đã đủ hai đội rồi chuyển đội thắng/thua đi tiếp. Migration `V13` thêm `season_teams.seed`. Mỗi trận có nút **Play** riêng; Region **không có** Simulate all (toàn bộ là knockout). Tạo Region: chọn Region (lọc danh sách đội) + meta, số đội = số đội đã chọn (tối thiểu 4).
- Thống kê: có trang all-time riêng `/statistics?type=REGION` (Top 4 từng season, bảng huy chương, bảng đội) và thống kê từng season. Region không bị cộng gộp vào League/Cup.

### Guild

Trang `/guilds`: nhóm các đội vào một guild (tên, tên ngắn, mô tả, tick các đội thành viên). Guild **chỉ là nhóm**, không có giải đấu giữa các guild. Quan hệ **n-n** giống football: một đội có thể ở nhiều guild (bảng `guild_teams`, migration `V14`, dữ liệu cũ của `teams.guild_id` được chép sang rồi bỏ cột). Tick một đội không làm nó rời guild khác. Không có standing hay position riêng cho guild; trang thống kê chỉ cộng thành tích các đội thành viên để xem nhóm nào tốt (đội ở nhiều guild được tính ở từng guild, nên tổng các guild có thể lớn hơn tổng giải). Xóa guild thì các đội vẫn còn, chỉ mất guild. Dữ liệu mẫu (48 guild, 156 thành viên) được chép từ football bằng migration `V15` (ghép đội theo tên), cũng có trong file SQL TiDB.

### Hiệu chỉnh engine

Hai đội trung bình (mọi chỉ số 50), không trọng tài, meta `BALANCED`, không rivalry. Số trung bình mỗi đội mỗi trận so với NBA gần đây:

| Chỉ số | NBA (xấp xỉ) | Trước | Sau chỉnh |
|---|---|---|---|
| Điểm | 114 | 117.2 | 114.0 |
| FG% | 47.4% | 48.6% | 47.3% |
| 3P% / 3PA | 36.5% / 35 | 36.7% / 36 | 36.2% / 35 |
| FTA / FT% | 22 / 78% | 18.2 / 77% | 21.7 / 78% |
| Bật bảng tấn công | 10.5 | 13.5 | 10.7 |
| Mất bóng | 13.5 | 14.7 | 13.8 |
| Phạm lỗi | 19.5 | 18.2 | 20.0 |
| Possession | 100 | 100.3 | 100.2 |

Đã đổi 7 hằng nền ở đầu `MatchEngine` (và 4 trọng số độ nhạy ở dưới): `TWO_MAKE_BASE` 0.53→0.505, `THREE_MAKE_BASE` 0.36→0.355, `OFFENSIVE_REBOUND_BASE` 0.27→0.215, `SHOOTING_FOUL_TWO` 0.12→0.15, `NON_SHOOTING_FOUL_BASE` 0.10→0.105, `TURNOVER_BASE` 0.13→0.125, `FREE_THROW_BASE` 0.77→0.78.

**Độ nhạy theo rating:** trước khi chỉnh, một đội hơn 10 điểm ở cả tám chỉ số thắng tới **86%** số trận (cách biệt ~19 điểm/trận), nên mùa giải gần như tất định. Đã giảm khoảng 3 lần bốn trọng số rating: `MAKE_RATING_WEIGHT` 0.30→0.10, `TURNOVER_RATING_WEIGHT` 0.12→0.04, `OFFENSIVE_REBOUND_WEIGHT` 0.20→0.07, `FREE_THROW_SHOOTING_WEIGHT` 0.10→0.035. Giờ đội +10 thắng khoảng 65% (cách biệt ~7 điểm), đội 75 thắng đội 35 khoảng 95% (số đo trước các lần chỉnh sau đó, nay chỉ là ước lượng: nguồn đúng là `EngineCalibrationTest`); số trung bình của đội trung bình không đổi. **Cân lại độ đóng góp của 8 chỉ số** (đo bằng bản port Node của engine, 40.000 trận/mức; chưa chạy lại bằng Java): trước đó `perimeterDefense` mạnh 1,65× và `discipline` 1,49×, còn `ballSecurity` chỉ 0,41× và `playmaking` 0,69× so với trung bình. Đã tách `TURNOVER_RATING_WEIGHT` thành `TURNOVER_DEFENCE_WEIGHT` 0.015 và `TURNOVER_OFFENCE_WEIGHT` 0.10 (căn quanh 50 nên đội trung bình vẫn giữ tỉ lệ mất bóng cũ), `DISCIPLINE_FOUL_WEIGHT` 0.5→0.33, `OFFENSIVE_REBOUND_WEIGHT` 0.07→0.09. Sau đó đo lại thấy `insideScoring`/`outsideShooting` còn 0,89× và `perimeterDefense` 1,23×, nên `MAKE_RATING_WEIGHT` 0.10 được tách thành `MAKE_ATTACK_WEIGHT` 0.115 và `MAKE_DEFENCE_WEIGHT` 0.095 (căn quanh 50), `PLAYMAKING_SHARE` 0.20→0.18, `TURNOVER_DEFENCE_WEIGHT` 0.015→0.005, `TURNOVER_OFFENCE_WEIGHT` 0.10→0.11; kết quả BALANCED: cả tám chỉ số nằm trong 0,94–1,05× trung bình. (Lần chỉnh trước đó đưa tất cả về 0,89–1,23×.) (**ước lượng từ bản port Node, chưa đo bằng Java**: chạy `scripts/stat-contribution.sh` để xác nhận, cùng với `EngineCalibrationTest`). Kiểm lại bằng `scripts/stat-contribution.sh`. Muốn mùa giải ít/ nhiều bất ngờ hơn thì chỉnh bốn hằng này (`EngineCalibrationTest` có kiểm tra tỉ lệ thắng của đội +10, khoảng chấp nhận 58–74%).

**Cách đo (nên biết):** máy phát triển không có Java, nên các số trên đo bằng một bản **port Node.js** của `MatchEngine` (cùng công thức và hằng số, 20–30 nghìn trận mỗi lần, bộ sinh số ngẫu nhiên khác Java). Thống kê phải giống, nhưng đây **chưa phải số đo từ chính code Java**. `EngineCalibrationTest` (3000 trận, khoảng chấp nhận rộng quanh số NBA) sẽ cho biết khi bạn chạy test; nếu đỏ thì chỉnh lại hằng. Các meta **chưa** hiệu chỉnh lại (đã kiểm theo test cũ chỉ ở mức đội mạnh vẫn thắng), và đổi hằng nền làm lệch nhẹ mọi kết quả cũ (trận đã lưu không replay được khi tỉ số đổi, giống khi đổi rating).

### Áo đấu (badge)

Đội có 3 màu (`color_1`, `color_2`, `color_3` = màu chữ) và **kiểu áo** `shirt_type`; trọng tài cũng có đủ 3 màu và kiểu áo. 27 kiểu (enum `ShirtType`) giống hệt football (`SOLID`, `STRIPES_VERTICAL`, `SASH`, `WAVE`...), CSS là `static/css/shirt.css` **copy nguyên từ football-simulation, không sửa**. Badge hiện ở danh sách đội (tên viết tắt), danh sách trọng tài và các bảng chia Conference/Division của season; mọi nơi hiện tên đội (bảng xếp hạng, lịch, cup, playoffs, series, chi tiết/kết quả trận, thống kê, form tạo season) đều có badge, trừ ô chọn đội dạng dropdown của Quick match. Migration `V9` thêm cột (đội mặc định `GRADIENT`, trọng tài `SOLID`) và gán kiểu áo cho 12 đội mẫu.

### Rivalry (derby)

Trang `/rivalries` (menu Settings): một rivalry là nhóm từ 2 đội trở lên kèm **cường độ 1–10**. Hai đội bất kỳ cùng nằm trong một rivalry thì mọi trận giữa họ (mùa thường, Play-In, playoffs, Cup, quick match) có thêm lỗi và mất bóng; nếu hai đội thuộc nhiều rivalry thì lấy cường độ cao nhất. Tác dụng **giống nhau cho hai đội** nên không thiên vị ai, chỉ làm trận "nóng" hơn.

| Tác dụng ở cường độ 10 | Hệ số |
|---|---|
| Xác suất phạm lỗi (mọi loại) | +6% (`RIVALRY_FOUL`) |
| Xác suất mất bóng | +3% (`RIVALRY_TURNOVER`) |

Cường độ thấp hơn nhân tuyến tính (cường độ 5 = một nửa). Hằng số ở đầu `engine/MatchContext.java`. Hai đội không phải rival thì kết quả **y hệt trước đây** (không thêm lần rút ngẫu nhiên nào). Migration `V8` (`rivalries`, `rivalry_teams`).

Lưu ý: rivalry được tra ở thời điểm đá **và** lúc xem lại chi tiết trận (replay). Nếu sửa/xóa rivalry sau khi đã đá, trang chi tiết các trận cũ giữa các đội đó có thể bị từ chối vì tỉ số chạy lại không còn khớp (kết quả đã lưu vẫn nguyên). Muốn tránh thì cần lưu cường độ vào từng trận khi tạo lịch; chưa làm.

### Thống kê

Đọc toàn bộ kết quả (không lưu bảng thống kê riêng nên không thể lệch kết quả):
- `/statistics` (mọi loại), `/statistics?type=LEAGUE`, `/statistics?type=CUP`: bảng **Top 4 theo season** (🥇🥈🥉 và hạng 4), bảng đếm số lần hạng 1/2/3/4 ("Most decorated", League và Cup tách riêng), bảng all-time theo đội (thắng/thua, điểm, ELO hiện tại, Top 4 của League và của Cup ở hai cột riêng; mùa thường tính trận mùa thường, Cup tính trận vòng bảng), theo guild (cộng dồn thành viên hiện tại).
- `/statistics/seasons/{id}`: thống kê riêng của một season (bảng, PPG/OPPG, công/thủ tốt nhất, thắng cách biệt lớn nhất, trận nhiều điểm nhất, Final standings).
- `/statistics/head-to-head`: thắng/thua và điểm ở mùa thường, Play-In + playoffs, cup.

Chưa có: thống kê theo cầu thủ (không có cầu thủ), theo trọng tài, biểu đồ.

### Season meta

Mỗi season có một **meta**: lối chơi đang "thịnh hành" cả mùa, làm lệch nhẹ xác suất trong engine, **giống nhau cho hai đội** (không thiên vị ai). Chọn lúc tạo season (hoặc "Random"); `/matches/quick` cũng chọn được meta để thử.

| Meta | Tăng | Giảm |
|---|---|---|
| `BALANCED` | không đổi | |
| `PACE_AND_SPACE` | nhịp, tỉ lệ ném 3 | bóng bật bảng tấn công, lỗi |
| `THREE_POINT_HEAVY` | tỉ lệ ném 3, độ chính xác 3 | độ chính xác 2, bật bảng tấn công, lỗi |
| `INSIDE_PAINT` | độ chính xác 2, bật bảng tấn công, lỗi | tỉ lệ ném 3, nhịp |
| `DEFENSIVE_GRIND` | mất bóng, bật bảng tấn công | nhịp, tỉ lệ ném 3, độ chính xác 3 |
| `TRANSITION` | nhịp, độ chính xác 2, mất bóng | bật bảng tấn công, lỗi |
| `BALL_MOVEMENT` | độ chính xác 2 và 3 | mất bóng, nhịp, lỗi |
| `PHYSICAL` | lỗi, bật bảng tấn công, mất bóng | nhịp, độ chính xác 3 |

**Độ mạnh của meta đã giảm một nửa** so với bản đầu: mỗi hệ số cách 1.0 chỉ còn bằng 50% (ví dụ ném 3 của `THREE_POINT_HEAVY` 1.25 → 1.125, lỗi của `PHYSICAL` 1.20 → 1.10), `BALANCED` vẫn là gốc 1.0. Hướng tăng/giảm của từng meta không đổi nên bảng trên vẫn đúng.

Toàn bộ hệ số nằm trong bảng `TABLE` ở đầu `engine/MetaModifiers.java` (mỗi hệ số phải nằm trong 0.75–1.25, ngoài khoảng đó app báo lỗi ngay khi khởi động; `pace` quy về số possession nguyên nên 1.05 cho 26 và 1.06 cho 27 possession/hiệp); muốn chỉnh một meta chỉ sửa đúng dòng của nó. Season cũ (trước migration `V3`) mặc định `BALANCED`, và `BALANCED` cho kết quả trận y hệt khi không có meta. Các hệ số **chưa được hiệu chỉnh bằng số đo thật**.

---

### Form dạng modal, picker, màu áo
Thêm/sửa của Teams, Referees, Regions, Rivalries, Guilds mở trong **modal** (`static/js/modal-form.js`): lỗi validate hiện lại trong modal, thành công thì danh sách được thay tại chỗ kèm thông báo; xóa hỏi xác nhận trong modal. Các trang `/x/new`, `/x/{id}/edit` vẫn là trang đầy đủ (dùng khi tắt JavaScript). Form Rivalry và Guild chọn đội bằng picker có badge (tìm kiếm, pill region, sắp xếp OVR; `static/js/picker.js`). Màu áo chọn bằng `<input type="color">`. Đội **không còn short name** (migration V11): badge hiện tên đội, badge trọng tài hiện tên trọng tài, giống football. Region và Guild vẫn có short name.

### Tạo season và menu
Form `/seasons/new?type=LEAGUE|CUP`: số đội (24…84), meta (mặc định Random), bộ chọn đội (tìm kiếm, lọc region, sắp xếp theo **ELO**, nút **Top by ELO**). Không chọn đội nào thì lấy N đội ELO cao nhất; chọn tay thì phải đúng N đội, không có đội đã xóa. Menu: **League** (Seasons, All-time Statistics), **Cup** (Seasons, All-time Statistics), **Statistics** (mọi loại, Head to head), Guilds, Quick match, Teams, Settings. Quick match chỉ giả lập để thử, **không lưu database**.

## 4. Cấu trúc dự án

```
basketball-simulation/
├── Dockerfile               # nhiều stage: deps -> test / build -> runtime (user không phải root)
├── docker-compose.yml       # lối tắt: include deploy/compose/docker-compose.yml
├── deploy/compose/          # app + MySQL 8.0 (healthcheck, cổng 127.0.0.1)
├── scripts/mvn.sh           # chạy Maven trong Docker, không cần JDK cục bộ
├── scripts/stat-contribution.sh  # quét từng rating, so sánh đóng góp vào win rate
├── .env.example             # mẫu cấu hình, copy thành .env
├── pom.xml
└── src/
    ├── main/java/com/basketballsim/
    │   ├── engine/          # MatchEngine, MatchContext (trọng tài), SeasonMeta + MetaModifiers, TeamRatings, TeamBox, MatchResult
    │   ├── domain/          # Team, Region, Referee, Season, SeasonTeam, ...
    │   ├── repo/            # Spring Data JPA
    │   ├── service/         # MatchService, SeasonService, RegularSeasonService, ScheduleGenerator, StandingsCalculator
    │   └── web/             # Controller + form (Thymeleaf)
    ├── main/resources/
    │   ├── db/migration/    # V1 schema, V2 dữ liệu mẫu hư cấu, V3 season meta, V4 lịch thi đấu (games), V5 postseason (series), V6 NBA Cup (cup_games), V7 guilds, V8 rivalries, V9 shirts, V10 đội của football, V11 bỏ short_name của đội, V12 loại season + ELO + soft delete + 4 conference (xóa dữ liệu season cũ)
    │   ├── static/css/      # theme PitchPulse copy từ football-simulation + basketball.css (màu nhấn cam)
    │   └── templates/       # Thymeleaf (fragments/layout.html: head, nav, flash, footer)
    └── test/java/           # MatchEngineTest, SeasonMetaTest, SeasonServiceTest, ScheduleGeneratorTest, StandingsCalculatorTest, GameTest
```

### Trang web

| Đường dẫn | Chức năng |
|---|---|
| `/` | Tổng quan |
| `/teams`, `/regions`, `/referees` | Danh sách, thêm, sửa, xóa |
| `/matches/quick` | Chọn 2 đội, trọng tài (hoặc ngẫu nhiên), meta, seed tùy chọn rồi mô phỏng một trận: tỉ số theo hiệp, FG, 3P, FT, bật bảng, mất bóng, lỗi |
| `/seasons?type=`, `/seasons/new?type=` | Danh sách / tạo season League hoặc Cup (số đội 24…84, bội của 12), Delete All Seasons |
| `/seasons/{id}`, `/postseason`, `/cup`, `/series/{id}` | Trang season, postseason, cup, series (kèm `?game=`) |
| `/statistics`, `/statistics/seasons/{id}` | Thống kê all-time và theo season |

Xóa đội/trọng tài là **xóa mềm** (khôi phục bằng Show deleted → Restore). Region chỉ xóa được khi không còn đội nào.

---

## 5. Lộ trình

1. ✅ **Khung dự án**: Docker, MySQL, Flyway, CRUD, engine một trận, tạo season.
2. ✅ **Hiệu chỉnh engine** (xem mục "Hiệu chỉnh engine").
3. ✅ **Regular Season** (xem mục "Regular Season (League)").
4. ✅ **Play-In và Playoffs** (xem mục trên).
5. ✅ **NBA Cup** (vòng bảng + loại trực tiếp; xem mục "NBA Cup").
6. ✅ **Guild** (nhóm đội) và **thống kê all-time / đối đầu** (xem hai mục trên).
7. ✅ **Rivalry** (tương đương derby; xem mục "Rivalry").
8. ✅ **Loại season League/Cup, 4 conference × 3 division chia theo ELO, soft delete, Reset ELO, Top 4, bracket sân bóng rổ dùng chung** (migration V12). **Chưa build/chạy** (không có Java/Docker); xem `docs/04-test/season-types-review.md`.

---

## 6. Deploy lên Render + TiDB Cloud

Render chạy app (Docker), TiDB Cloud là MySQL từ xa. **Chưa thử thật**; các bước dựa trên tài liệu của hai bên, lần đầu có thể phải chỉnh.

**A. TiDB Cloud (database)**
1. Tạo cluster (Starter), tạo database, ví dụ `basketball` (`CREATE DATABASE basketball;` trong SQL Editor).
2. Mở hộp thoại **Connect** của cluster, chọn kết nối bằng JDBC/Spring Boot (hoặc "General"), lấy **host**, **port (4000)**, **user** (dạng `<prefix>.root`), đặt/ lấy **password**.
3. Cho phép Render truy cập: cluster Starter mặc định mở public endpoint; nếu bạn đã giới hạn IP, thêm IP ra ngoài của Render.
4. **Kiểm tra phiên bản:** chạy `SELECT VERSION();`. Schema dùng khóa ngoại (`ON DELETE CASCADE`/`RESTRICT`) để chặn xóa đội/trọng tài đang dùng. TiDB chỉ **thực thi** khóa ngoại từ 6.6 (thử nghiệm) và GA từ 8.5; trước đó các khóa ngoại bị bỏ qua và "không xóa được đội trong season" sẽ không còn đúng. Cần >= 8.5.

**B. Render (app)**
1. Đẩy mã nguồn lên GitHub/GitLab (không đẩy `.env`).
2. Render → **New → Blueprint** → chọn repo; file `render.yaml` sẽ tạo web service Docker (plan free, health check `/actuator/health`). Hoặc tạo tay **New → Web Service → Docker**, Root Directory là thư mục `basketball-simulation` nếu repo chứa nhiều dự án, health check path `/actuator/health`.
3. Điền 3 biến môi trường trong dashboard (Render sẽ hỏi vì `sync: false`):

| Biến | Giá trị |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://<host>:4000/basketball?sslMode=VERIFY_IDENTITY` |
| `DB_USER` | `<prefix>.root` (đúng như hộp thoại Connect) |
| `DB_PASSWORD` | mật khẩu TiDB |

4. Deploy. Lần chạy đầu Flyway tạo bảng và nạp dữ liệu mẫu (V1–V4); app lấy cổng từ biến `PORT` do Render cấp.

**Cần biết**
- TiDB Cloud **bắt buộc TLS**; `sslMode=VERIFY_IDENTITY` kiểm chứng chỉ bằng kho tin cậy mặc định của Java. Nếu lỗi chứng chỉ, copy tham số TLS chính xác từ hộp thoại Connect của cluster.
- Free web service của Render **ngủ sau 15 phút không có truy cập**, request đầu tiên sau đó chậm vài chục giây (JVM khởi động lại). RAM 512 MB: JVM đã giới hạn heap 70% bộ nhớ container.
- **Flyway trên TiDB chưa kiểm chứng.** TiDB có `GET_LOCK` (Flyway dùng để khóa migration), nhưng tôi không tìm thấy nguồn xác nhận Flyway 10 chạy ổn với TiDB. Nếu app chết lúc migrate, gửi log; có thể phải thêm module `flyway-database-tidb` hoặc chạy migration riêng.
- `Simulate all` với nhiều đội chạy một transaction dài trên một DB từ xa; chậm hơn nhiều so với MySQL cục bộ (mỗi lệnh đi qua mạng, không có batching). Thử với số đội nhỏ trước.
- **Migration V1–V4 chưa chạy thử trên TiDB.** Chúng dùng `ENGINE=InnoDB`, `ADD COLUMN ... AFTER`, `INDEX` khai báo trong `CREATE TABLE` và khóa ngoại; cần xác minh với tài liệu TiDB rằng cú pháp này (và việc khóa ngoại cần index ở cột con) được chấp nhận. Nếu migration lỗi giữa chừng, `flyway_schema_history` có thể ở trạng thái lỗi: sửa migration rồi xóa và tạo lại database trước khi chạy lại.
- **`SELECT ... FOR UPDATE`** (khóa season khi sinh lịch/mô phỏng) cần xác minh trên TiDB: ngữ nghĩa khóa phụ thuộc chế độ transaction của TiDB và có thể xuất hiện lỗi xung đột ghi/retry thay vì chờ như MySQL.
- `SELECT VERSION();` trên TiDB trả dạng `8.0.11-TiDB-v8.x.y`: đọc phần `v8.x` sau chữ `TiDB-`, không phải `8.0`. Các mốc phiên bản khóa ngoại ở trên cũng cần xác minh với tài liệu TiDB.
- `DB_USER` và `DB_PASSWORD` **bắt buộc**, không có mặc định: thiếu thì app không khởi động. Khi tạo web service bằng tay (không dùng Blueprint) đừng quên hai biến này. Thông tin về ngủ sau 15 phút, RAM 512 MB của free plan cũng cần đối chiếu tài liệu Render hiện hành.
- Không bao giờ đưa mật khẩu TiDB vào repo, `render.yaml` hay README.

---

### Nạp DB bằng file SQL (TiDB)

`database/basketball-simulation-tidb.sql` là schema V1–V11 gộp một file kèm dữ liệu mẫu, dùng khi muốn import tay vào TiDB (`mysql --comments -u <user> -h <host> -P 4000 -p <db> < database/basketball-simulation-tidb.sql`). Khi dùng file này phải chạy app với `SPRING_FLYWAY_ENABLED=false`, nếu không Flyway sẽ chạy lại V1 trên bảng đã có. Hoặc bỏ qua file này và để Flyway tự tạo schema trên DB trống. Chưa thử trên TiDB thật.

## 7. Lưu ý

- Khung này **chưa được build thử** trong môi trường đã viết nó (máy không có Java hay Docker). Lần chạy đầu có thể lộ lỗi biên dịch hoặc lỗi cấu hình nhỏ; gửi log của `docker compose up --build` để sửa.
- Các ngưỡng trong test engine (điểm/đội 95–130, lỗi/đội 14–26, ...) là ước lượng, chưa đối chiếu với kết quả chạy thật.
- Dữ liệu mẫu hoàn toàn hư cấu, không dùng tên đội NBA thật.
- **V12 xóa toàn bộ dữ liệu season cũ** (seasons, games, series, cup_games) vì cấu trúc đổi từ 2 sang 4 conference; Flyway sẽ báo sai checksum nếu một bản V10/V11 nháp trước đó đã được áp dụng với nội dung khác. Nếu gặp, `flyway repair` hoặc dựng lại DB (`docker compose down -v`).
- `database/basketball-simulation-tidb.sql` đã cập nhật cột V12 (`type`, `elo`, `deleted_at`, `stage`) nhưng chưa thử trên TiDB thật.
