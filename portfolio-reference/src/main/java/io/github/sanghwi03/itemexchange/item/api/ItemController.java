package io.github.sanghwi03.itemexchange.item.api;

import io.github.sanghwi03.itemexchange.item.api.dto.ItemResponse;
import io.github.sanghwi03.itemexchange.item.application.ItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "3. 인벤토리")
@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    @Operation(summary = "아이템 목록(마스터 데이터)", description = "로그인 없이 볼 수 있습니다.")
    @GetMapping
    public List<ItemResponse> getItems() {
        return itemService.getItems();
    }
}
