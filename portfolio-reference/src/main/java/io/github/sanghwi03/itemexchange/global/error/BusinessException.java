package io.github.sanghwi03.itemexchange.global.error;

import lombok.Getter;

/**
 * 비즈니스 규칙 위반을 나타내는 예외.
 * RuntimeException(unchecked)이라서 @Transactional 메서드 밖으로 던지면 자동으로 롤백된다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String detailMessage) {
        super(detailMessage);
        this.errorCode = errorCode;
    }
}
