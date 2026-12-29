package com.cashnest.global.error.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.global.response.FailResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExceptionDetailsResponseTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void respondsWithDetailsOfException() {
        List<FailResponse.Detail> details = List.of(
                new FailResponse.Detail("items[1].categoryId", "카테고리를 찾을 수 없습니다."),
                new FailResponse.Detail("items[3].categoryId", "카테고리를 찾을 수 없습니다."));
        ApplicationException exception = new ApplicationException(SystemExceptionCode.BAD_REQUEST, details);

        assertThat(exception.getDetails()).isEqualTo(details);
        assertThat(handler.handleBase(exception).getBody().details()).isEqualTo(details);
    }

    @Test
    void detailsAreEmptyWhenNotGiven() {
        ApplicationException exception = new ApplicationException(SystemExceptionCode.BAD_REQUEST);

        assertThat(exception.getDetails()).isEmpty();
        assertThat(handler.handleBase(exception).getBody().details()).isEmpty();
    }
}
