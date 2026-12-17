package com.cashnest.ledger.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.global.response.PageResponse;
import com.cashnest.ledger.dto.LedgerRequest;
import com.cashnest.ledger.dto.LedgerResponse;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import com.cashnest.ledger.service.LedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ledgers")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<LedgerResponse> create(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody LedgerRequest request) {
        return SuccessResponse.of(ledgerService.create(userId, request));
    }

    @GetMapping
    public SuccessResponse<PageResponse<LedgerResponse>> search(
            @AuthenticationPrincipal Long userId, @Valid @ModelAttribute LedgerSearchCondition condition) {
        return SuccessResponse.of(ledgerService.search(userId, condition));
    }

    @GetMapping("/{id}")
    public SuccessResponse<LedgerResponse> get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return SuccessResponse.of(ledgerService.get(userId, id));
    }

    @PutMapping("/{id}")
    public SuccessResponse<LedgerResponse> update(
            @AuthenticationPrincipal Long userId, @PathVariable Long id, @Valid @RequestBody LedgerRequest request) {
        return SuccessResponse.of(ledgerService.update(userId, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        ledgerService.delete(userId, id);
    }
}
