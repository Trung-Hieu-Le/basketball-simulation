# Hiệu chỉnh engine: ghi chú kiểm tra

**Không có review độc lập cho mục này** (chỉ đổi hằng số, test và README); tự kiểm cùng phiên với người viết. Máy không có Java/Docker nên **chưa chạy code Java hay test nào**.

## Đã làm
- Port `MatchEngine` sang Node.js (cùng công thức/hằng số, RNG khác) để đo trung bình 20–30 nghìn trận, đội trung bình, bối cảnh trung tính.
- Đổi 7 hằng nền và 4 trọng số độ nhạy (xem README, mục "Hiệu chỉnh engine").
- Thêm `EngineCalibrationTest`: số trung bình quanh số NBA (khoảng rộng) và tỉ lệ thắng của đội +10 (58–74%).

## Kết quả đo (bản port, không phải Java)
- Đội trung bình: 114.0 điểm, FG 47.3%, 3P 36.2% (35 lần ném), FTA 21.7, FT 78%, OREB 10.7, TO 13.8, lỗi 20.0, 100.2 possession.
- Độ nhạy: đội +10 mọi chỉ số thắng 86% trước chỉnh, ~66% sau chỉnh; đội 75 vs 35 thắng ~95% (test cũ yêu cầu > 80% / > 70%).

## Rủi ro / chưa kiểm
- Port ≠ code Java: nếu `EngineCalibrationTest` đỏ, chỉnh hằng ở đầu `MatchEngine` rồi chạy lại.
- Các meta, rivalry và ảnh hưởng của trọng tài chưa được hiệu chỉnh lại; `SeasonMetaTest` cũ vẫn nên qua theo tính tay nhưng chưa chạy.
- Đổi hằng làm các trận đã lưu trong DB không còn replay đúng (trang chi tiết bị từ chối); kết quả đã lưu không đổi.
- Độ lệch giữa sample teams (V2) chưa đo; kết quả mùa của 12 đội mẫu có thể vẫn lệch nếu chỉ số của chúng chênh nhiều.

## Gợi ý commit message (bạn tự commit)
```
feat(basketball): calibrate match engine to NBA averages and reduce rating sensitivity

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>
```
