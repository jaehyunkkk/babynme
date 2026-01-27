package com.babynme.app.api.collections;

import com.babynme.app.api.collections.dto.CollectionMediaResponse;
import com.babynme.app.api.collections.dto.CollectionsResponse;
import com.babynme.app.api.collections.service.CollectionQueryService;
import com.babynme.app.config.security.CustomUserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
public class CollectionController {
    private final CollectionQueryService collectionQueryService;

    public CollectionController(CollectionQueryService collectionQueryService) {
        this.collectionQueryService = collectionQueryService;
    }

    @GetMapping("/collections")
    public CollectionsResponse getCollections(@PathVariable UUID groupId,
                                              @RequestParam(defaultValue = "TAG") String type,
                                              @RequestParam(defaultValue = "20") int limit,
                                              @AuthenticationPrincipal CustomUserPrincipal principal) {
        return collectionQueryService.getCollections(groupId, principal.getUserId(), type, limit);
    }

    @GetMapping("/collections/{keywordId}")
    public CollectionMediaResponse getCollectionMedia(@PathVariable UUID groupId,
                                                      @PathVariable UUID keywordId,
                                                      @RequestParam(required = false) String cursor,
                                                      @AuthenticationPrincipal CustomUserPrincipal principal) {
        return collectionQueryService.getCollectionMedia(groupId, principal.getUserId(), keywordId, cursor);
    }
}
