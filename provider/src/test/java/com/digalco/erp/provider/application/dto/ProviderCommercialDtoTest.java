package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderCommercialDto.toDomain()")
class ProviderCommercialDtoTest {

    private static ProviderCommercialDto baseDto(String agent, String currencyCode) {
        return new ProviderCommercialDto(
                ProviderType.PROVIDER, IsoStatus.NONE, agent,
                TransportType.PAID, "Servicio Normal", currencyCode);
    }

    private static ProviderCommercial domainInstance() {
        return ProviderCommercial.create(
                ProviderType.PROVIDER,
                IsoStatus.NONE,
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                Currency.EUR);
    }

    @Nested
    @DisplayName("from(domain) round-trip")
    class FromDomainRoundTrip {

        @Test
        @DisplayName("from(domain) followed by toDomain() returns an equivalent ProviderCommercial")
        void from_domain_thenToDomain_returnsEquivalent() {
            ProviderCommercial original = domainInstance();
            ProviderCommercialDto dto = ProviderCommercialDto.from(original);
            ProviderCommercial rebuilt = dto.toDomain();
            assertThat(rebuilt.providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(rebuilt.isoStatus()).isEqualTo(IsoStatus.NONE);
            assertThat(rebuilt.agent()).isEqualTo(AgentName.create("Zoca"));
            assertThat(rebuilt.transportType()).isEqualTo(TransportType.PAID);
            assertThat(rebuilt.shippingService()).isEqualTo(ShippingServiceName.create("Servicio Normal"));
            assertThat(rebuilt.currency()).isEqualTo(Currency.EUR);
        }
    }

    @Nested
    @DisplayName("toDomain() validation propagation")
    class ValidationPropagation {

        @Test
        @DisplayName("blank agent in DTO raises InvalidNameException (agent invariant)")
        void blankAgentRejected() {
            assertThatThrownBy(() -> baseDto("", "EUR").toDomain())
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("agent"));
        }

        @Test
        @DisplayName("unknown currencyCode 'JPY' raises InvalidCurrencyException (DomainException → 422)")
        void unknownCurrencyRejected() {
            assertThatThrownBy(() -> baseDto("Zoca", "JPY").toDomain())
                    .isInstanceOf(InvalidCurrencyException.class)
                    .hasMessageContaining("JPY");
        }

        @Test
        @DisplayName("null currencyCode defaults to EUR (Datom-protocol convention, mirrors customer)")
        void nullCurrencyCodeDefaultsToEur() {
            ProviderCommercialDto d = baseDto("Zoca", null);
            assertThat(d.toDomain().currency()).isEqualTo(Currency.EUR);
        }
    }
}