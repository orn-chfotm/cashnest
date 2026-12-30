package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.service.UploadQueue;
import com.cashnest.upload.service.UploadService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 접수 커밋과 대기 목록 등록 사이에 취소가 끝나는 경합. 대기 자리는 2다. */
class UploadCancelRaceTest extends UploadTestSupport {

    @MockitoSpyBean
    private UploadQueue spiedQueue;

    @Autowired
    private UploadService uploadService;

    @Test
    @DisplayName("등록 직전에 취소가 끝나면 지운 작업이 대기 자리를 차지하지 않는다")
    void cancelledBeforeRegistrationDoesNotTakeASlot() throws Exception {
        FakeWork running = gated();
        accept(newUserId(), aiDraft(running));
        running.awaitStarted();
        long userId = newUserId();
        AtomicBoolean cancelled = new AtomicBoolean();
        // 업로드 행은 커밋됐고 작업은 아직 대기 목록에 없는 때에 취소를 끝낸다
        doAnswer(invocation -> {
            if (cancelled.compareAndSet(false, true)) {
                uploadService.cancel(userId, invocation.getArgument(0));
            }
            return invocation.callRealMethod();
        }).when(spiedQueue).offer(anyLong(), any());
        FakeWork removed = gated();

        UploadResponse response = accept(userId, aiDraft(removed));

        assertThat(cancelled).isTrue();
        assertThat(response.status()).isEqualTo(UploadStatus.QUEUED);
        assertThat(row(response.id())).isNull();
        assertThat(used(userId)).isZero();

        // 처리 중 1개 뒤의 두 자리가 모두 비어 있어야 한다
        FakeWork first = gated();
        accept(newUserId(), aiDraft(first));
        FakeWork second = gated();
        UploadResponse last = accept(newUserId(), aiDraft(second));

        running.release();
        first.release();
        second.release();
        awaitStatus(last.id(), "READY");
        assertThat(removed.calls).hasValue(0);
    }
}
