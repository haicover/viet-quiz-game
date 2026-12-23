package com.quizgame.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for a family member entering via invite token (optional) + family PIN + nickname.
 */
public record FamilyEnterRequest(
        @NotBlank(message = "Vui lòng nhập mã PIN gia đình")
        @Pattern(regexp = "^\\d{4,6}$", message = "Mã PIN gồm 4 đến 6 chữ số")
        String pin,

        @NotBlank(message = "Vui lòng nhập tên hiển thị")
        @Size(min = 1, max = 32, message = "Tên hiển thị tối đa 32 ký tự")
        String nickname,

        @Size(max = 16)
        String avatarEmoji,

        @Size(max = 128)
        String inviteToken
) {
}
