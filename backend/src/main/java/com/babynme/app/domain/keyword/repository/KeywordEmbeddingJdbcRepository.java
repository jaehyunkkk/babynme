package com.babynme.app.domain.keyword.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public class KeywordEmbeddingJdbcRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public KeywordEmbeddingJdbcRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<KeywordEmbeddingRow> loadRecentEmbeddings(UUID groupId, long modelId, OffsetDateTime since) {
        String sql = """
            select ke.keyword_id, ke.vector::text as embedding_text
            from public.keyword_embeddings ke
            join public.keywords k on k.keyword_id = ke.keyword_id
            where k.group_id = :groupId
              and ke.model_id = :modelId
              and ke.created_at >= :since
            """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("groupId", groupId)
                .addValue("modelId", modelId)
                .addValue("since", since);
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> mapRow(rs));
    }

    public List<KeywordEmbeddingRow> loadEmbeddingsByKeywordIds(long modelId, Collection<UUID> keywordIds) {
        if (keywordIds == null || keywordIds.isEmpty()) {
            return List.of();
        }
        String sql = """
            select ke.keyword_id, ke.vector::text as embedding_text
            from public.keyword_embeddings ke
            where ke.model_id = :modelId
              and ke.keyword_id in (:keywordIds)
            """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("modelId", modelId)
                .addValue("keywordIds", keywordIds);
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> mapRow(rs));
    }

    private KeywordEmbeddingRow mapRow(ResultSet rs) throws SQLException {
        UUID keywordId = rs.getObject("keyword_id", UUID.class);
        String embeddingText = rs.getString("embedding_text");
        double[] vector = parseVector(embeddingText);
        return new KeywordEmbeddingRow(keywordId, vector);
    }

    private double[] parseVector(String text) {
        if (text == null || text.isBlank()) {
            return new double[0];
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("[")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.endsWith("]")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isBlank()) {
            return new double[0];
        }
        String[] parts = trimmed.split(",");
        List<Double> values = new ArrayList<>(parts.length);
        for (String part : parts) {
            String p = part.trim();
            if (p.isBlank()) {
                continue;
            }
            try {
                values.add(Double.parseDouble(p));
            } catch (NumberFormatException ignored) {
                values.add(0.0);
            }
        }
        double[] result = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    public record KeywordEmbeddingRow(UUID keywordId, double[] vector) {}
}
