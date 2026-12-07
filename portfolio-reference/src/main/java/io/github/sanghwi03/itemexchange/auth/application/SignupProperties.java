package io.github.sanghwi03.itemexchange.auth.application;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** app.signup.starter-items: 신규 가입자에게 줄 아이템 목록 */
@ConfigurationProperties(prefix = "app.signup")
public record SignupProperties(@DefaultValue List<StarterItem> starterItems) {

    public record StarterItem(String name, int quantity) {
    }
}
