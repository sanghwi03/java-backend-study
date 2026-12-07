package io.github.sanghwi03.itemexchange.global.security;

import io.github.sanghwi03.itemexchange.user.domain.Role;

/**
 * 토큰에서 꺼낸 "지금 요청한 사람" 정보.
 * 컨트롤러에서 @AuthenticationPrincipal AuthUser user 로 받는다. (DB 조회 없이 토큰만으로 확인)
 */
public record AuthUser(Long id, Role role) {
}
