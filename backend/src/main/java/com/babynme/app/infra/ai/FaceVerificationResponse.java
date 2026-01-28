package com.babynme.app.infra.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class FaceVerificationResponse {

    @JsonProperty("reference_filename")
    private String referenceFilename;

    private List<VerificationResult> results;

    // Getters and setters
    public String getReferenceFilename() {
        return referenceFilename;
    }

    public void setReferenceFilename(String referenceFilename) {
        this.referenceFilename = referenceFilename;
    }

    public List<VerificationResult> getResults() {
        return results;
    }

    public void setResults(List<VerificationResult> results) {
        this.results = results;
    }
}
