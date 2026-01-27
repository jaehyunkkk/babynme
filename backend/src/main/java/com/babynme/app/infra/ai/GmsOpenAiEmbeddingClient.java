package com.babynme.app.infra.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "GMS_KEY")
public class GmsOpenAiEmbeddingClient implements AiEmbeddingClient {
    private static final Logger log = LoggerFactory.getLogger(GmsOpenAiEmbeddingClient.class);

    private final String apiKey;
    private final String baseUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public GmsOpenAiEmbeddingClient(@Value("${GMS_KEY:}") String apiKey,
                                    @Value("${GMS_OPENAI_BASE_URL:https://gms.ssafy.io/gmsapi/api.openai.com/v1}") String baseUrl,
                                    ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.restTemplate = new RestTemplate();
        this.objectMapper = objectMapper;
    }

    @Override
    public List<Double> generateEmbedding(String text) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GMS_KEY is not set. Skip embedding generation.");
            return List.of();
        }
        if (text == null || text.isBlank()) {
            return List.of();
        }

        Map<String, Object> request = new HashMap<>();
        request.put("model", "text-embedding-3-large");
        request.put("input", text);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(
                    baseUrl + "/embeddings",
                    entity,
                    String.class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return List.of();
            }

            Map<String, Object> parsed = objectMapper.readValue(response.getBody(), new TypeReference<Map<String, Object>>() {});
            List<Map<String, Object>> data = (List<Map<String, Object>>) parsed.get("data");
            if (data == null || data.isEmpty()) {
                return List.of();
            }
            
            Map<String, Object> first = data.get(0);
            return (List<Double>) first.get("embedding");

        } catch (Exception e) {
            log.warn("GMS OpenAI embedding generation failed.", e);
            return List.of();
        }
    }
}
