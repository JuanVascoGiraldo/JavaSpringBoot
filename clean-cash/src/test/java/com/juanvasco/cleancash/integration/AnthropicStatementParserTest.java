package com.juanvasco.cleancash.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.exception.StatementParserUnavailableException;
import com.juanvasco.cleancash.integration.anthropic.AnthropicStatementParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Claude statement parser")
class AnthropicStatementParserTest {

    private static AnthropicStatementParser parser(String apiKey) {
        AppProperties properties = new AppProperties(ZoneId.of("America/Mexico_City"), "http://localhost",
                new AppProperties.Security("0123456789abcdef0123456789abcdef", 1),
                new AppProperties.Mail(false, "x@test"), new AppProperties.Recaptcha(false, "http://r", ""),
                new AppProperties.Anthropic(apiKey, "claude-haiku-5-5", "http://127.0.0.1:9", Duration.ofSeconds(2)));
        return new AnthropicStatementParser(properties, new ObjectMapper(), RestClient.builder());
    }

    @Test
    @DisplayName("Without an API key the service is unavailable (503) and nothing is sent")
    void noApiKey() {
        assertThatThrownBy(() -> parser("").parse(new byte[]{1})).isInstanceOf(StatementParserUnavailableException.class);
    }

    @Test
    @DisplayName("The request forces the tool, sends the PDF as a document and includes the category catalog")
    void requestBody() throws Exception {
        Method method = AnthropicStatementParser.class.getDeclaredMethod("requestBody", byte[].class);
        method.setAccessible(true);
        ObjectNode body = (ObjectNode) method.invoke(parser("key"), (Object) "%PDF".getBytes());

        assertThat(body.path("model").asText()).isEqualTo("claude-haiku-5-5");
        assertThat(body.path("tool_choice").path("name").asText()).isEqualTo("registrar_movimientos");
        assertThat(body.path("tools").get(0).path("input_schema").path("required").toString())
                .isEqualTo("[\"statement\",\"movements\"]");
        assertThat(body.at("/messages/0/content/0/source/data").asText()).isEqualTo("JVBERg==");
        String system = body.path("system").asText();
        assertThat(system).contains("  4: Entretenimiento (streaming, cine, videojuegos)")
                .contains("  7: Otros (transferencias recibidas sin más contexto, reembolsos)")
                .doesNotContain("{{");
    }

    @Test
    @DisplayName("A 400 about the document is a PDF problem; about billing or the model it is not")
    void documentErrors() throws Exception {
        Method method = AnthropicStatementParser.class.getDeclaredMethod("isDocumentError", String.class);
        method.setAccessible(true);
        assertThat((boolean) method.invoke(null, "The PDF is password protected")).isTrue();
        assertThat((boolean) method.invoke(null, "Your credit balance is too low to access the API")).isFalse();
        assertThat((boolean) method.invoke(null, "model: not found (document)")).isFalse();
        assertThat((boolean) method.invoke(null, "something else")).isFalse();
    }
}
