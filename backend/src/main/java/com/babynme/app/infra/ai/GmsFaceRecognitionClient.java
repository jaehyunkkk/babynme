package com.babynme.app.infra.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "baby.face.recognition.enabled", havingValue = "true", matchIfMissing = false)
public class GmsFaceRecognitionClient implements FaceRecognitionClient {
    private static final Logger log = LoggerFactory.getLogger(GmsFaceRecognitionClient.class);

    private final String baseUrl;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public GmsFaceRecognitionClient(@Value("${baby.face.recognition.base-url}") String baseUrl,
                                    ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.restTemplate = new RestTemplate();
        this.objectMapper = objectMapper;
    }

    @Override
    public List<VerificationResult> verifyFaces(byte[] referenceImage, List<byte[]> targetImages) {
        if (referenceImage == null || referenceImage.length == 0 || targetImages == null || targetImages.isEmpty()) {
            return List.of();
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("reference", new ByteArrayResource(referenceImage) {
            @Override
            public String getFilename() {
                return "reference.jpg";
            }
        });

        for (int i = 0; i < targetImages.size(); i++) {
            byte[] targetImage = targetImages.get(i);
            final int index = i;
            body.add("targets", new ByteArrayResource(targetImage) {
                @Override
                public String getFilename() {
                    return "target_" + index + ".jpg";
                }
            });
        }

        HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<VerificationResult[]> response = restTemplate.postForEntity(
                    baseUrl + "/verify",
                    requestEntity,
                    VerificationResult[].class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                log.warn("Face verification failed with status: {} and body: {}", response.getStatusCode(), response.getBody());
                return List.of();
            }

            return Arrays.asList(response.getBody());
        } catch (Exception e) {
            log.error("Error during face verification: {}", e.getMessage(), e);
            return List.of();
        }
    }
}
