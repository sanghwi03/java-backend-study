package io.github.sanghwi03.itemexchange.support;

import org.springframework.test.context.ActiveProfilesResolver;

/**
 * 테스트 프로필 결정: 기본은 "test"(H2 + 내장 Redis), CI에서는 TEST_PROFILE=ci (진짜 MySQL + Redis).
 */
public class TestProfileResolver implements ActiveProfilesResolver {

    public static String activeProfile() {
        String profile = System.getenv("TEST_PROFILE");
        return profile == null || profile.isBlank() ? "test" : profile;
    }

    @Override
    public String[] resolve(Class<?> testClass) {
        return new String[] {activeProfile()};
    }
}
