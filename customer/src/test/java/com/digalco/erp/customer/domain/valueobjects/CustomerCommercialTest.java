package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CustomerCommercial}.
 * <p>
 * After the {@code CustomerPaymentMethod} refactor this composite VO
 * carries only <em>bridge-policy</em> values that are passed straight
 * through to the external ERP. The payment-method name and the optional
 * list of fixed payment days used to live here; they have moved to
 * {@code CustomerPaymentMethod} (now a top-level component on
 * {@code Customer}).
 * <p>
 * This composite performs no validation: each individual sub-VO
 * enforces its own structural invariants through its own factory. Tests
 * therefore focus on construction (happy path) and confirm every field
 * is wrapped in the right VO.
 */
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
        @DisplayName("record-style construction accepts nullables (composite enforces nothing)")
        void canonical_ctor_acceptsNulls() {
            CustomerCommercial c = new CustomerCommercial(
                    null, null, null, null, null, null, null);
            assertThat(c.billingType()).isNull();
            assertThat(c.creditRisk()).isNull();
            assertThat(c.customerType()).isNull();
            assertThat(c.agent()).isNull();
            assertThat(c.transportType()).isNull();
            assertThat(c.shippingService()).isNull();
            assertThat(c.currency()).isNull();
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
    @DisplayName("bypass construction (new CustomerCommercial(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerCommercial accepts all-nulls verbatim")
        void acceptsAllNulls() {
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

    @Nested
    @DisplayName("currency")
    class CurrencyField {

        @Test
        @DisplayName("create(...) preserves the supplied Currency (EUR, GBP or USD)")
        void factoryPreservesCurrency() {
            CustomerCommercial eur = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.EUR);
            assertThat(eur.currency()).isEqualTo(Currency.EUR);

            CustomerCommercial gbp = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.GBP);
            assertThat(gbp.currency()).isEqualTo(Currency.GBP);

            CustomerCommercial usd = CustomerCommercial.create(
                    BillingType.MONTHLY,
                    CreditRisk.of(new BigDecimal("1500.00")),
                    CustomerTypeName.create("Cliente Final"),
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.USD);
            assertThat(usd.currency()).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("canonical constructor accepts null currency (ADR-007 bypass path)")
        void canonicalCtorAcceptsNullCurrency() {
            CustomerCommercial c = new CustomerCommercial(
                    null, null, null, null, null, null, null);
            assertThat(c.currency()).isNull();
        }
    }
}
