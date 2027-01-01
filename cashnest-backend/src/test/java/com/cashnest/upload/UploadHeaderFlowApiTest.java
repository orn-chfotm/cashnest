package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 열 제목만으로 읽는 다른 양식의 접수부터 READY까지. 모든 값은 가상이다. */
class UploadHeaderFlowApiTest extends UploadFlowTestSupport {

    @Test
    void usesTheUploadOnceEvenWhenNoAiCallIsMade() throws Exception {
        Member member = newMember();

        // 적요가 모두 비었고 비슷한 거래가 없어 열, 카테고리, 중복 확인을 묻지 않는다
        long uploadId = accepted(member, "bank.csv",
                utf8("거래일,출금,입금,적요\n2026-12-01,1000,,\n2026-12-05,,2000,\n")).path("id").asLong();
        JsonNode detail = readyDetail(member, uploadId);

        assertThat(ai.requests).isEmpty();
        assertThat(used(member.id())).isEqualTo(1);
        // AI에 물을 쌍이 없으면 NOT_NEEDED다
        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("NOT_NEEDED");
        JsonNode candidates = detail.path("candidates");
        assertThat(candidates.size()).isEqualTo(2);
        assertThat(string(candidates.get(0), "type")).isEqualTo("EXPENSE");
        assertThat(string(candidates.get(1), "type")).isEqualTo("INCOME");
    }
}
