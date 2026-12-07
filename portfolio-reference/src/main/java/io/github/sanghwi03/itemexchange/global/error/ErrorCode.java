package io.github.sanghwi03.itemexchange.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 모든 에러는 여기 한 곳에 모은다. 클라이언트(Unity)는 code 값으로 분기한다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_001", "입력값이 올바르지 않습니다."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON_002", "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "COMMON_003", "지원하지 않는 HTTP 메서드입니다."),
    DUPLICATE_REQUEST(HttpStatus.CONFLICT, "COMMON_004", "이미 처리되었거나 중복된 요청입니다."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "COMMON_005", "다른 요청과 충돌했습니다. 잠시 후 다시 시도해 주세요."),
    LOCK_ACQUISITION_FAILED(HttpStatus.CONFLICT, "COMMON_006", "요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_999", "서버 내부 오류가 발생했습니다."),

    // 인증 / 권한
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "AUTH_001", "로그인이 필요합니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_002", "유효하지 않은 토큰입니다."),
    EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_003", "만료된 토큰입니다. 토큰을 재발급해 주세요."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_004", "다시 로그인해 주세요."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "AUTH_005", "이메일 또는 비밀번호가 올바르지 않습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "AUTH_006", "권한이 없습니다."),

    // 회원 / 지갑
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "USER_001", "이미 가입된 이메일입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "USER_002", "이미 사용 중인 닉네임입니다."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_003", "회원을 찾을 수 없습니다."),
    INSUFFICIENT_BALANCE(HttpStatus.BAD_REQUEST, "WALLET_001", "잔액이 부족합니다."),

    // 아이템 / 인벤토리
    ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "ITEM_001", "아이템을 찾을 수 없습니다."),
    DUPLICATE_ITEM_NAME(HttpStatus.CONFLICT, "ITEM_002", "이미 있는 아이템 이름입니다."),
    INSUFFICIENT_ITEM(HttpStatus.BAD_REQUEST, "INVENTORY_001", "보유한 아이템 수량이 부족합니다."),

    // 거래소
    LISTING_NOT_FOUND(HttpStatus.NOT_FOUND, "MARKET_001", "매물을 찾을 수 없습니다."),
    LISTING_NOT_ON_SALE(HttpStatus.CONFLICT, "MARKET_002", "이미 판매되었거나 취소된 매물입니다."),
    NOT_LISTING_OWNER(HttpStatus.FORBIDDEN, "MARKET_003", "본인이 등록한 매물만 취소할 수 있습니다."),

    // 거래
    CANNOT_BUY_OWN_LISTING(HttpStatus.BAD_REQUEST, "TRADE_001", "자신이 등록한 매물은 구매할 수 없습니다."),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "TRADE_002", "이미 다른 구매에 사용된 Idempotency-Key 입니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
