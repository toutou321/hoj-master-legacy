package top.hcode.hoj.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: SSO配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hoj.sso")
public class SsoConfig {

    private Boolean enabled = false;

    private String casServerUrl = "";

    private String serviceBaseUrl = "";

    private String callbackPath = "/api/sso/callback";

    private String source = "sso-lite";

    private String defaultRedirect = "/home";

    private Long stateExpireSeconds = 300L;
}
