package com.cashnest.upload.service;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.category.repository.CategoryQueryRepository;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.domain.CandidateError;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.duplicate.DuplicateChecker;
import com.cashnest.upload.duplicate.DuplicatePairs;
import com.cashnest.upload.extract.CandidateExtractor;
import com.cashnest.upload.extract.Extraction;
import com.cashnest.upload.file.LedgerValueReader;
import com.cashnest.upload.file.ReceiptContent;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.TemplateContent;
import com.cashnest.upload.file.TemplateRow;
import com.cashnest.upload.file.TextContent;
import com.cashnest.upload.file.UploadContent;
import com.cashnest.upload.file.UploadFileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 올린 파일을 읽어 접수 내용을 만들고 접수한다. 뒤에서 할 추출과 중복 확인을 여기서 잇는다. */
@Service
@RequiredArgsConstructor
public class UploadReceiver {

    private final UploadFileReader uploadFileReader;
    private final UploadIntakeService uploadIntakeService;
    private final CandidateExtractor candidateExtractor;
    private final DuplicateChecker duplicateChecker;
    private final CategoryQueryRepository categoryQueryRepository;

    /**
     * 파일을 읽고 접수한다. 원본 바이트는 뒤에서 실행할 일에 넘기지 않는다. 트랜잭션 밖에서 불러야 한다.
     *
     * @throws ApplicationException 파일을 읽을 수 없는 오류는 {@link UploadFileReader#read},
     *         접수할 수 없는 오류는 {@link UploadIntakeService#accept}와 같다
     */
    public UploadResponse receive(Long userId, String fileName, byte[] content) {
        UploadContent read = uploadFileReader.read(fileName, content);
        UploadDraft draft = switch (read) {
            case TemplateContent template -> templateDraft(userId, fileName, template);
            case SpreadsheetContent spreadsheet -> extractionDraft(userId, fileName, spreadsheet);
            case ReceiptContent receipt -> extractionDraft(userId, fileName, receipt);
            case TextContent text -> extractionDraft(userId, fileName, text);
        };
        return uploadIntakeService.accept(userId, draft);
    }

    // 템플릿은 접수할 때 쌍을 추린다. 쌍이 있으면 AI를 못 부르는 경우에 쓸 결과를 함께 넘긴다
    private UploadDraft templateDraft(Long userId, String fileName, TemplateContent template) {
        List<UploadCandidate> candidates = templateCandidates(userId, template.rows());
        DuplicatePairs pairs = duplicateChecker.findPairs(userId, candidates);
        if (pairs.isEmpty()) {
            return new UploadDraft(fileName, template.sourceType(),
                    new UploadResult.Completed(candidates, DuplicateCheck.NOT_NEEDED), null);
        }
        return new UploadDraft(fileName, template.sourceType(), duplicateChecker.markUnchecked(candidates, pairs),
                active -> check(candidates, pairs, active));
    }

    private UploadDraft extractionDraft(Long userId, String fileName, UploadContent content) {
        UploadSourceType sourceType = content.sourceType();
        return new UploadDraft(fileName, sourceType, null, active -> extract(userId, content, active));
    }

    private UploadResult extract(Long userId, UploadContent content, BooleanSupplier active) {
        return switch (candidateExtractor.extract(userId, content, active)) {
            case Extraction.Stopped stopped -> new UploadResult.Stopped();
            case Extraction.ColumnsNotRecognized unrecognized ->
                    new UploadResult.Failed(UploadFailureCode.COLUMNS_NOT_RECOGNIZED);
            case Extraction.Extracted extracted -> compare(userId, extracted.candidates(), active);
        };
    }

    private UploadResult compare(Long userId, List<UploadCandidate> candidates, BooleanSupplier active) {
        DuplicatePairs pairs = duplicateChecker.findPairs(userId, candidates);
        return pairs.isEmpty()
                ? new UploadResult.Completed(candidates, DuplicateCheck.NOT_NEEDED)
                : check(candidates, pairs, active);
    }

    private UploadResult check(List<UploadCandidate> candidates, DuplicatePairs pairs, BooleanSupplier active) {
        return duplicateChecker.check(candidates, pairs, active)
                .<UploadResult>map(completed -> completed)
                .orElseGet(UploadResult.Stopped::new);
    }

    // 행마다 조회하지 않게 카테고리는 한 번만 읽는다
    private List<UploadCandidate> templateCandidates(Long userId, List<TemplateRow> rows) {
        // 이름이 같으면 정렬 순서가 첫 번째인 것을 쓴다
        Map<CategoryKey, Long> categoryIds = categoryQueryRepository.findAllOrdered(userId, null).stream()
                .collect(Collectors.toMap(category -> new CategoryKey(category.getType(), category.getName()),
                        Category::getId, (first, second) -> first));
        return rows.stream().map(row -> toCandidate(row, categoryIds)).toList();
    }

    private UploadCandidate toCandidate(TemplateRow row, Map<CategoryKey, Long> categoryIds) {
        List<CandidateError> errors = new ArrayList<>(row.errors().stream()
                .map(error -> new CandidateError(error.field(), error.reason()))
                .toList());
        Long categoryId = null;
        // 유형을 읽지 못했으면 어느 카테고리에서 찾을지 알 수 없어 오류를 더하지 않는다
        if (row.type() != null && row.categoryName() != null) {
            categoryId = categoryIds.get(new CategoryKey(row.type(), row.categoryName()));
            if (categoryId == null) {
                errors.add(new CandidateError("categoryId", LedgerValueReader.unknownCategory(row.categoryName())));
            }
        }
        return new UploadCandidate(row.rowNumber(), row.type(), row.ledgerDate(), row.amount(), categoryId, false,
                row.memo(), row.paymentMethod(), errors, null);
    }

    private record CategoryKey(CategoryType type, String name) {
    }
}
