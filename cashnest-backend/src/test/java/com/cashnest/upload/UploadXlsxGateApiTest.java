package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static com.cashnest.upload.file.XlsxReadGateFixtures.awaitWaitingAtGate;
import static com.cashnest.upload.file.XlsxReadGateFixtures.occupy;
import static com.cashnest.upload.file.XlsxReadGateFixtures.start;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.file.XlsxReadGate;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * xlsx 읽기 자리와 접수 API. 운영 Bean의 대기 시간(10초)을 기다리지 않도록, 거절은 기다리는 요청 스레드를 인터럽트해
 * 만든다. 시간이 지나 거절하는 것은 {@code XlsxReadGateTest}가 확인한다.
 */
class UploadXlsxGateApiTest extends UploadFlowTestSupport {

    @Autowired
    private XlsxReadGate gate;

    @Autowired
    private DataSource dataSource;

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void xlsxIsRejectedWhileTheSlotIsTaken(boolean template) throws Exception {
        Member member = newMember();
        byte[] file = template ? xlsxOfRows(templateRows(1)) : otherXlsx();

        try (var held = occupy(gate)) {
            FutureTask<MvcResult> request = new FutureTask<>(() -> upload(member, "a.xlsx", file).andReturn());
            Thread thread = start(request);
            awaitWaitingAtGate(thread);

            assertThat(activeConnections()).as("기다리는 동안 쓰는 DB 커넥션").isZero();
            thread.interrupt();
            MvcResult result = request.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);

            assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(503);
            assertThat(result.getResponse().getContentType()).startsWith("application/json");
            assertThat(JSON.readTree(text(result)).path("code").asString()).isEqualTo("UPLOAD_QUEUE_FULL");
            assertThat(JSON.readTree(text(result)).path("details").size()).isZero();
            assertThat(uploadCount(member.id())).isZero();
            assertThat(usageRows(member.id())).isEmpty();
        }

        accepted(member, "a.xlsx", file);
        assertThat(uploadCount(member.id())).isEqualTo(1);
    }

    @Test
    void waitingRequestIsAcceptedWhenTheSlotIsFreed() throws Exception {
        Member member = newMember();
        FutureTask<MvcResult> request = new FutureTask<>(
                () -> upload(member, "a.xlsx", xlsxOfRows(templateRows(1))).andReturn());

        try (var held = occupy(gate)) {
            awaitWaitingAtGate(start(request));
            assertThat(activeConnections()).as("기다리는 동안 쓰는 DB 커넥션").isZero();
        }
        MvcResult result = request.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(201);
        assertThat(uploadCount(member.id())).isEqualTo(1);
    }

    private int activeConnections() throws SQLException {
        return dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections();
    }

    /** 템플릿이 아닌 양식. */
    private static byte[] otherXlsx() {
        return xlsxOfRows(List.of(new String[] {"이용일", "이용금액", "가맹점"},
                new String[] {"2026-12-01", "12000", "행복식당"}));
    }
}
