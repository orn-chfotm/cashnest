package com.cashnest.upload.extract;

import com.cashnest.upload.domain.UploadCandidate;
import java.util.List;

/** 파일에서 후보를 만든 결과. */
public sealed interface Extraction {

    /** 후보는 {@code rowNumber} 오름차순이고 {@code duplicate}는 null이다. */
    record Extracted(List<UploadCandidate> candidates) implements Extraction {
    }

    /** 다른 양식에서 열을 알아보지 못했다. */
    record ColumnsNotRecognized() implements Extraction {
    }

    /** 더 진행할 필요가 없어 AI 호출 전에 멈췄다. */
    record Stopped() implements Extraction {
    }
}
