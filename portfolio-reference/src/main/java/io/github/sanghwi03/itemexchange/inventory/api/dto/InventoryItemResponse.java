package io.github.sanghwi03.itemexchange.inventory.api.dto;

import io.github.sanghwi03.itemexchange.inventory.domain.UserItem;
import io.github.sanghwi03.itemexchange.item.domain.ItemGrade;

public record InventoryItemResponse(Long itemId, String itemName, ItemGrade grade, int quantity) {

    public static InventoryItemResponse from(UserItem userItem) {
        return new InventoryItemResponse(
                userItem.getItem().getId(),
                userItem.getItem().getName(),
                userItem.getItem().getGrade(),
                userItem.getQuantity());
    }
}
