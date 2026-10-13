package com.digalco.erp.shared.domain.valueobjects.address;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public record Address(
        StreetType streetType,
        StreetName streetName,
        StreetNumber streetNumber,
        Floor floor,
        Apartment apartment,
        City city,
        PostalCode postalCode,
        Province province,
        Country country) {

    public Address {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Address create(
            String streetType,
            String streetName,
            String streetNumber,
            String floor,
            String apartment,
            String city,
            String postalCode,
            String province,
            String countryCode,
            String countryName) {
        Country resolved = Country.create(countryCode, countryName);
        Province resolvedProvince = Province.create(province);

        return new Address(
                StreetType.create(streetType),
                StreetName.create(streetName),
                StreetNumber.create(streetNumber),
                Floor.create(floor),
                Apartment.create(apartment),
                City.create(city),
                PostalCode.create(postalCode),
                resolvedProvince,
                resolved);
    }
}