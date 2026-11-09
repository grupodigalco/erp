package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;
import com.digalco.erp.provider.domain.exception.InvalidProviderTypeException;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.InvalidCurrencyException;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderCommercialDto.toDomain()")
class ProviderCommercialDtoTest {

    // The canonical commercial of this file is the one of the real provider 3366:
    // no commercial agent (the physical row keeps CODREP empty) and no shipping
    // service in the payload — the physical row stores 'Portes Pagados' in TIPPOR
    // because the write path defaults an absent shipping service to that label.
    private static ProviderCommercialDto baseDto(String agent, String currencyCode) {
        return new ProviderCommercialDto(
                "PROVIDER", "NONE", agent,
                TransportType.PAID, null, currencyCode);
    }

    private static ProviderCommercial domainInstance() {
        return ProviderCommercial.create(
                ProviderType.PROVIDER,
                IsoStatus.NONE,
                null,
                TransportType.PAID,
                null,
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
            assertThat(rebuilt).isEqualTo(original);
            assertThat(rebuilt.providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(rebuilt.isoStatus()).isEqualTo(IsoStatus.NONE);
            assertThat(rebuilt.agent())
                    .as("the real provider has no commercial agent")
                    .isNull();
            assertThat(rebuilt.transportType()).isEqualTo(TransportType.PAID);
            assertThat(rebuilt.shippingService())
                    .as("an absent shipping service stays null in the domain — the 'Portes Pagados' default belongs to the write path")
                    .isNull();
            assertThat(rebuilt.currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("from(domain) emits the constant names — the wire shape does not change")
        void from_domain_emitsTheConstantNames() {
            ProviderCommercialDto dto = ProviderCommercialDto.from(domainInstance());
            assertThat(dto.providerType()).isEqualTo("PROVIDER");
            assertThat(dto.isoStatus()).isEqualTo("NONE");
        }

        @Test
        @DisplayName("an agent and a shipping service are carried verbatim (the DTO contract is generic)")
        void agentAndShippingServiceCarried() {
            ProviderCommercial original = ProviderCommercial.create(
                    ProviderType.PROVIDER,
                    IsoStatus.NONE,
                    AgentName.create("Zoca"),
                    TransportType.PAID,
                    ShippingServiceName.create("Servicio Normal"),
                    Currency.EUR);

            ProviderCommercial rebuilt = ProviderCommercialDto.from(original).toDomain();

            assertThat(rebuilt.agent()).isEqualTo(AgentName.create("Zoca"));
            assertThat(rebuilt.shippingService()).isEqualTo(ShippingServiceName.create("Servicio Normal"));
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

    @Nested
    @DisplayName("wire tokens — the domain factory owns the parsing")
    class WireTokens {

        @Test
        @DisplayName("an unknown providerType token raises InvalidProviderTypeException (malformed payload)")
        void unknownProviderTypeRejected() {
            ProviderCommercialDto d = new ProviderCommercialDto(
                    "XYZ", "NONE", null, TransportType.PAID, null, "EUR");
            assertThatThrownBy(d::toDomain)
                    .isInstanceOf(InvalidProviderTypeException.class)
                    .hasMessageContaining("XYZ");
        }

        @Test
        @DisplayName("an unknown isoStatus token raises InvalidIsoStatusException (malformed payload)")
        void unknownIsoStatusRejected() {
            ProviderCommercialDto d = new ProviderCommercialDto(
                    "PROVIDER", "FOO", null, TransportType.PAID, null, "EUR");
            assertThatThrownBy(d::toDomain)
                    .isInstanceOf(InvalidIsoStatusException.class)
                    .hasMessageContaining("FOO");
        }

        @Test
        @DisplayName("the token is trimmed and upper-cased defensively by the domain factory")
        void tokenIsNormalised() {
            ProviderCommercialDto d = new ProviderCommercialDto(
                    " provider ", " none ", null, TransportType.PAID, null, "EUR");
            assertThat(d.toDomain().providerType()).isEqualTo(ProviderType.PROVIDER);
            assertThat(d.toDomain().isoStatus()).isEqualTo(IsoStatus.NONE);
        }
    }
}
