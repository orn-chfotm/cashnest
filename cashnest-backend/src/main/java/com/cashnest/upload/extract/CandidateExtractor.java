package com.cashnest.upload.extract;

import com.cashnest.upload.file.UploadContent;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.springframework.stereotype.Component;

/** 사진·텍스트·다른 양식의 엑셀·CSV에서 AI로 등록 후보를 만든다. */
@Component
public class CandidateExtractor {

    /**
     * 파일 내용에서 AI로 후보를 만든다. 템플릿은 받지 않는다. AI를 부르기 전마다 {@code active}를 확인한다.
     * 트랜잭션 밖에서 불린다.
     *
     * @throws com.cashnest.global.error.exception.ApplicationException AI 호출 실패면 {@code AI_UNAVAILABLE}
     */
    public Extraction extract(Long userId, UploadContent content, BooleanSupplier active) {
        // 최소 골격. 구현 전이다
        return new Extraction.Extracted(List.of());
    }
}
