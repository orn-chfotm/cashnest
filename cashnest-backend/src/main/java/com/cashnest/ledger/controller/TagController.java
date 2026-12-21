package com.cashnest.ledger.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.ledger.dto.TagSearchCondition;
import com.cashnest.ledger.dto.TagSuggestionResponse;
import com.cashnest.ledger.service.TagService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    public SuccessResponse<List<TagSuggestionResponse>> suggest(
            @AuthenticationPrincipal Long userId, @Valid @ModelAttribute TagSearchCondition condition) {
        return SuccessResponse.of(tagService.suggest(userId, condition));
    }
}
