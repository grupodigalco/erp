package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNotePostalCodeResolver (the delivery postal code against the catalogue)")
class SalesNotePostalCodeResolverTest {

    private static final String POSTAL_CODE = "15010";

    private static final String COUNTRY_CODE = "ES";

    private static final String COUNTRY_NAME = "España";

    private final LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);

    private final SalesNotePostalCodeResolver resolver =
            new SalesNotePostalCodeResolver(locatePostalCodeUseCase);

    @Test
    @DisplayName("resolves an absent projection without consulting the catalogue when the note carries no address")
    void resolve_without_an_address_returns_an_absent_projection_without_consulting_the_catalogue() {
        PostalCodeProjection projection = resolver.resolve(null);

        assertThat(projection).isNull();
        verify(locatePostalCodeUseCase, never()).locate(any(), any());
    }

    @Test
    @DisplayName("resolves an absent projection without consulting the catalogue when the address carries no postal code")
    void resolve_without_a_postal_code_returns_an_absent_projection_without_consulting_the_catalogue() {
        PostalCodeProjection projection = resolver.resolve(anAddress(null, aCountry()));

        assertThat(projection).isNull();
        verify(locatePostalCodeUseCase, never()).locate(any(), any());
    }

    @Test
    @DisplayName("rejects an address whose country carries no code instead of failing on the strategy factory")
    void resolve_without_a_country_code_rejects_the_address() {
        Address address = anAddress(POSTAL_CODE, new Country(null, COUNTRY_NAME));

        assertThatThrownBy(() -> resolver.resolve(address))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("shippingDetails.deliveryAddress.country");
        verify(locatePostalCodeUseCase, never()).locate(any(), any());
    }

    @Test
    @DisplayName("resolves the catalogue projection of a known postal code")
    void resolve_with_a_known_postal_code_returns_the_catalogue_projection() {
        PostalCodeProjection expected =
                new PostalCodeProjection(POSTAL_CODE, "A Coruña", "A Coruña", COUNTRY_NAME, COUNTRY_CODE);
        when(locatePostalCodeUseCase.locate(any(Country.class), eq(POSTAL_CODE)))
                .thenReturn(new Result.Ok<>(expected));

        PostalCodeProjection projection = resolver.resolve(anAddress(POSTAL_CODE, aCountry()));

        assertThat(projection).isEqualTo(expected);
    }

    @Test
    @DisplayName("raises SalesNotePostalCodeNotFoundException when the postal code does not exist")
    void resolve_with_an_unknown_postal_code_raises_the_not_found_exception() {
        when(locatePostalCodeUseCase.locate(any(Country.class), eq(POSTAL_CODE)))
                .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));

        assertThatThrownBy(() -> resolver.resolve(anAddress(POSTAL_CODE, aCountry())))
                .isInstanceOf(SalesNotePostalCodeNotFoundException.class)
                .hasMessageContaining(POSTAL_CODE);
    }

    @Test
    @DisplayName("raises InvalidSalesNoteValueException when the postal code is invalid")
    void resolve_with_an_invalid_postal_code_raises_the_invalid_value_exception() {
        when(locatePostalCodeUseCase.locate(any(Country.class), eq(POSTAL_CODE)))
                .thenReturn(new Result.Error<>(new PostalCodeError.Validation("unknown value")));

        assertThatThrownBy(() -> resolver.resolve(anAddress(POSTAL_CODE, aCountry())))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining(POSTAL_CODE);
    }

    @Test
    @DisplayName("raises SalesNotePostalCodeLookupException when the catalogue fails technically")
    void resolve_with_a_technical_catalogue_failure_raises_the_lookup_exception() {
        when(locatePostalCodeUseCase.locate(any(Country.class), eq(POSTAL_CODE)))
                .thenReturn(new Result.Error<>(new PostalCodeError.Technical("the catalogue is unreachable")));

        assertThatThrownBy(() -> resolver.resolve(anAddress(POSTAL_CODE, aCountry())))
                .isInstanceOf(SalesNotePostalCodeLookupException.class)
                .hasMessageContaining("the catalogue is unreachable");
    }

    private static Address anAddress(String postalCode, Country country) {
        return new Address(null, null, null, null, null, null,
                postalCode == null ? null : new PostalCode(postalCode), null, country);
    }

    private static Country aCountry() {
        return new Country(CountryCode.SPAIN, COUNTRY_NAME);
    }
}
