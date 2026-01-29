package com.babynme.app.infra.storage;

import java.io.IOException;
import java.time.Duration;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    String upload(String key, MultipartFile file) throws IOException;
    String upload(String key, byte[] content) throws IOException; // Added
    String upload(MultipartFile file) throws IOException;
    byte[] download(String key) throws IOException;
    String presignGetUrl(String key, Duration ttl);
    void delete(String key);
}
