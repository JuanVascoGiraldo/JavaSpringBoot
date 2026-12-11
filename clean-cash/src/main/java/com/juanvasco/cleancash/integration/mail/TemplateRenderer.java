package com.juanvasco.cleancash.integration.mail;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fills the HTML email templates (src/main/resources/mail) by replacing {{name}} placeholders,
 * the same simple approach as the Python TemplateRenderService. Templates are cached.
 */
@Component
public class TemplateRenderer {

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String render(String template, Map<String, String> values) {
        String content = cache.computeIfAbsent(template, TemplateRenderer::load);
        for (Map.Entry<String, String> entry : values.entrySet()) {
            content = content.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return content;
    }

    private static String load(String template) {
        try (InputStream in = new ClassPathResource("mail/" + template).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("Email template not found: " + template, ex);
        }
    }
}
