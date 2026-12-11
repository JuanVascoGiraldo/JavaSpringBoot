package com.juanvasco.cleancash.integration.anthropic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.juanvasco.cleancash.config.AppProperties;
import com.juanvasco.cleancash.exception.StatementNotReadableException;
import com.juanvasco.cleancash.exception.StatementParserUnavailableException;
import com.juanvasco.cleancash.service.statement.StatementNormalizer;
import com.juanvasco.cleancash.service.statement.StatementParser;
import com.juanvasco.cleancash.service.statement.StatementResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads bank statements with the Claude Messages API. The PDF is sent as a document and the
 * answer is forced into the "registrar_movimientos" tool, so the movements come back as JSON.
 * The file is not stored: it only lives during the request.
 */
@Component
public class AnthropicStatementParser implements StatementParser {

    static final String TOOL_NAME = "registrar_movimientos";
    private static final String API_VERSION = "2023-06-01";
    private static final int MAX_TOKENS = 20000;

    private static final Map<Integer, String> BILL_CONCEPTS = ordered(
            0, "Comida (súper, restaurantes, apps de comida)",
            1, "Transporte (gasolina, Uber, casetas, transporte público)",
            2, "Servicios básicos (luz, agua, gas, renta)",
            3, "Internet y telefonía",
            4, "Entretenimiento (streaming, cine, videojuegos)",
            5, "Educación",
            6, "Salud (farmacia, médico, gimnasio)",
            7, "Ropa y calzado",
            8, "Deudas y préstamos (pagos de tarjeta o crédito)",
            9, "Mascotas",
            10, "Impuestos (SAT, tenencia, predial) y comisiones bancarias",
            11, "Otros");

    private static final Map<Integer, String> INCOME_CONCEPTS = ordered(
            0, "Salario o nómina",
            1, "Bonos, aguinaldo",
            2, "Venta de productos",
            3, "Servicios profesionales u honorarios",
            4, "Intereses o rendimientos bancarios",
            5, "Premios",
            6, "Apoyo familiar",
            7, "Otros (transferencias recibidas sin más contexto, reembolsos)");

    private static final Logger log = LoggerFactory.getLogger(AnthropicStatementParser.class);

    private final AppProperties.Anthropic config;
    private final ObjectMapper mapper;
    private final RestClient client;
    private final String systemPrompt;

    public AnthropicStatementParser(AppProperties properties, ObjectMapper mapper, RestClient.Builder builder) {
        this.config = properties.anthropic();
        this.mapper = mapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(config.timeout());
        this.client = builder.clone()
                .baseUrl(config.baseUrl())
                .requestFactory(factory)
                .defaultHeader("anthropic-version", API_VERSION)
                .build();
        this.systemPrompt = loadSystemPrompt();
    }

    @Override
    public StatementResult parse(byte[] pdf) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            log.error("ANTHROPIC_API_KEY is not configured");
            throw new StatementParserUnavailableException();
        }
        JsonNode response;
        try {
            response = client.post()
                    .uri("/v1/messages")
                    .header("x-api-key", config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody(pdf))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpClientErrorException.BadRequest ex) {
            if (isDocumentError(ex.getResponseBodyAsString())) {
                // Protected, damaged or too long PDF
                log.warn("Claude rejected the PDF: {}", ex.getResponseBodyAsString());
                throw new StatementNotReadableException();
            }
            // Account or configuration problem (balance, model...), not the file
            log.error("Claude API configuration error: {}", ex.getResponseBodyAsString());
            throw new StatementParserUnavailableException();
        } catch (RestClientException ex) {
            log.error("Error calling the Claude API: {}", ex.getMessage());
            throw new StatementParserUnavailableException();
        }

        JsonNode toolInput = null;
        if (response != null && response.path("content").isArray()) {
            for (JsonNode block : response.path("content")) {
                if ("tool_use".equals(block.path("type").asText())) {
                    toolInput = block.path("input");
                    break;
                }
            }
        }
        if (toolInput == null) {
            throw new StatementNotReadableException();
        }
        StatementResult result = StatementNormalizer.toResult(toolInput);
        log.info("Statement read: {} movements, totals match: {}, stop reason: {}",
                result.movements().size(), result.summary().totalsMatch(),
                response.path("stop_reason").asText());
        return result;
    }

    ObjectNode requestBody(byte[] pdf) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", config.model());
        body.put("max_tokens", MAX_TOKENS);
        body.put("system", systemPrompt);
        body.putArray("tools").add(tool());
        body.putObject("tool_choice").put("type", "tool").put("name", TOOL_NAME);

        ArrayNode content = body.putArray("messages").addObject().put("role", "user").putArray("content");
        ObjectNode document = content.addObject().put("type", "document");
        document.putObject("source")
                .put("type", "base64")
                .put("media_type", "application/pdf")
                .put("data", Base64.getEncoder().encodeToString(pdf));
        content.addObject().put("type", "text").put("text", "Extrae los movimientos de este estado de cuenta.");
        return body;
    }

    /** JSON schema of the tool: the model must answer with exactly this structure. */
    private ObjectNode tool() {
        ObjectNode tool = mapper.createObjectNode();
        tool.put("name", TOOL_NAME);
        tool.put("description", "Registra los movimientos encontrados en el estado de cuenta y su resumen.");
        ObjectNode schema = tool.putObject("input_schema").put("type", "object");
        ObjectNode properties = schema.putObject("properties");

        ObjectNode statement = properties.putObject("statement").put("type", "object");
        ObjectNode statementProps = statement.putObject("properties");
        nullable(statementProps, "bank", "string", null);
        nullable(statementProps, "period_start", "string", "AAAA-MM-DD");
        nullable(statementProps, "period_end", "string", "AAAA-MM-DD");
        nullable(statementProps, "reported_charges", "number", null);
        nullable(statementProps, "reported_credits", "number", null);
        required(statement, "bank", "period_start", "period_end", "reported_charges", "reported_credits");

        ObjectNode item = properties.putObject("movements").put("type", "array")
                .putObject("items").put("type", "object");
        ObjectNode itemProps = item.putObject("properties");
        itemProps.putObject("date").put("type", "string").put("description", "AAAA-MM-DD");
        itemProps.putObject("title").put("type", "string");
        itemProps.putObject("description").put("type", "string");
        itemProps.putObject("amount").put("type", "number");
        itemProps.putObject("type").put("type", "string").putArray("enum").add("bill").add("income");
        itemProps.putObject("concept").put("type", "integer");
        itemProps.putObject("own_transfer").put("type", "boolean");
        required(item, "date", "title", "description", "amount", "type", "concept", "own_transfer");

        required(schema, "statement", "movements");
        return tool;
    }

    private static void nullable(ObjectNode properties, String name, String type, String description) {
        ObjectNode node = properties.putObject(name);
        node.putArray("type").add(type).add("null");
        if (description != null) {
            node.put("description", description);
        }
    }

    private static void required(ObjectNode node, String... names) {
        ArrayNode required = node.putArray("required");
        for (String name : names) {
            required.add(name);
        }
    }

    /** Tells apart a 400 caused by the PDF from one caused by the account (e.g. no credit). */
    static boolean isDocumentError(String message) {
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        for (String word : List.of("credit balance", "billing", "model", "api key", "permission")) {
            if (text.contains(word)) {
                return false;
            }
        }
        for (String word : List.of("pdf", "document", "page", "password", "encrypt", "image")) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static String loadSystemPrompt() {
        try (InputStream in = new ClassPathResource("prompts/statement-parser-system.txt").getInputStream()) {
            String template = new String(in.readAllBytes(), StandardCharsets.UTF_8).stripTrailing();
            return template
                    .replace("{{bill_concepts}}", catalog(BILL_CONCEPTS))
                    .replace("{{income_concepts}}", catalog(INCOME_CONCEPTS));
        } catch (IOException ex) {
            throw new UncheckedIOException("Statement parser prompt not found", ex);
        }
    }

    private static String catalog(Map<Integer, String> concepts) {
        StringBuilder sb = new StringBuilder();
        concepts.forEach((code, label) -> sb.append(sb.isEmpty() ? "" : "\n").append("  ").append(code)
                .append(": ").append(label));
        return sb.toString();
    }

    private static Map<Integer, String> ordered(Object... pairs) {
        Map<Integer, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((Integer) pairs[i], (String) pairs[i + 1]);
        }
        return map;
    }
}
