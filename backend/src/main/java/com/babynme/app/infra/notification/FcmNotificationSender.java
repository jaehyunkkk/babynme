package com.babynme.app.infra.notification;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.SendResponse;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FcmNotificationSender implements NotificationSender {
    private static final Logger log = LoggerFactory.getLogger(FcmNotificationSender.class);
    private static final String CREDENTIALS_ENV = "FIREBASE_CREDENTIALS_PATH";

    private final FirebaseMessaging firebaseMessaging;

    public FcmNotificationSender() {
        this.firebaseMessaging = initFirebaseMessaging();
    }

    @Override
    public void sendToTokens(Collection<String> tokens, NotificationMessage message) {
        if (firebaseMessaging == null) {
            log.warn("FirebaseMessaging not initialized. Skipping push notification.");
            return;
        }
        if (tokens == null || tokens.isEmpty()) {
            return;
        }
        Map<String, String> data = message.data() != null ? message.data() : Map.of();

        MulticastMessage multicast = MulticastMessage.builder()
                .putAllData(data)
                .addAllTokens(List.copyOf(tokens))
                .build();
        try {
            BatchResponse response = firebaseMessaging.sendEachForMulticast(multicast);
            if (response.getFailureCount() > 0) {
                int idx = 0;
                for (SendResponse r : response.getResponses()) {
                    if (!r.isSuccessful()) {
                        log.warn("FCM send failed for token index {}: {}", idx, r.getException().getMessage());
                    }
                    idx++;
                }
            }
            log.info("FCM send completed. successCount={}, failureCount={}",
                    response.getSuccessCount(),
                    response.getFailureCount());
        } catch (Exception e) {
            log.warn("FCM send failed", e);
        }
    }

    private FirebaseMessaging initFirebaseMessaging() {
        String credentialsPath = System.getenv(CREDENTIALS_ENV);
        if (credentialsPath == null || credentialsPath.isBlank()) {
            log.warn("{} is not set. FCM will be disabled.", CREDENTIALS_ENV);
            return null;
        }
        try (FileInputStream stream = new FileInputStream(credentialsPath)) {
            GoogleCredentials credentials = GoogleCredentials.fromStream(stream);
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(credentials)
                    .build();
            synchronized (FcmNotificationSender.class) {
                if (FirebaseApp.getApps().isEmpty()) {
                    FirebaseApp.initializeApp(options);
                }
            }
            return FirebaseMessaging.getInstance();
        } catch (IOException e) {
            log.warn("Failed to initialize FirebaseApp. FCM will be disabled.", e);
            return null;
        }
    }
}
