package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.result.Result;

import java.util.Objects;

public final class SalesNotePostalCodeResolver {

    private static final String COUNTRY_FIELD = "shippingDetails.deliveryAddress.country";

    private static final String POSTAL_CODE_FIELD = "shippingDetails.deliveryAddress.postalCode";

    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public SalesNotePostalCodeResolver(LocatePostalCodeUseCase locatePostalCodeUseCase) {
        // The catalogue is a mandatory collaborator: without it the delivery postal code would
        // reach the external ERP unvalidated, so the wiring fails here and not silently later.
        this.locatePostalCodeUseCase = Objects.requireNonNull(locatePostalCodeUseCase,
                "The postal code catalogue is mandatory");
    }

    // The delivery address and its postal code are optional in the contract: a note that carries
    // none has nothing to resolve, so the catalogue is not consulted and the persistence layer
    // receives an absent projection.
    public PostalCodeProjection resolve(Address deliveryAddress) {
        if (deliveryAddress == null) {
            return null;
        }
        PostalCode postalCode = deliveryAddress.postalCode();
        if (postalCode == null || postalCode.value() == null || postalCode.value().isBlank()) {
            return null;
        }
        Country country = deliveryAddress.country();
        if (country == null || country.code() == null) {
            // The catalogue is looked up by country, so an address without a country code cannot
            // be resolved: the payload is rejected instead of failing on the strategy factory.
            throw new InvalidSalesNoteValueException(COUNTRY_FIELD,
                    country == null ? null : country.name(),
                    "the country of the delivery address is required to resolve the postal code");
        }
        return switch (locatePostalCodeUseCase.locate(country, postalCode.value())) {
            case Result.Ok<PostalCodeProjection, PostalCodeError> ok -> ok.value();
            case Result.Error<PostalCodeProjection, PostalCodeError> error ->
                    throw postalCodeFailure(error.cause(), postalCode.value(), country);
        };
    }

    // The sealed error of the catalogue decides what the sync reports: an unknown postal code is
    // a rule of the payload, an invalid one is a defect of the payload and a technical one is a
    // defect of the ERP, never of the caller.
    private static RuntimeException postalCodeFailure(PostalCodeError error,
                                                       String postalCode,
                                                       Country country) {
        return switch (error) {
            case PostalCodeError.NotFound notFound ->
                    new SalesNotePostalCodeNotFoundException(postalCode, country.code().value());
            case PostalCodeError.Validation validation ->
                    new InvalidSalesNoteValueException(POSTAL_CODE_FIELD, postalCode, validation.message());
            case PostalCodeError.Technical technical ->
                    new SalesNotePostalCodeLookupException(technical.message());
        };
    }
}
