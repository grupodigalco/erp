package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderCommercial composite VO")
class ProviderCommercialTest {

    private static AgentName agent() {
        return AgentName.create("María López");
    }

    private static ShippingServiceName shippingService() {
        return ShippingServiceName.create("SEUR151");
    }

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) preserves every supplied component wrapped in its VO")
        void create_preservesEveryComponent() {
            ProviderCommercial commercial = ProviderCommercial.create(
                    ProviderType.PROVIDER,
                    IsoStatus.CERTIFICATE_APPROVED,
                    agent(),
                    TransportType.PAID,
                    shippingService(),
                    Currency.EUR);

            assertThat(commercial.providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(commercial.isoStatus()).isEqualTo(IsoStatus.CERTIFICATE_APPROVED);
            assertThat(commercial.agent()).isEqualTo(agent());
            assertThat(commercial.transportType()).isEqualTo(TransportType.PAID);
            assertThat(commercial.shippingService()).isEqualTo(shippingService());
            assertThat(commercial.currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("every TransportType enum value is accepted")
        void acceptsEveryTransportTypeValue() {
            for (TransportType transport : TransportType.values()) {
                ProviderCommercial commercial = new ProviderCommercial(
                        null, null, null, transport, null, null);
                assertThat(commercial.transportType()).isEqualTo(transport);
            }
        }
    }

    @Nested
    @DisplayName("factory invariants — the fields with no ERP default")
    class FactoryInvariants {

        @Test
        @DisplayName("null isoStatus → InvalidProviderException(isoStatus)")
        void nullIsoStatus_rejected() {
            assertThatThrownBy(() -> ProviderCommercial.create(
                    ProviderType.PROVIDER,
                    null,
                    agent(),
                    TransportType.PAID,
                    shippingService(),
                    Currency.EUR))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("isoStatus"));
        }

        @Test
        @DisplayName("null currency → InvalidProviderException(currency)")
        void nullCurrency_rejected() {
            assertThatThrownBy(() -> ProviderCommercial.create(
                    ProviderType.PROVIDER,
                    IsoStatus.CERTIFICATE_APPROVED,
                    agent(),
                    TransportType.PAID,
                    shippingService(),
                    null))
                    .isInstanceOf(InvalidProviderException.class)
                    .satisfies(ex -> assertThat(((InvalidProviderException) ex).fieldName())
                            .isEqualTo("currency"));
        }

        @Test
        @DisplayName("the fields with an ERP default stay optional (providerType, agent, transportType, shippingService)")
        void defaultedFields_stayOptional() {
            ProviderCommercial commercial = ProviderCommercial.create(
                    null,
                    IsoStatus.NONE,
                    null,
                    null,
                    null,
                    Currency.EUR);
            assertThat(commercial.providerType()).isNull();
            assertThat(commercial.agent()).isNull();
            assertThat(commercial.transportType()).isNull();
            assertThat(commercial.shippingService()).isNull();
        }
    }

    @Nested
    @DisplayName("canonical construction (new ProviderCommercial(...))")
    class CanonicalConstruction {

        @Test
        @DisplayName("canonical constructor accepts all-nulls verbatim — Entity → Domain path")
        void canonicalCtor_acceptsAllNulls() {
            ProviderCommercial commercial = new ProviderCommercial(
                    null, null, null, null, null, null);

            assertThat(commercial.providerType()).isNull();
            assertThat(commercial.isoStatus()).isNull();
            assertThat(commercial.agent()).isNull();
            assertThat(commercial.transportType()).isNull();
            assertThat(commercial.shippingService()).isNull();
            assertThat(commercial.currency()).isNull();
        }

        @Test
        @DisplayName("canonical constructor does not validate inner VOs (ADR-007 delegation)")
        void canonicalCtor_doesNotValidateInnerVos() {
            // Inner VOs like AgentName.create("") would throw InvalidNameException,
            // but the canonical constructor skips validation entirely — that is the
            // Entity → Domain path, where the entity is responsible for shape.
            ProviderCommercial commercial = new ProviderCommercial(
                    ProviderType.PROVIDER,
                    IsoStatus.NONE,
                    null,
                    TransportType.PAID,
                    null,
                    Currency.EUR);

            assertThat(commercial.agent()).isNull();
            assertThat(commercial.shippingService()).isNull();
        }
    }
}