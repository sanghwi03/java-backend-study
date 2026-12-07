package io.github.sanghwi03.itemexchange.inventory.api;

import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.github.sanghwi03.itemexchange.inventory.api.dto.InventoryItemResponse;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "3. 인벤토리")
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @Operation(summary = "내 인벤토리 조회")
    @GetMapping
    public List<InventoryItemResponse> getMyInventory(@AuthenticationPrincipal AuthUser authUser) {
        return inventoryService.getInventory(authUser.id());
    }
}
