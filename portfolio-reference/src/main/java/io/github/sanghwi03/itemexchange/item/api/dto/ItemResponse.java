package io.github.sanghwi03.itemexchange.item.api.dto;

import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.item.domain.ItemGrade;

public record ItemResponse(Long itemId, String name, ItemGrade grade, long basePrice) {

    public static ItemResponse from(Item item) {
        return new ItemResponse(item.getId(), item.getName(), item.getGrade(), item.getBasePrice());
    }
}
