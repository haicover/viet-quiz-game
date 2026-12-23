package com.quizgame.entity;

/**
 * 100% Vietnamese life & culture topic categories shared across all gameshows.
 */
public enum TopicCode {
    CA_DAO_TUC_NGU("Ca dao, tục ngữ, thành ngữ", "📜"),
    LICH_SU_VN("Lịch sử & phim lịch sử Việt Nam", "🏯"),
    DIA_LY_3_MIEN("Địa lý & danh thắng 3 miền", "🗺️"),
    AM_THUC_DOI_SONG("Ẩm thực & đời sống Việt Nam", "🍜"),
    THE_THAO_VN("Thể thao Việt Nam", "⚽"),
    GIAI_TRI_PHIM_NHAC("Giải trí, âm nhạc & phim hoạt hình", "🎬"),
    KHOA_HOC_CONG_NGHE("Khoa học & công nghệ ứng dụng", "🔬"),
    TIENG_VIET_VAN_HOC("Tiếng Việt & văn học", "✍️"),
    LE_TET_PHONG_TUC("Lễ Tết & phong tục tập quán", "🏮"),
    DO_MEO_DAN_GIAN("Đố vui & đố mẹo dân gian", "💡");

    private final String displayName;
    private final String icon;

    TopicCode(String displayName, String icon) {
        this.displayName = displayName;
        this.icon = icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIcon() {
        return icon;
    }
}
