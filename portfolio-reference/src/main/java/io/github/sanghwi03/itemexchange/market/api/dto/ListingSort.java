package io.github.sanghwi03.itemexchange.market.api.dto;

import org.springframework.data.domain.Sort;

/**
 * 허용하는 정렬만 enum으로 열어 둔다. (아무 컬럼으로나 정렬하게 두면 인덱스를 못 타는 느린 쿼리가 생긴다)
 * id를 2차 정렬로 붙여서 같은 가격/시간이어도 페이지마다 순서가 흔들리지 않게 한다.
 */
public enum ListingSort {

    LATEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    PRICE_ASC(Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"))),
    PRICE_DESC(Sort.by(Sort.Order.desc("price"), Sort.Order.desc("id")));

    private final Sort sort;

    ListingSort(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }
}
