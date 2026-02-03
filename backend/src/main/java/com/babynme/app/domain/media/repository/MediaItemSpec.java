package com.babynme.app.domain.media.repository;

import com.babynme.app.domain.baby.entity.BabyMediaEntity;
import com.babynme.app.domain.keyword.entity.MediaKeywordEntity;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class MediaItemSpec {

    // 1. 기본 조건: GroupId & 삭제되지 않은 항목
    public static Specification<MediaItemEntity> defaultCondition(UUID groupId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("groupId"), groupId));
            predicates.add(cb.isNull(root.get("deletedAt")));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // 2. 핵심 해결책: 커서 페이징 (Cursor Paging)
    // Java에서 null 체크를 하므로 SQL에 IS NULL 파라미터가 들어가지 않습니다.
    public static Specification<MediaItemEntity> withCursor(OffsetDateTime cursorTakenAt, UUID cursorMediaId) {
        return (root, query, cb) -> {
            if (cursorTakenAt == null || cursorMediaId == null) {
                return null; // 커서가 없으면 조건 생략 (첫 페이지)
            }

            // 로직: takenAt < cursorTakenAt OR (takenAt = cursorTakenAt AND mediaId < cursorMediaId)
            Predicate takenAtLt = cb.lessThan(root.get("takenAt"), cursorTakenAt);
            Predicate takenAtEq = cb.equal(root.get("takenAt"), cursorTakenAt);
            Predicate mediaIdLt = cb.lessThan(root.get("mediaId"), cursorMediaId);

            return cb.or(takenAtLt, cb.and(takenAtEq, mediaIdLt));
        };
    }

    // 3. 날짜 범위 필터 (StartAt ~ EndAt)
    public static Specification<MediaItemEntity> filterDateRange(OffsetDateTime startAt, OffsetDateTime endAt) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (startAt != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("takenAt"), startAt));
            }
            if (endAt != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("takenAt"), endAt));
            }

            return predicates.isEmpty() ? null : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // 4. 키워드 필터 (Subquery 활용)
    // Entity 간 연관관계 매핑이 없다고 가정하고 Subquery로 처리합니다.
    public static Specification<MediaItemEntity> hasKeywords(Collection<UUID> keywordIds) {
        return (root, query, cb) -> {
            if (keywordIds == null || keywordIds.isEmpty()) {
                return null;
            }

            // 중복 제거 (JPQL의 distinct m 효과)
            query.distinct(true);

            // Subquery: select mk.mediaId from MediaKeywordEntity mk where mk.mediaId = m.mediaId and mk.keywordId in :ids
            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<MediaKeywordEntity> subRoot = subquery.from(MediaKeywordEntity.class);

            subquery.select(subRoot.get("mediaId"))
                    .where(
                            cb.equal(subRoot.get("mediaId"), root.get("mediaId")),
                            subRoot.get("keywordId").in(keywordIds)
                    );

            return cb.exists(subquery);
        };
    }

    // 5. 아기 ID 필터 (Subquery 활용)
    public static Specification<MediaItemEntity> hasBabyId(UUID babyId) {
        return (root, query, cb) -> {
            if (babyId == null) {
                return null;
            }

            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<BabyMediaEntity> subRoot = subquery.from(BabyMediaEntity.class);

            subquery.select(subRoot.get("mediaId"))
                    .where(
                            cb.equal(subRoot.get("mediaId"), root.get("mediaId")),
                            cb.equal(subRoot.get("babyId"), babyId)
                    );

            return cb.exists(subquery);
        };
    }

    // 6. 사용자 ID 필터
    public static Specification<MediaItemEntity> withUserId(UUID userId) {
        return (root, query, cb) -> {
            if (userId == null) {
                return null;
            }
            return cb.equal(root.get("userId"), userId);
        };
    }
}