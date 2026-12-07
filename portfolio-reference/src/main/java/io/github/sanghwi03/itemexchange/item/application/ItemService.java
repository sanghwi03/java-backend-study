package io.github.sanghwi03.itemexchange.item.application;

import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.item.api.dto.ItemCreateRequest;
import io.github.sanghwi03.itemexchange.item.api.dto.ItemResponse;
import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public List<ItemResponse> getItems() {
        return itemRepository.findAll(Sort.by("id")).stream()
                .map(ItemResponse::from)
                .toList();
    }

    @Transactional
    public ItemResponse create(ItemCreateRequest request) {
        if (itemRepository.existsByName(request.name())) {
            throw new BusinessException(ErrorCode.DUPLICATE_ITEM_NAME);
        }
        Item item = itemRepository.save(Item.create(request.name(), request.grade(), request.basePrice()));
        return ItemResponse.from(item);
    }
}
