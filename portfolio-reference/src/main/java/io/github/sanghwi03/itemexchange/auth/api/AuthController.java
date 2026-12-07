package io.github.sanghwi03.itemexchange.auth.api;

import io.github.sanghwi03.itemexchange.auth.api.dto.LoginRequest;
import io.github.sanghwi03.itemexchange.auth.api.dto.ReissueRequest;
import io.github.sanghwi03.itemexchange.auth.api.dto.SignupRequest;
import io.github.sanghwi03.itemexchange.auth.api.dto.SignupResponse;
import io.github.sanghwi03.itemexchange.auth.api.dto.TokenResponse;
import io.github.sanghwi03.itemexchange.auth.application.AuthService;
import io.github.sanghwi03.itemexchange.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "1. 인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "회원가입", description = "가입하면 시작 아이템(포션 10, 가죽 방패 2, 롱소드 1)을 지급합니다.")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        return authService.signup(request);
    }

    @Operation(summary = "로그인", description = "accessToken(30분)과 refreshToken(14일)을 발급합니다.")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "토큰 재발급", description = "refreshToken으로 새 토큰 한 쌍을 받습니다. 옛 refreshToken은 더 이상 쓸 수 없습니다.")
    @PostMapping("/reissue")
    public TokenResponse reissue(@Valid @RequestBody ReissueRequest request) {
        return authService.reissue(request.refreshToken());
    }

    @Operation(summary = "로그아웃", description = "서버에 저장된 refreshToken을 지웁니다.")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal AuthUser authUser) {
        authService.logout(authUser.id());
    }
}
