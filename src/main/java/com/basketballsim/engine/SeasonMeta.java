package com.basketballsim.engine;

/** The style of play that is "in fashion" for a whole season. Coefficients live in {@link MetaModifiers}. */
public enum SeasonMeta {
    BALANCED("Balanced", "Cân bằng: không lối chơi nào được ưu ái, engine chạy đúng như mặc định."),
    PACE_AND_SPACE("Pace & Space", "Chơi nhanh, ném 3 điểm nhiều; đổi lại ít bắt bóng bật bảng tấn công."),
    THREE_POINT_HEAVY("Three-Point Heavy", "Gần như chỉ ném 3 điểm, ném xa chính xác hơn; ít vào vùng sơn, ít ném phạt."),
    INSIDE_PAINT("Inside Paint", "Đánh vùng sơn: ném 2 điểm tốt hơn, nhiều lỗi và ném phạt, nhiều bóng bật bảng tấn công; ít ném 3 và nhịp chậm hơn."),
    DEFENSIVE_GRIND("Defensive Grind", "Phòng ngự chặt: nhịp chậm, ít điểm, nhiều mất bóng và bóng bật bảng tấn công; ném 3 ít và kém chính xác hơn."),
    TRANSITION("Transition", "Phản công tốc độ: nhiều possession và 2 điểm dễ hơn; đổi lại nhiều mất bóng, ít bóng bật bảng tấn công."),
    BALL_MOVEMENT("Ball Movement", "Chuyền bóng nhiều: ít mất bóng, ném chính xác hơn; nhịp chậm, ít lỗi."),
    PHYSICAL("Physical", "Đối kháng thể lực: nhiều lỗi và bóng bật bảng tấn công; nhịp chậm, ném 3 kém hơn, dễ mất bóng hơn.");

    private final String displayName;
    private final String description;

    SeasonMeta(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
