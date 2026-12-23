package com.quizgame.entity;

/**
 * The 5 classic Vietnamese TV gameshows supported on the family platform.
 */
public enum GameshowMode {
    MILLIONAIRE(
            "Ai là triệu phú",
            "15 câu trắc nghiệm A/B/C/D, 2 mốc an toàn, 4 quyền trợ giúp kinh điển",
            "🏆",
            "Bản nhanh 10 câu · Bản chuẩn 15 câu"
    ),
    IMAGE_GUESS(
            "Nhìn hình bắt chữ",
            "Quan sát hình ảnh liên tưởng thành ngữ, tục ngữ, món ăn, địa danh Việt Nam",
            "🖼️",
            "Ngẫu hứng · Chủ đề · Tăng tốc · Siêu tốc"
    ),
    VUA_TIENG_VIET(
            "Vua Tiếng Việt",
            "4 vòng: Phản xạ, Giải nghĩa, Xâu chuỗi và Soán ngôi — reset điểm mỗi vòng",
            "📚",
            "Chính tả · Từ vựng · Ca dao · Xâu chuỗi"
    ),
    NHANH_NHU_CHOP(
            "Nhanh như chớp",
            "2 phút trên con dốc trượt 10 nấc — tính chuỗi trả lời đúng liên tiếp dài nhất",
            "⚡",
            "Không được bỏ qua · Sai rớt về nấc 0"
    ),
    CHIEC_NON_KY_DIEU(
            "Chiếc nón kỳ diệu",
            "Quay bàn xoay, lật chữ cái tiếng Việt và chinh phục ô chữ đặc biệt",
            "🎡",
            "Đoán nhanh · Quay chính · Vòng cuối"
    );

    private final String title;
    private final String description;
    private final String icon;
    private final String badge;

    GameshowMode(String title, String description, String icon, String badge) {
        this.title = title;
        this.description = description;
        this.icon = icon;
        this.badge = badge;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getIcon() {
        return icon;
    }

    public String getBadge() {
        return badge;
    }
}
