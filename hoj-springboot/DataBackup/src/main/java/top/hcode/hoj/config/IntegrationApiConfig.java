package top.hcode.hoj.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: 对外集成API配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hoj.integration")
public class IntegrationApiConfig {

    private Boolean enabled = false;

    private String apiKey = "";

    private Integer maxLimit = 200;
}
