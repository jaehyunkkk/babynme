package com.babynme.app.infra.ai;

public record VerificationResult(
    boolean verified,
    double similarity
) {}
