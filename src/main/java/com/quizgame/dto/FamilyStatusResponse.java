package com.quizgame.dto;

import java.util.List;

public record FamilyStatusResponse(
        boolean authenticated,
        boolean admin,
        String familyTitle,
        boolean requireInviteToken,
        String nickname,
        String avatarEmoji,
        String sessionKey
) {
    public record GameCardView(String code, String title, String description, String icon, String badge, boolean available) {
    }

    public record TopicView(String code, String name, String icon) {
    }

    public record CatalogResponse(String familyTitle, List<GameCardView> games, List<TopicView> topics) {
    }
}
