package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomerCommercial}.
 * <p>
 * This composite VO carries only <em>bridge-policy</em> values that are
 * passed straight through to the external ERP. The domain does not
 * validate them — that responsibility belongs to the infrastructure layer
 * and the ERP Externo itself. Tests therefore focus on construction
 * (happy path) and confirm all fields are preserved.
 */
@DisplayName("CustomerCommercial composite VO")
class CustomerCommercialTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) preserves every supplied component verbatim")
        void factory_preservesEveryComponent() {
            List<Integer> days = List.of(15, 30);
            CustomerCommercial c = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    "Recibo 30 días",
                    days,
                    new BigDecimal("1500.00"),
                    "Cliente Final",
                    "Zoca",
                    TransportType.PAID,
                    "Servicio Normal");
            assertThat(c.billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.paymentMethod()).isEqualTo("Recibo 30 días");
            assertThat(c.paymentDays()).containsExactly(15, 30);
            assertThat(c.creditRisk()).isEqualByComparingTo("1500.00");
            assertThat(c.customerType()).isEqualTo("Cliente Final");
            assertThat(c.agent()).isEqualTo("Zoca");
            assertThat(c.transportType()).isEqualTo(TransportType.PAID);
            assertThat(c.shippingService()).isEqualTo("Servicio Normal");
        }

        @Test
        @DisplayName("record-style construction is also accepted (no domain validation)")
        void canonical_ctor_works() {
            CustomerCommercial c = new CustomerCommercial(
                    null, null, null, null, null, null, null, null);
            assertThat(c.billingType()).isNull();
            assertThat(c.paymentMethod()).isNull();
            assertThat(c.paymentDays()).isNull();
            assertThat(c.creditRisk()).isNull();
            assertThat(c.customerType()).isNull();
            assertThat(c.agent()).isNull();
            assertThat(c.transportType()).isNull();
            assertThat(c.shippingService()).isNull();
        }

        @Test
        @DisplayName("every BillingType and TransportType enum value is accepted")
        void acceptsEveryEnumValue() {
            for (BillingType bt : BillingType.values()) {
                for (TransportType tt : TransportType.values()) {
                    CustomerCommercial c = new CustomerCommercial(
                            bt, null, null, null, null, null, tt, null);
                    assertThat(c.billingType()).isEqualTo(bt);
                    assertThat(c.transportType()).isEqualTo(tt);
                }
            }
        }
    }
}