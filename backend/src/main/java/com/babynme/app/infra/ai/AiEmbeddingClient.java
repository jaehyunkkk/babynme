package com.babynme.app.infra.ai;

import java.util.List;

public interface AiEmbeddingClient {
    List<Double> generateEmbedding(String text);
}
