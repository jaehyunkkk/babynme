package com.babynme.app.infra.ai;

import com.fasterxml.jackson.annotation.JsonProperty;

public class VerificationResult {
    private String filename;
    @JsonProperty("match")
    private boolean verified;
    private double similarity;
    private String message;

    // Getters and setters
    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    public double getSimilarity() {
        return similarity;
    }

    public void setSimilarity(double similarity) {
        this.similarity = similarity;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
