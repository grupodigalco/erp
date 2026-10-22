package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerCommercial composite VO")
class CustomerCommercialTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) preserves every supplied component wrapped in its VO")
        void factory_preservesEveryComponent() {
            CustomerCommercial c = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.EUR);
            assertThat(c.billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.creditRisk()).isEqualTo(CreditRisk.of(new BigDecimal("1500.00")));
            assertThat(c.customerType()).isEqualTo(CustomerTypeName.create("Cliente Final"));
            assertThat(c.agent()).isEqualTo(AgentName.create("Zoca"));
            assertThat(c.transportType()).isEqualTo(TransportType.PAID);
            assertThat(c.shippingService()).isEqualTo(ShippingServiceName.create("Servicio Normal"));
            assertThat(c.currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("every BillingType and TransportType enum value is accepted")
        void acceptsEveryEnumValue() {
            for (BillingType bt : BillingType.values()) {
                for (TransportType tt : TransportType.values()) {
                    CustomerCommercial c = new CustomerCommercial(
                            bt, null, null, null, tt, null, null);
                    assertThat(c.billingType()).isEqualTo(bt);
                    assertThat(c.transportType()).isEqualTo(tt);
                }
            }
        }
    }

    @Nested
    @DisplayName("canonical construction (new CustomerCommercial(...))")
    class CanonicalConstruction {

        @Test
        @DisplayName("canonical constructor accepts all-nulls verbatim — Entity → Domain path")
        void canonicalCtor_acceptsAllNulls() {
            CustomerCommercial c = new CustomerCommercial(null, null, null, null, null, null, null);
            assertThat(c.billingType()).isNull();
            assertThat(c.creditRisk()).isNull();
            assertThat(c.customerType()).isNull();
            assertThat(c.agent()).isNull();
            assertThat(c.transportType()).isNull();
            assertThat(c.shippingService()).isNull();
            assertThat(c.currency()).isNull();
        }
    }
}
