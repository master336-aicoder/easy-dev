package com.lc.gateway.filter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 网关本地配置。生产环境由配置中心下发，此处提供本地默认值。 */
@Component
@ConfigurationProperties(prefix = "lc.gateway")
public class LcGatewayProperties {

    /** JWT 签名密钥，长度不少于 32 字符。生产必须由环境变量覆盖。 */
    private String jwtSecret = "lc-platform-dev-secret-key-change-me-2026";

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }
}