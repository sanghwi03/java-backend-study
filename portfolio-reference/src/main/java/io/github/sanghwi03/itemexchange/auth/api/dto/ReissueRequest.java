package io.github.sanghwi03.itemexchange.auth.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReissueRequest(@NotBlank(message = "refreshToken이 필요합니다.") String refreshToken) {
}
