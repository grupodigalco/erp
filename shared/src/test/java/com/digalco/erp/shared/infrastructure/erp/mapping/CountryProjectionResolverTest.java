package com.digalco.erp.shared.infrastructure.erp.mapping;

import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.InvalidCountryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CountryProjectionResolver (PostalCodeProjection → Country)")
class CountryProjectionResolverTest {

    @Test
    @DisplayName("projection with code 'ES' and name 'España' → Country(code='ES', name='España')")
    void projection_with_code_and_name_builds_country() {
        PostalCodeProjection projection = new PostalCodeProjection(
                "15010", "A Coruña", "A Coruña", "España", "ES");

        Country country = CountryProjectionResolver.toCountry(projection);

        assertThat(country.code().value()).isEqualTo("ES");
        assertThat(country.name()).isEqualTo("España");
    }

    @Test
    @DisplayName("projection with a blank country name → Country(code, name=null)")
    void projection_with_blank_name_builds_country_with_null_name() {
        PostalCodeProjection projection = new PostalCodeProjection(
                "15010", "A Coruña", "A Coruña", "   ", "ES");

        Country country = CountryProjectionResolver.toCountry(projection);

        assertThat(country.code().value()).isEqualTo("ES");
        assertThat(country.name())
                .as("the country name is optional — a blank name collapses to null (ADR-007 bypass)")
                .isNull();
    }

    @Test
    @DisplayName("projection with an invalid alpha-2 ('ESP') → InvalidCountryException")
    void projection_with_invalid_alpha2_throws_InvalidCountryException() {
        PostalCodeProjection projection = new PostalCodeProjection(
                "15010", "A Coruña", "A Coruña", "España", "ESP");

        assertThatThrownBy(() -> CountryProjectionResolver.toCountry(projection))
                .isInstanceOf(InvalidCountryException.class);
    }

    @Test
    @DisplayName("projection with a lowercase alpha-2 ('pt') → code normalised to 'PT'")
    void projection_with_lowercase_alpha2_normalises_the_code() {
        PostalCodeProjection projection = new PostalCodeProjection(
                "1000-001", "Lisboa", "Lisboa", "Portugal", "pt");

        Country country = CountryProjectionResolver.toCountry(projection);

        assertThat(country.code().value())
                .as("CountryCode.create normalises the alpha-2 — trim + uppercase")
                .isEqualTo("PT");
    }
}
