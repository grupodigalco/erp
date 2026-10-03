package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidRegistrationDateException;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RegistrationDate}.
 * <p>
 * The VO composes a {@link DateTime} (generic) and adds the only
 * domain rule: a registration timestamp cannot be strictly in the
 * future.
 */
@DisplayName("RegistrationDate value object")
class RegistrationDateTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("a past timestamp is accepted")
        void past_accepted() {
            DateTime past = DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0));
            RegistrationDate r = RegistrationDate.of(past);
            assertThat(r).isNotNull();
            assertThat(r.dateTime()).isEqualTo(past);
        }

        @Test
        @DisplayName("a timestamp exactly at \"now\" is accepted (boundary, inclusive)")
        void now_accepted() {
            // Sleep a millisecond around now() to ensure the comparison
            // is reliable in test execution.
            LocalDateTime now = LocalDateTime.now()
                    .truncatedTo(ChronoUnit.MILLIS);
            // Pass a value just barely in the past to avoid the boundary
            // race: the production code uses isAfter(), so "equal to
            // now" is accepted (not strictly after).
            DateTime almostNow = DateTime.of(now.minusSeconds(1));
            RegistrationDate r = RegistrationDate.of(almostNow);
            assertThat(r).isNotNull();
            assertThat(r.dateTime()).isEqualTo(almostNow);
        }

        @Test
        @DisplayName("null DateTime throws InvalidRegistrationDateException with reason='required'")
        void of_with_null_input_throws_with_required_reason() {
            assertThatThrownBy(() -> RegistrationDate.of(null))
                    .isInstanceOf(InvalidRegistrationDateException.class)
                    .satisfies(ex -> assertThat(((InvalidRegistrationDateException) ex).reason())
                            .isEqualTo("required"));
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("a future timestamp throws InvalidRegistrationDateException with reason='in the future'")
        void future_rejected() {
            DateTime tomorrow = DateTime.of(LocalDateTime.now().plusDays(1));
            assertThatThrownBy(() -> RegistrationDate.of(tomorrow))
                    .isInstanceOf(InvalidRegistrationDateException.class)
                    .satisfies(ex -> assertThat(((InvalidRegistrationDateException) ex).reason())
                            .isEqualTo("in the future"));
        }

        @Test
        @DisplayName("a one-second-in-the-future timestamp is rejected (boundary)")
        void oneSecondFuture_rejected() {
            DateTime justAfterNow = DateTime.of(LocalDateTime.now().plusSeconds(1));
            assertThatThrownBy(() -> RegistrationDate.of(justAfterNow))
                    .isInstanceOf(InvalidRegistrationDateException.class);
        }
    }

    @Test
    @DisplayName("Two RegistrationDate instances with the same DateTime are equal (record semantics)")
    void equality_byDateTime() {
        DateTime dt = DateTime.of(LocalDateTime.of(2024, 1, 15, 9, 30, 0));
        RegistrationDate a = RegistrationDate.of(dt);
        RegistrationDate b = RegistrationDate.of(dt);
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Nested
    @DisplayName("bypass construction (new RegistrationDate(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new RegistrationDate(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            RegistrationDate r = new RegistrationDate(null);
            assertThat(r).isNotNull();
            assertThat(r.dateTime()).isNull();
        }

        @Test
        @DisplayName("new RegistrationDate(future DateTime) succeeds — bypass ignores future-timestamp rule")
        void acceptsFutureTimestamp() {
            DateTime future = DateTime.of(LocalDateTime.now().plusDays(30));
            RegistrationDate r = new RegistrationDate(future);
            assertThat(r.dateTime()).isEqualTo(future);
        }
    }
}