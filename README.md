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

Schema do **Flyway** quản lý (`src/main/resources/db/migration`). Lần chạy đầu tự tạo bảng và nạp dữ liệu mẫu hư cấu: 2 region, 12 đội, 3 trọng tài. Hibernate chỉ đọc/ghi dữ liệu, không tự sửa schema (`ddl-auto: none`).

---

## 3. Quy tắc và quyết định thiết kế

| Chủ đề | Quyết định |
|---|---|
| Mô hình | **Cấp đội**: mỗi đội có 8 chỉ số (1–100, 50 là trung bình): `insideScoring`, `outsideShooting`, `playmaking`, `ballSecurity`, `rebounding`, `perimeterDefense`, `interiorDefense`, `discipline`. Không có cầu thủ |
| Đội và trọng tài | Hư cấu. Có trang thêm, sửa, xóa **Teams**, **Regions**, **Referees** |
| Trọng tài | **1 trọng tài đại diện** mỗi trận (không phải tổ 3 người), 4 chỉ số 0–10: `strictness`, `advantage`, `consistency`, `technicalTendency`. 5 là trung tính. Ảnh hưởng đối xứng cho cả hai đội |
| Lợi thế sân nhà | Rất nhỏ: ±0,5% xác suất ném trúng (`HOME_EDGE`) |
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

### Regular Season

Trang `/seasons/{id}`: nút **Generate schedule** (cần ít nhất 1 trọng tài), sau đó **Simulate next round** và **Simulate all**. Trạng thái: `SETUP` → `ACTIVE` (đã có lịch) → `REGULAR_COMPLETE` (mọi trận đã đá); phần sau là Play-In/Playoffs bên dưới.

- **Lịch:** vòng tròn hai lượt toàn bộ (mỗi cặp đá 2 trận, mỗi đội một sân nhà). N đội cho `2 × (N-1)` vòng, mỗi vòng N/2 trận; lượt về là lượt đi đổi sân. Số trận sân nhà của mỗi đội trong một lượt chênh nhau không quá 1; việc nhiều trận sân nhà liên tiếp không được kiểm soát. Chưa có lịch kiểu NBA (đá nhiều hơn trong Division/Conference).
- **Trọng tài và seed** được gán ngẫu nhiên lúc sinh lịch (trọng tài độc lập với đội) và lưu vào bảng `games`, nên mỗi trận chạy lại được y hệt.
- **Chi tiết một trận đã đá** (tỉ số theo hiệp, box score) được **chạy lại** từ seed, trọng tài và meta đã lưu, không lưu thêm. Nếu sau đó bạn sửa chỉ số của đội, kết quả chạy lại sẽ khác tỉ số đã lưu và trang chi tiết bị từ chối kèm thông báo, thay vì hiển thị sai.
- **Bảng xếp hạng** tính từ các trận đã đá (không lưu), theo Conference > Division. Thứ tự: số thắng, rồi hiệu số điểm, rồi tổng điểm ghi, rồi tên đội.
- **Đồng thời:** mọi thao tác ghi khóa dòng season (`SELECT ... FOR UPDATE`), nên bấm hai lần hoặc mở hai tab không sinh lịch hai lần hay đá một trận hai lần; yêu cầu đến sau thấy trạng thái mới và bị từ chối. Nút "Simulate next round" gửi kèm số vòng trang đang gợi ý, nên bấm đúp không bỏ qua một vòng. `Simulate all` với 60 đội (3540 trận) chạy trong **một** transaction và giữ khóa season cho đến khi xong; thời gian chưa đo, nếu quá `innodb_lock_wait_timeout` thì request khác báo "season is busy".
- Không xóa được trọng tài hay đội đã có trong lịch (khóa ngoại `RESTRICT`).

### Play-In và Playoffs

Khi mọi trận mùa thường đã đá, season ở trạng thái `REGULAR_COMPLETE`; trang **Postseason** (`/seasons/{id}/postseason`) có nút bắt đầu, rồi **Simulate next round** / **Simulate all**. Trạng thái: `REGULAR_COMPLETE` → `PLAY_IN` (nếu có) → `PLAYOFFS` → `COMPLETED` (đã có nhà vô địch).

Với mỗi Conference có C đội:

| C | Vào playoffs | Play-In |
|---|---|---|
| 3 | 2 đội | không |
| 6–7 | 4 đội | không |
| 8–9 | 8 đội | không |
| ≥ 10 (từ 20 đội) | 8 đội | **có**, hạt giống 7–10 như NBA |

- **Hạt giống** theo xếp hạng cả Conference (thắng, hiệu số, tổng điểm ghi, tên), không phải theo Division, và không có thưởng cho đội đầu Division.
- **Play-In:** 7v8 và 9v10 (một trận, hạt giống cao hơn làm chủ nhà). Thua 7v8 đấu thắng 9v10 để lấy hạt giống 8. Thắng 7v8 là hạt giống 7.
- **Playoffs:** best-of-7, khung cố định không xếp lại hạt giống (1v8, 4v5, 2v7, 3v6 …), sân nhà 2-2-1-1-1 cho đội hạt giống tốt hơn. Hai nhà vô địch Conference gặp nhau ở **Finals**; sân nhà Finals theo thành tích mùa thường.
- Mỗi trận trong series cũng có trọng tài và seed lưu sẵn nên xem lại chi tiết bằng cách chạy lại, giống mùa thường. Hằng số (best-of, số đội vào playoffs, hạt giống Play-In) ở đầu `PostseasonPlanner`.
- Mỗi lần "Simulate next round" đá hết cả vòng; không có mô phỏng từng ngày.
- Chưa có: loạt đá lại/tie-break chi tiết của NBA Play-In ngoài những gì ở trên, thống kê MVP/cầu thủ.

### NBA Cup

Giải phụ chạy **độc lập** với mùa thường (không tính vào bảng xếp hạng mùa thường). Trang `/seasons/{id}/cup`, bắt đầu được khi season đã có lịch (không còn `SETUP`) và có từ **12 đội** (mỗi Division ≥ 2 đội) cùng ít nhất 1 trọng tài. Trạng thái riêng `cup_status`: `NOT_STARTED → GROUP_STAGE → KNOCKOUT → COMPLETED` (migration `V6`).

- **Vòng bảng:** mỗi Division là một bảng (6 bảng), vòng tròn **một lượt**, mỗi trận có trọng tài và seed lưu sẵn để xem lại. Xếp hạng cup: thắng, hiệu số, tổng điểm ghi, tên.
- **Vào knockout:** 3 đội nhất bảng + 1 **wild card** (đội tốt nhất không nhất bảng) mỗi Conference = 4 đội/Conference, hạt giống theo thành tích cup.
- **Knockout một trận:** tứ kết 1v4, 2v3 trong Conference, bán kết, **chung kết** East vs West; sân nhà chung kết theo thứ hạng cup. Dùng lại bảng `series` với `phase = 'CUP'`, `best_of = 1`.
- Hằng số (số đội/bảng tối thiểu, số đội vào knockout) ở đầu `CupPlanner`. Mỗi lần "Simulate next round" đá hết một vòng.
- **Chưa build/chạy thử** (máy phát triển không có Java/Docker); xem `docs/04-test/nba-cup-review.md`.

### Guild

Trang `/guilds`: nhóm các đội vào một guild (tên, tên ngắn, mô tả, tick các đội thành viên). Guild **chỉ là nhóm**, không có giải đấu giữa các guild. Một đội thuộc tối đa một guild (cột `teams.guild_id`, migration `V7`); tick một đội đang ở guild khác thì đội đó chuyển sang guild này. Xóa guild thì các đội vẫn còn, chỉ mất guild.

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

**Độ nhạy theo rating:** trước khi chỉnh, một đội hơn 10 điểm ở cả tám chỉ số thắng tới **86%** số trận (cách biệt ~19 điểm/trận), nên mùa giải gần như tất định. Đã giảm khoảng 3 lần bốn trọng số rating: `MAKE_RATING_WEIGHT` 0.30→0.10, `TURNOVER_RATING_WEIGHT` 0.12→0.04, `OFFENSIVE_REBOUND_WEIGHT` 0.20→0.07, `FREE_THROW_SHOOTING_WEIGHT` 0.10→0.035. Giờ đội +10 thắng khoảng 65% (cách biệt ~7 điểm), đội 75 thắng đội 35 khoảng 95%; số trung bình của đội trung bình không đổi. Muốn mùa giải ít/ nhiều bất ngờ hơn thì chỉnh bốn hằng này (`EngineCalibrationTest` có kiểm tra tỉ lệ thắng của đội +10, khoảng chấp nhận 58–74%).

**Cách đo (nên biết):** máy phát triển không có Java, nên các số trên đo bằng một bản **port Node.js** của `MatchEngine` (cùng công thức và hằng số, 20–30 nghìn trận mỗi lần, bộ sinh số ngẫu nhiên khác Java). Thống kê phải giống, nhưng đây **chưa phải số đo từ chính code Java**. `EngineCalibrationTest` (3000 trận, khoảng chấp nhận rộng quanh số NBA) sẽ cho biết khi bạn chạy test; nếu đỏ thì chỉnh lại hằng. Các meta **chưa** hiệu chỉnh lại (đã kiểm theo test cũ chỉ ở mức đội mạnh vẫn thắng), và đổi hằng nền làm lệch nhẹ mọi kết quả cũ (trận đã lưu không replay được khi tỉ số đổi, giống khi đổi rating).

### Áo đấu (badge)

Đội có 3 màu (`color_1`, `color_2`, `color_3` = màu chữ) và **kiểu áo** `shirt_type`; trọng tài cũng có đủ 3 màu và kiểu áo. 27 kiểu (enum `ShirtType`) giống hệt football (`SOLID`, `STRIPES_VERTICAL`, `SASH`, `WAVE`...), CSS là `static/css/shirt.css` **copy nguyên từ football-simulation, không sửa**. Badge hiện ở danh sách đội (tên viết tắt), danh sách trọng tài và các bảng chia Conference/Division của season; các trang khác (cup, playoffs, thống kê) vẫn hiện tên thường. Migration `V9` thêm cột (đội mặc định `GRADIENT`, trọng tài `SOLID`) và gán kiểu áo cho 12 đội mẫu.

### Rivalry (derby)

Trang `/rivalries` (menu Settings): một rivalry là nhóm từ 2 đội trở lên kèm **cường độ 1–10**. Hai đội bất kỳ cùng nằm trong một rivalry thì mọi trận giữa họ (mùa thường, Play-In, playoffs, Cup, quick match) có thêm lỗi và mất bóng; nếu hai đội thuộc nhiều rivalry thì lấy cường độ cao nhất. Tác dụng **giống nhau cho hai đội** nên không thiên vị ai, chỉ làm trận "nóng" hơn.

| Tác dụng ở cường độ 10 | Hệ số |
|---|---|
| Xác suất phạm lỗi (mọi loại) | +6% (`RIVALRY_FOUL`) |
| Xác suất mất bóng | +3% (`RIVALRY_TURNOVER`) |

Cường độ thấp hơn nhân tuyến tính (cường độ 5 = một nửa). Hằng số ở đầu `engine/MatchContext.java`. Hai đội không phải rival thì kết quả **y hệt trước đây** (không thêm lần rút ngẫu nhiên nào). Migration `V8` (`rivalries`, `rivalry_teams`).

Lưu ý: rivalry được tra ở thời điểm đá **và** lúc xem lại chi tiết trận (replay). Nếu sửa/xóa rivalry sau khi đã đá, trang chi tiết các trận cũ giữa các đội đó có thể bị từ chối vì tỉ số chạy lại không còn khớp (kết quả đã lưu vẫn nguyên). Muốn tránh thì cần lưu cường độ vào từng trận khi tạo lịch; chưa làm.

### Thống kê

Trang `/statistics` (đọc toàn bộ kết quả của mọi season, không lưu bảng thống kê riêng nên không thể lệch kết quả):
- **Nhà vô địch theo season:** đội vô địch và á quân của Finals, đội vô địch NBA Cup.
- **Bảng all-time theo đội:** số season đã đá, thắng/thua, điểm ghi/thủng, số lần vô địch, thua Finals, vô địch Cup (chỉ tính các trận mùa thường).
- **Theo guild:** cộng dồn thành tích của các đội đang thuộc guild (theo thành viên hiện tại, không theo lịch sử).
- `/statistics/head-to-head`: chọn hai đội, xem thắng/thua và điểm ở mùa thường, Play-In + playoffs, NBA Cup.

Chưa có: thống kê theo cầu thủ (không có cầu thủ), thống kê theo trọng tài, biểu đồ.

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

Toàn bộ hệ số nằm trong bảng `TABLE` ở đầu `engine/MetaModifiers.java` (mỗi hệ số phải nằm trong 0.75–1.25, ngoài khoảng đó app báo lỗi ngay khi khởi động; `pace` quy về số possession nguyên nên 1.10 và 1.12 cho cùng nhịp); muốn chỉnh một meta chỉ sửa đúng dòng của nó. Season cũ (trước migration `V3`) mặc định `BALANCED`, và `BALANCED` cho kết quả trận y hệt khi không có meta. Các hệ số **chưa được hiệu chỉnh bằng số đo thật**.

---

## 4. Cấu trúc dự án

```
basketball-simulation/
├── Dockerfile               # nhiều stage: deps -> test / build -> runtime (user không phải root)
├── docker-compose.yml       # lối tắt: include deploy/compose/docker-compose.yml
├── deploy/compose/          # app + MySQL 8.0 (healthcheck, cổng 127.0.0.1)
├── scripts/mvn.sh           # chạy Maven trong Docker, không cần JDK cục bộ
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
    │   ├── db/migration/    # V1 schema, V2 dữ liệu mẫu hư cấu, V3 season meta, V4 lịch thi đấu (games), V5 postseason (series), V6 NBA Cup (cup_games), V7 guilds, V8 rivalries, V9 shirts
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
| `/seasons`, `/seasons/new` | Tạo season với số đội chia hết cho 6, xem cách chia Conference và Division |

Xóa một đội đang nằm trong season sẽ bị từ chối. Xóa region thì các đội của nó vẫn còn, chỉ mất region.

---

## 5. Lộ trình

1. ✅ **Khung dự án**: Docker, MySQL, Flyway, CRUD, engine một trận, tạo season.
2. ✅ **Hiệu chỉnh engine** (xem mục "Hiệu chỉnh engine").
3. ✅ **Regular Season** (xem mục "Regular Season" bên dưới).
4. ✅ **Play-In và Playoffs** (xem mục trên).
5. ✅ **NBA Cup** (vòng bảng + loại trực tiếp; xem mục "NBA Cup").
6. ✅ **Guild** (nhóm đội) và **thống kê all-time / đối đầu** (xem hai mục trên).
7. ✅ **Rivalry** (tương đương derby; xem mục "Rivalry").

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

`database/basketball-simulation-tidb.sql` là schema V1–V9 gộp một file kèm dữ liệu mẫu, dùng khi muốn import tay vào TiDB (`mysql --comments -u <user> -h <host> -P 4000 -p <db> < database/basketball-simulation-tidb.sql`). Khi dùng file này phải chạy app với `SPRING_FLYWAY_ENABLED=false`, nếu không Flyway sẽ chạy lại V1 trên bảng đã có. Hoặc bỏ qua file này và để Flyway tự tạo schema trên DB trống. Chưa thử trên TiDB thật.

## 7. Lưu ý

- Khung này **chưa được build thử** trong môi trường đã viết nó (máy không có Java hay Docker). Lần chạy đầu có thể lộ lỗi biên dịch hoặc lỗi cấu hình nhỏ; gửi log của `docker compose up --build` để sửa.
- Các ngưỡng trong test engine (điểm/đội 95–130, lỗi/đội 14–26, ...) là ước lượng, chưa đối chiếu với kết quả chạy thật.
- Dữ liệu mẫu hoàn toàn hư cấu, không dùng tên đội NBA thật.
