package com.juanvasco.cleancash.integration.recaptcha;

import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.exception.RecaptchaServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/** Verifies a Google reCAPTCHA token on sign-up (disabled unless app.recaptcha.enabled=true). */
@Component
public class RecaptchaVerifier {

    private static final Logger log = LoggerFactory.getLogger(RecaptchaVerifier.class);

    private final AppProperties.Recaptcha config;
    private final RestClient client;

    public RecaptchaVerifier(AppProperties properties, RestClient.Builder builder) {
        this.config = properties.recaptcha();
        this.client = builder.build();
    }

    public boolean isEnabled() {
        return config.enabled();
    }

    public boolean verify(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", config.secret());
        form.add("response", token);
        try {
            Map<?, ?> body = client.post()
                    .uri(config.url())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            return body != null && Boolean.TRUE.equals(body.get("success"));
        } catch (RestClientException ex) {
            log.error("reCAPTCHA service error: {}", ex.getMessage());
            throw new RecaptchaServiceException();
        }
    }
}
