# Review: Rivalry

Reviewer: subagent độc lập, chỉ đọc (máy không có Java/Docker, không biên dịch/chạy được).

## Kết luận
Không có Blocker. 1 Major nhỏ đã sửa. Coi là xong ở mức đọc code; **chưa build, chưa chạy test**.

## Phát hiện
| Mức | Vị trí | Vấn đề | Xử lý |
|---|---|---|---|
| Major | `SeasonController`, `CupController`, `PostseasonController` (replay) | Trang chi tiết trận mùa/cup/playoff không hiện dòng "Rivalry" (chỉ quick match đưa `rivalryIntensity` vào model) | **Đã sửa:** thêm `rivalryIntensity` vào 3 controller |
| Minor | 3 controller replay | Rivalry tra theo trạng thái hiện tại: sửa/xóa sau khi đá thì replay đổi; guard báo sai nguyên nhân, hoặc tỉ số vẫn khớp nhưng box score khác lặng lẽ | **Đã sửa một phần:** thông báo lỗi nay nêu cả "rivalry"; README ghi rõ giới hạn. Lưu cường độ vào từng trận cần đổi schema, chưa làm |
| Minor | `RivalryService.save` | Trùng tên khi đua request, hoặc teamIds giả → 500 | Bỏ qua (app cá nhân) |
| Minor | `TeamController.delete` | Xóa đội làm rivalry còn 1 đội | Vô hại (truy vấn trả 0) |
| Nit | `RivalryTest` | Ngưỡng thống kê chưa từng chạy; ước lượng cách biệt vài sigma | Nếu flaky thì tăng số trận, không nới ngưỡng |

Đã soi và thấy ổn: JPQL `intensityBetween` và `findAllWithTeams`; rivalry=0 cho kết quả y hệt trước (nhân 1.0, không thêm lần rút random); `MatchEngineTest`/`SeasonMetaTest` không bị ảnh hưởng; overload `MatchContext` không mơ hồ; không còn nơi gọi `new MatchService(`; form `teamIds` (@Size(min=2)); FK cascade V8.

## Không kiểm được
Biên dịch/chạy test (kể cả ngưỡng `RivalryTest`); Flyway V8 trên MySQL/TiDB thật; hiệu năng thêm 1 truy vấn/trận khi `simulateAll` nhiều đội.

## Gợi ý commit message (bạn tự commit)
```
feat(basketball): rivalries (derby) affecting fouls and turnovers

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
