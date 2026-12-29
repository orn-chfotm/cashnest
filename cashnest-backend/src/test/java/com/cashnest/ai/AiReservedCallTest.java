package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiExecutor;
import com.cashnest.ai.service.AiUsageTicket;
import com.cashnest.global.error.exception.ApplicationException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** AI 호출 규칙 3·4의 예외: 예약 방식(upload)의 executeReserved와 cancelInCurrentTransaction. */
@ExtendWith(OutputCaptureExtension.class)
class AiReservedCallTest extends AiTestSupport {

    private static final String SECRET = "RESERVED-SECRET-5c1f";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 27);

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final AiClient client = new AiClient() {
        @Override
        public <T> T call(AiRequest<T> request) {
            throw new AiCallException(AiFailureType.TIMEOUT);
        }
    };

    private AiExecutor executor() {
        return new AiExecutor(aiUsageService, client);
    }

    @Test
    @DisplayName("executeReserved는 작업 결과를 돌려주고 사용량을 바꾸지 않는다")
    void reservedCallReturnsTheResultWithoutCharging() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 3);

        String result = executor().executeReserved(AiFeature.UPLOAD_SCAN, ai -> "done");

        assertThat(result).isEqualTo("done");
        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|3");
    }

    @Test
    @DisplayName("executeReserved의 AI 실패는 cause 없는 AI_UNAVAILABLE이고 취소하지 않으며 로그는 한 줄이다")
    void reservedCallConvertsAiFailures(CapturedOutput output) throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 3);

        assertThatThrownBy(() -> executor().executeReserved(AiFeature.UPLOAD_SCAN,
                ai -> ai.call(new AiRequest<>(AiFeature.UPLOAD_SCAN, SECRET, SECRET, java.util.List.of(),
                        String.class))))
                .isInstanceOfSatisfying(ApplicationException.class, e -> {
                    assertThat(e.getExceptionCode()).isEqualTo(AiExceptionCode.AI_UNAVAILABLE);
                    assertThat(e.getCause()).isNull();
                });

        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|3");
        assertThat(output.getAll().lines().filter(line -> line.contains("ai call feature=UPLOAD_SCAN")))
                .singleElement().asString().contains("result=TIMEOUT");
        assertThat(output.getAll()).doesNotContain(SECRET);
    }

    @Test
    @DisplayName("executeReserved는 AI 실패가 아닌 예외를 그대로 던진다")
    void reservedCallRethrowsOtherFailures() {
        IllegalStateException failure = new IllegalStateException(SECRET);

        assertThatThrownBy(() -> executor().executeReserved(AiFeature.UPLOAD_SCAN, ai -> {
            throw failure;
        })).isSameAs(failure);
    }

    @Test
    @DisplayName("cancelInCurrentTransaction을 트랜잭션 밖에서 부르면 예외다")
    void cancellationRequiresATransaction() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 3);

        assertThatThrownBy(() -> aiUsageService.cancelInCurrentTransaction(
                new AiUsageTicket(userId, AiFeature.UPLOAD_SCAN, TODAY)))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|3");
    }

    @Test
    @DisplayName("cancelInCurrentTransaction은 바깥 트랜잭션과 함께 확정되거나 되돌아간다")
    void cancellationJoinsTheOuterTransaction() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 3);
        AiUsageTicket ticket = new AiUsageTicket(userId, AiFeature.UPLOAD_SCAN, TODAY);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            aiUsageService.cancelInCurrentTransaction(ticket);
            status.setRollbackOnly();
        });
        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|3");

        transaction.executeWithoutResult(status -> aiUsageService.cancelInCurrentTransaction(ticket));
        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|2");
    }

    @Test
    @DisplayName("cancelInCurrentTransaction은 0 밑으로 내리지 않는다")
    void cancellationStopsAtZero() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 1);
        AiUsageTicket ticket = new AiUsageTicket(userId, AiFeature.UPLOAD_SCAN, TODAY);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> aiUsageService.cancelInCurrentTransaction(ticket));
        transaction.executeWithoutResult(status -> aiUsageService.cancelInCurrentTransaction(ticket));

        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|0");
    }
}
