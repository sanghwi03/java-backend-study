package io.github.sanghwi03.itemexchange.trade.domain;

/**
 * 원장 한 줄의 종류. (돈 변화 amountDelta / 아이템 변화 quantityDelta)
 */
public enum TradeType {

    /** 지갑 충전: 돈 +, 아이템 0 */
    CHARGE,
    /** 아이템 지급(가입 선물 등): 돈 0, 아이템 + */
    GRANT,
    /** 판매 등록: 인벤토리에서 꺼내 거래소에 맡김(에스크로). 돈 0, 아이템 - */
    LIST,
    /** 등록 취소: 맡긴 아이템을 돌려받음. 돈 0, 아이템 + */
    CANCEL,
    /** 구매(구매자 줄): 돈 -, 아이템 + */
    PURCHASE,
    /** 판매(판매자 줄): 돈 +, 아이템 0 (아이템은 LIST 때 이미 빠짐) */
    SALE
}
