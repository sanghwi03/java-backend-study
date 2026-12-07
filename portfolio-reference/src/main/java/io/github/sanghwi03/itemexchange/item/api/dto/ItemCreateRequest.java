package io.github.sanghwi03.itemexchange.item.api.dto;

import io.github.sanghwi03.itemexchange.item.domain.ItemGrade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ItemCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull ItemGrade grade,
        @NotNull @Positive Long basePrice
) {
}
