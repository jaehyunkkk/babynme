package com.babynme.app.infra.ai;

import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.infra.storage.StorageService;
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

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "GMS_KEY")
public class GmsOpenAiKeywordClient implements AiKeywordClient {
    private static final Logger log = LoggerFactory.getLogger(GmsOpenAiKeywordClient.class);
    private static final Duration MEDIA_URL_TTL = Duration.ofMinutes(15);

    private final String apiKey;
    private final String baseUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final MediaItemRepository mediaItemRepository;
    private final StorageService storageService;

    public GmsOpenAiKeywordClient(@Value("${GMS_KEY:}") String apiKey,
                                  @Value("${GMS_OPENAI_BASE_URL:https://gms.ssafy.io/gmsapi/api.openai.com/v1}") String baseUrl,
                                  ObjectMapper objectMapper,
                                  MediaItemRepository mediaItemRepository,
                                  StorageService storageService) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.restTemplate = new RestTemplate();
        this.objectMapper = objectMapper;
        this.mediaItemRepository = mediaItemRepository;
        this.storageService = storageService;
    }

    @Override
    public List<KeywordCandidate> extractVisionKeywords(UUID mediaId) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GMS_KEY is not set. Skip vision keyword extraction.");
            return List.of();
        }
        MediaItemEntity media = mediaItemRepository.findById(mediaId).orElse(null);
        if (media == null) {
            return List.of();
        }
        String targetKey = media.getThumbUrl() != null ? media.getThumbUrl() : media.getStorageUrl();
        if (targetKey == null || targetKey.isBlank()) {
            return List.of();
        }
        String imageUrl = storageService.presignGetUrl(targetKey, MEDIA_URL_TTL);
        if (imageUrl == null || imageUrl.isBlank()) {
            return List.of();
        }

        Map<String, Object> request = new HashMap<>();
        request.put("model", "gpt-5.2");
        request.put("messages", List.of(
                Map.of(
                        "role", "developer",
                        "content", "한국어로 응답하되, 반드시 JSON 배열만 반환하세요."
                ),
                Map.of(
                        "role", "user",
                        "content", List.of(
                                Map.of(
                                        "type", "text",
                                        "text",
                                        "이미지를 분석해 의미 있는 키워드를 추출하여 JSON 배열로만 반환하세요. "
                                                + "형식: [{\"value\":\"키워드\",\"confidence\":0.0}]. "
                                                + "최대 10개, confidence는 0~1 사이 숫자만 사용하세요.\n\n"

                                                + "★★★ 핵심 추론 가이드 (Chain of Thought) ★★★\n"
                                                + "키워드를 선정하기 전에 내부적으로 다음 3단계를 거쳐 생각하세요:\n"
                                                + "1. [시각적 단서]: 주요 객체, 조명, 색감, 인물의 표정을 파악합니다.\n"
                                                + "2. [상황 추론]: 나열된 단서들이 결합하여 암시하는 '이벤트'나 '사회적 맥락'을 추론합니다. (예: 한복+떡+아기 -> 돌잔치)\n"
                                                + "3. [감정 요약]: 장면 전체가 풍기는 고차원적인 '분위기'나 '정서'를 정의합니다.\n"
                                                + "-> 최종 결과에는 단순 객체명보다 **2번(상황)**과 **3번(분위기/감정)**에 해당하는 명사를 우선적으로 포함하세요.\n\n"

                                                + "다음 제약 조건을 반드시 지키세요:\n"
                                                + "- '아이', '어린아이', '유아', '사람', '인물', '인간' 등 **포괄적인 대상 개념은 절대 출력하지 마세요**.\n"
                                                + "- 문장, 조사(~중, ~하는), 동사형은 제외하고 **반드시 '명사' 형태로 출력**하세요.\n"
                                                + "- 예시: 걷기 ⭕ / 걷는 중 ❌, 식사 ⭕ / 식사 중 ❌\n\n"

                                                + "우선 선택 유형 (높은 가중치):\n"
                                                + "1) 추론된 상황/이벤트 (예: 돌잔치, 생일파티, 여름휴가, 제사)\n"
                                                + "2) 분위기/감정 (예: 행복, 따뜻함, 여유, 긴장)\n"
                                                + "3) 행동 (예: 기도, 식사, 놀이, 포옹)\n"
                                                + "4) 구체적 장소/사물 (예: 백일상, 촛불, 해변)\n\n"

                                                + "- 하나의 키워드는 **명확히 특정 가능한 명사**여야 합니다."
                                ),
                                Map.of(
                                        "type", "image_url",
                                        "image_url", Map.of("url", imageUrl)
                                )
                        )
                )
        ));

        return callAndParse(request);
    }

    @Override
    public List<KeywordCandidate> extractCaptionKeywords(String caption) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GMS_KEY is not set. Skip caption keyword extraction.");
            return List.of();
        }
        if (caption == null || caption.isBlank()) {
            return List.of();
        }

        Map<String, Object> request = new HashMap<>();
        request.put("model", "gpt-5-nano");
        request.put("messages", List.of(
                Map.of(
                        "role", "developer",
                        "content", "한국어로 응답하되, 반드시 JSON 배열만 반환하세요."
                ),
                Map.of(
                        "role", "user",
                        "content",
                        "다음 캡션의 내용을 바탕으로 심층적인 키워드를 추출해 JSON 배열로만 반환하세요. "
                                + "형식: [{\"value\":\"키워드\",\"confidence\":0.0}]. "
                                + "최대 10개, confidence는 0~1 사이 숫자만 사용하세요.\n\n"

                                + "★★★ 핵심 추론 가이드 (Chain of Thought) ★★★\n"
                                + "단순히 텍스트에 있는 단어를 발췌하지 말고, 다음 논리적 흐름으로 키워드를 생성하세요:\n"
                                + "1. [단서 식별]: 캡션에 묘사된 객체와 행동을 파악합니다.\n"
                                + "2. [맥락 연결]: 이 단서들이 모여서 어떤 '사회적/문화적 행사'나 '특정 상황'을 의미하는지 추론합니다.\n"
                                + "3. [정서 추출]: 텍스트가 암시하는 감정이나 분위기를 요약합니다.\n"
                                + "-> 출력 키워드는 **구체적인 상황, 이벤트, 분위기**를 나타내는 단어를 최우선으로 합니다.\n\n"

                                + "다음 제약 조건을 반드시 지키세요:\n"
                                + "- '아이', '어린아이', '유아', '사람', '인물', '인간' 등 **포괄적인 대상 개념은 절대 출력하지 마세요**.\n"
                                + "- 문장, 조사(~중, ~하는), 동사형은 제외하고 **반드시 '명사' 형태로 출력**하세요.\n"
                                + "- 예시: 걷기 ⭕ / 걷는 중 ❌, 식사 ⭕ / 식사 중 ❌\n\n"

                                + "우선 선택 유형:\n"
                                + "1) 추론된 상황/이벤트 (예: 소풍, 입학식, 명절)\n"
                                + "2) 분위기/감정 (예: 즐거움, 그리움, 평화)\n"
                                + "3) 행동 (예: 노래, 달리기, 요리)\n"
                                + "4) 핵심 장소/소품 (예: 텐트, 케이크, 졸업장)\n\n"

                                + "- 하나의 키워드는 **명확히 특정 가능한 명사**여야 합니다.\n\n"

                                + "캡션: " + caption
                )
        ));

        return callAndParse(request);
    }

    @Override
    public String categorizeKeyword(String keyword) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GMS_KEY is not set. Skip keyword categorization.");
            return "미분류";
        }
        if (keyword == null || keyword.isBlank()) {
            return "미분류";
        }

        Map<String, Object> request = new HashMap<>();
        request.put("model", "gpt-5-nano");
        request.put("messages", List.of(
                Map.of(
                        "role", "developer",
                        "content", "너는 키워드 분류기야. 오직 카테고리 이름 하나만 반환해."
                ),
                Map.of(
                        "role", "user",
                        "content",
                        "다음 키워드가 어느 카테고리에 속하는지 알려주세요. "
                                + "카테고리 종류: 물건, 행동, 의상, 장소, 분위기. "
                                + "키워드: \"" + keyword + "\". "
                                + "오직 카테고리 이름 하나만 응답해주세요."
                )
        ));

        return callAndParseString(request);
    }

    private String callAndParseString(Map<String, Object> request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(
                    baseUrl + "/chat/completions",
                    entity,
                    String.class
            );

            if (!response.getStatusCode().is2xxSuccessful()) {
                log.warn("Keyword categorization API failed. status={}, body={}",
                        response.getStatusCode().value(),
                        truncateBody(response.getBody()));
                return "미분류";
            }
            if (response.getBody() == null) {
                return "미분류";
            }
            String content = extractMessageContent(response.getBody());
            if (content == null || content.isBlank()) {
                log.warn("Keyword categorization API returned empty content. body={}", truncateBody(response.getBody()));
                return "미분류";
            }
            return stripCodeFence(content);
        } catch (Exception e) {
            log.warn("GMS OpenAI keyword categorization failed.", e);
            return "미분류";
        }
    }

    private List<KeywordCandidate> callAndParse(Map<String, Object> request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(
                    baseUrl + "/chat/completions",
                    entity,
                    String.class
            );

            if (!response.getStatusCode().is2xxSuccessful()) {
                log.warn("Keyword extraction API failed. status={}, body={}",
                        response.getStatusCode().value(),
                        truncateBody(response.getBody()));
                return List.of();
            }
            if (response.getBody() == null) {
                return List.of();
            }
            String content = extractMessageContent(response.getBody());
            if (content == null || content.isBlank()) {
                log.warn("Keyword extraction API returned empty content. body={}", truncateBody(response.getBody()));
                return List.of();
            }
            String cleaned = stripCodeFence(content);
            List<KeywordCandidate> candidates =
                    objectMapper.readValue(cleaned, new TypeReference<List<KeywordCandidate>>() {});
            log.info("Keyword extraction success. count={}, keywords={}",
                    candidates.size(),
                    summarizeCandidates(candidates));
            return candidates;
        } catch (Exception e) {
            log.warn("GMS OpenAI keyword extraction failed.", e);
            return List.of();
        }
    }

    private String extractMessageContent(String body) {
        try {
            Map<String, Object> parsed = objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {});
            Object choicesObj = parsed.get("choices");
            if (!(choicesObj instanceof List<?> choices) || choices.isEmpty()) {
                return null;
            }
            Object choice = choices.get(0);
            if (!(choice instanceof Map<?, ?> choiceMap)) {
                return null;
            }
            Object messageObj = choiceMap.get("message");
            if (!(messageObj instanceof Map<?, ?> messageMap)) {
                return null;
            }
            Object content = messageMap.get("content");
            return content == null ? null : content.toString().trim();
        } catch (Exception e) {
            return null;
        }
    }

    private String stripCodeFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int idx = trimmed.indexOf('\n');
            if (idx >= 0) {
                trimmed = trimmed.substring(idx + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String truncateBody(String body) {
        if (body == null) {
            return null;
        }
        int limit = 800;
        if (body.length() <= limit) {
            return body;
        }
        return body.substring(0, limit) + "...(truncated)";
    }

    private String summarizeCandidates(List<KeywordCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return "[]";
        }
        int limit = 10;
        StringBuilder sb = new StringBuilder("[");
        int count = Math.min(limit, candidates.size());
        for (int i = 0; i < count; i++) {
            KeywordCandidate c = candidates.get(i);
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(c.value()).append(":").append(c.confidence());
        }
        if (candidates.size() > limit) {
            sb.append(", ...");
        }
        sb.append("]");
        return sb.toString();
    }
}
