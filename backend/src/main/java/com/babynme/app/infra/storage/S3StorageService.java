package com.babynme.app.infra.storage;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@Service
@RequiredArgsConstructor
public class S3StorageService implements StorageService {
    private final S3Client s3;
    private final S3Presigner presigner;

    @Value("${spring.s3.bucket}")
    private String bucket;

    @Value("${spring.aws.region}")
    private String region;

    // TODO: upload 통합
    @Override
    public String upload(String key, MultipartFile file) throws IOException {
        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(file.getContentType())
                .build();

        s3.putObject(req, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    @Override
    public String upload(String key, byte[] content) throws IOException {
        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                // ContentType guessing could be added, defaulting to binary or specific if known
                .build();

        s3.putObject(req, RequestBody.fromBytes(content));
        return key;
    }

    @Override
    public String upload(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String fileExtension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        String key = "images/" + UUID.randomUUID().toString() + fileExtension;

        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(file.getContentType())
                .build();

        s3.putObject(req, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

        // Return full URL
        return String.format("https://%s.s3.%s.amazonaws.com/%s", bucket, region, key);
    }

    // TODO: 다운로드 통합
    @Override
    public byte[] download(String keyOrUrl) throws IOException {
        if (keyOrUrl == null || keyOrUrl.isBlank()) {
            return new byte[0];
        }

        String key = keyOrUrl;
        if (keyOrUrl.startsWith("http")) {
            try {
                java.net.URI uri = new java.net.URI(keyOrUrl);
                String path = uri.getPath();
                if (path.startsWith("/")) {
                    key = path.substring(1);
                } else {
                    key = path;
                }
            } catch (Exception e) {
                key = keyOrUrl;
            }
        }

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();
        try {
            return s3.getObjectAsBytes(getObjectRequest).asByteArray();
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            return null;
        } catch (Exception e) {
            throw new IOException("Failed to download file from S3: " + key, e);
        }
    }
    @Override
    public String presignGetUrl(String key, Duration ttl) {
        if (key == null || key.isBlank()) {
            return null;
        }
        GetObjectRequest get = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        PresignedGetObjectRequest pre = presigner.presignGetObject(b -> b
                .signatureDuration(ttl)
                .getObjectRequest(get)
        );
        return pre.url().toString();
    }

    @Override
    public void delete(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) {
            return;
        }
        
        String key = keyOrUrl;
        // If it's a URL, extract the key
        if (keyOrUrl.startsWith("http")) {
             try {
                java.net.URI uri = new java.net.URI(keyOrUrl);
                String path = uri.getPath();
                // path starts with /, so remove it to get the key
                if (path.startsWith("/")) {
                    key = path.substring(1);
                } else {
                    key = path;
                }
            } catch (Exception e) {
                // If parsing fails, treat as key
                key = keyOrUrl;
            }
        }

        String finalKey = key;
        s3.deleteObject(b -> b.bucket(bucket).key(finalKey));
    }
}