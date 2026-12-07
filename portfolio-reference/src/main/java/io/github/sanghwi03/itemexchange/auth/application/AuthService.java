package io.github.sanghwi03.itemexchange.auth.application;

import io.github.sanghwi03.itemexchange.auth.api.dto.LoginRequest;
import io.github.sanghwi03.itemexchange.auth.api.dto.SignupRequest;
import io.github.sanghwi03.itemexchange.auth.api.dto.SignupResponse;
import io.github.sanghwi03.itemexchange.auth.api.dto.TokenResponse;
import io.github.sanghwi03.itemexchange.global.error.BusinessException;
import io.github.sanghwi03.itemexchange.global.error.ErrorCode;
import io.github.sanghwi03.itemexchange.global.security.JwtProvider;
import io.github.sanghwi03.itemexchange.global.security.TokenPair;
import io.github.sanghwi03.itemexchange.inventory.application.InventoryService;
import io.github.sanghwi03.itemexchange.item.domain.Item;
import io.github.sanghwi03.itemexchange.item.domain.ItemRepository;
import io.github.sanghwi03.itemexchange.user.domain.User;
import io.github.sanghwi03.itemexchange.user.domain.UserRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final InventoryService inventoryService;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenStore refreshTokenStore;
    private final SignupProperties signupProperties;

    /** 회원가입 + 시작 아이템 지급을 한 트랜잭션으로 처리한다. (지급이 실패하면 가입도 취소) */
    @Transactional
    public SignupResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (userRepository.existsByNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        User user = userRepository.save(
                User.create(email, passwordEncoder.encode(request.password()), request.nickname()));

        for (SignupProperties.StarterItem starter : signupProperties.starterItems()) {
            Item item = itemRepository.findByName(starter.name())
                    .orElseThrow(() -> new IllegalStateException("시작 아이템이 마스터 데이터에 없습니다: " + starter.name()));
            inventoryService.grant(user.getId(), item.getId(), starter.quantity());
        }
        return new SignupResponse(user.getId(), user.getEmail(), user.getNickname());
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        // 이메일이 틀렸는지 비밀번호가 틀렸는지 구분해서 알려 주지 않는다. (가입된 이메일 목록이 새어 나가는 것 방지)
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

        TokenPair tokens = jwtProvider.issue(user.getId(), user.getRole());
        refreshTokenStore.save(user.getId(), tokens.refreshToken(), jwtProvider.refreshTokenValidity());
        return TokenResponse.from(tokens);
    }

    @Transactional(readOnly = true)
    public TokenResponse reissue(String refreshToken) {
        Long userId;
        try {
            userId = jwtProvider.parseRefreshToken(refreshToken);
        } catch (BusinessException e) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        TokenPair tokens = jwtProvider.issue(user.getId(), user.getRole());
        boolean rotated = refreshTokenStore.rotate(
                userId, refreshToken, tokens.refreshToken(), jwtProvider.refreshTokenValidity());
        if (!rotated) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return TokenResponse.from(tokens);
    }

    public void logout(Long userId) {
        refreshTokenStore.delete(userId);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
