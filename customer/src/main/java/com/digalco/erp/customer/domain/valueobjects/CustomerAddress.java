package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.address.Apartment;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.address.Floor;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.address.Province;
import com.digalco.erp.shared.domain.valueobjects.address.StreetName;
import com.digalco.erp.shared.domain.valueobjects.address.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.address.StreetType;

public record CustomerAddress(
        StreetType streetType,
        StreetName streetName,
        StreetNumber streetNumber,
        Floor floor,
        Apartment apartment,
        City city,
        PostalCode postalCode,
        Province province,
        Country country) {

    public CustomerAddress {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CustomerAddress create(
            String streetType,
            String streetName,
            String streetNumber,
            String floor,
            String apartment,
            String city,
            String postalCode,
            String province,
            String addressCountryCode,
            String addressCountryName) {
        Country resolved = Country.create(addressCountryCode, addressCountryName);
        Province resolvedProvince = Province.create(province);

        return new CustomerAddress(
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