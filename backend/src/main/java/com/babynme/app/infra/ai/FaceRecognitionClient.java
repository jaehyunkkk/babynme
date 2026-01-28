package com.babynme.app.infra.ai;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface FaceRecognitionClient {
    List<VerificationResult> verifyFaces(byte[] referenceImage, List<byte[]> targetImages);
}
