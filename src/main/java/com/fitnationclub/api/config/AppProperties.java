package com.fitnationclub.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Storage storage = new Storage();
    private Cors cors = new Cors();
    private Gym gym = new Gym();
    private Whatsapp whatsapp = new Whatsapp();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long expirationMs = 86400000L;
    }

    @Getter
    @Setter
    public static class Storage {
        private String uploadDir = "./uploads";
    }

    @Getter
    @Setter
    public static class Cors {
        private String allowedOrigins = "*";
    }

    @Getter
    @Setter
    public static class Gym {
        private String defaultOpenTime = "00:00";
        private String defaultCloseTime = "23:59";
        private double defaultFaceThreshold = 75.0;
        private String timezone = "Asia/Kolkata";
    }

    @Getter
    @Setter
    public static class Whatsapp {
        private boolean enabled = false;
        private String apiUrl = "https://graph.facebook.com/v21.0";
        private String phoneNumberId = "";
        private String accessToken = "";
        private String defaultCountryCode = "91";
        private String cron = "0 0 9 * * *";
    }
}
