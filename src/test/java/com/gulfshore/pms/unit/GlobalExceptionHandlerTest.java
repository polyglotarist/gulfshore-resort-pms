package com.gulfshore.pms.unit;

import com.gulfshore.pms.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void optimisticLock_is409WithAFriendlyMessage() {
        ProblemDetail pd = handler.handleOptimisticLock(new ObjectOptimisticLockingFailureException("Room", 1L));

        assertThat(pd.getStatus()).isEqualTo(409);
        assertThat(pd.getTitle()).isEqualTo("Concurrent update");
        assertThat(pd.getProperties()).containsKey("timestamp");
    }

    @Test
    void constraintViolation_is409_withoutLeakingSqlDetails() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("could not execute statement",
                new SQLException("ERROR: conflicting key value violates exclusion constraint \"no_double_booking\""));

        ProblemDetail pd = handler.handleDataIntegrity(ex);

        assertThat(pd.getStatus()).isEqualTo(409);
        assertThat(pd.getTitle()).isEqualTo("Conflicting data");
        assertThat(pd.getDetail()).doesNotContain("no_double_booking");
    }
}
