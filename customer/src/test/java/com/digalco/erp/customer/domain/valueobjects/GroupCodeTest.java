package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidGroupCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link GroupCode}.
 *
 * <p>The factory accepts {@code null} (no group) or any {@code int > 0}.
 * The contract mirrors {@link com.digalco.erp.shared.domain.valueobjects.Code}
 * but is nullable: Datom allows a customer to be standalone (no group
 * parent), which the bridge persists as the empty {@code codter} default.
 */
@DisplayName("GroupCode value object")
class GroupCodeTest {

    @Nested
    @DisplayName("factory: of(Integer)")
    class Factory {

        @Test
        @DisplayName("null → null (customer does not belong to a group)")
        void null_passesThrough() {
            assertThat(GroupCode.of(null)).isNull();
        }

        @Test
        @DisplayName("positive integer → wraps the value")
        void positive_wrapsValue() {
            assertThat(GroupCode.of(12345)).isEqualTo(new GroupCode(12345));
        }

        @Test
        @DisplayName("1 → wraps (boundary, smallest legal value)")
        void one_wrapsValue() {
            assertThat(GroupCode.of(1)).isEqualTo(new GroupCode(1));
        }

        @Test
        @DisplayName("Integer.MAX_VALUE → wraps (no DDL overflow on varchar(12))")
        void maxInt_wrapsValue() {
            assertThat(GroupCode.of(Integer.MAX_VALUE))
                    .isEqualTo(new GroupCode(Integer.MAX_VALUE));
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidInvariant {

        @Test
        @DisplayName("0 → InvalidGroupCodeException")
        void zero_throws() {
            assertThatThrownBy(() -> GroupCode.of(0))
                    .isInstanceOf(InvalidGroupCodeException.class);
        }

        @Test
        @DisplayName("-1 → InvalidGroupCodeException")
        void negative_throws() {
            assertThatThrownBy(() -> GroupCode.of(-1))
                    .isInstanceOf(InvalidGroupCodeException.class);
        }

        @Test
        @DisplayName("Integer.MIN_VALUE → InvalidGroupCodeException")
        void minInt_throws() {
            assertThatThrownBy(() -> GroupCode.of(Integer.MIN_VALUE))
                    .isInstanceOf(InvalidGroupCodeException.class);
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two VOs with the same value are equal")
        void equalByValue() {
            assertThat(new GroupCode(42)).isEqualTo(new GroupCode(42));
            assertThat(new GroupCode(42)).hasSameHashCodeAs(new GroupCode(42));
        }

        @Test
        @DisplayName("two VOs with different values are NOT equal")
        void notEqualByValue() {
            assertThat(new GroupCode(42)).isNotEqualTo(new GroupCode(43));
        }
    }
}