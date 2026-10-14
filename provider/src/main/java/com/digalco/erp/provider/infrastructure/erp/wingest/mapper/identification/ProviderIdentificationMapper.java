package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.MappingUtils;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;

public final class ProviderIdentificationMapper {

    private static final int NOM_MAX = 100;

    private ProviderIdentificationMapper() {
    }

    public static void toEntity(ProviderEntity entity, ProviderIdentification id) {
        entity.setCodpro(id.code().value());
        var w = entity.getIdentification();
        w.setNom(MappingUtils.truncate(id.legalName().value(), NOM_MAX));
        w.setCif(ProviderCifColumnTranslator.toColumn(id));
        w.setTipodni(ProviderTipodniColumnTranslator.toColumn(id.identificationType()));
        w.setTipivacl2(ProviderResidenceTypeColumnTranslator.toColumn(id.residenceType()));
        w.setTipiva(ProviderVatRegimeColumnTranslator.toColumn(id.vatRegime()));
        if (id.vatRegime() != null) {
            w.setRegiva(id.vatRegime().code());
        }
        if (id.financialExpenseRate() != null) {
            w.setTangasfin(id.financialExpenseRate().value());
        }
    }

    public static ProviderIdentification toDomain(ProviderEntity entity,
                                                  PostalCodeProjection postalProjection) {
        var id = entity.getIdentification();
        Country country = resolveCountry(entity, postalProjection);
        return new ProviderIdentification(
                new Code(entity.getCodpro()),
                country,
                ProviderResidenceTypeColumnTranslator.toDomain(id.getTipivacl2()),
                ProviderCifColumnTranslator.toDomain(id.getCif(), country),
                ProviderTipodniColumnTranslator.toDomain(id.getTipodni()),
                PersonType.LEGAL,
                ProviderVatRegimeColumnTranslator.toDomain(id.getRegiva()),
                ProviderFinancialExpenseRateColumnTranslator.toDomain(id.getTangasfin()),
                false,
                new LegalName(MappingUtils.nz(id.getNom())),
                new TradeName(""));
    }

    static Country resolveCountry(ProviderEntity entity, PostalCodeProjection postalProjection) {
        if (postalProjection != null) {
            return new Country(
                    new CountryCode(postalProjection.countryCode()),
                    postalProjection.country());
        }
        Integer tipivacl2 = entity.getIdentification().getTipivacl2();
        String cif = entity.getIdentification().getCif();
        if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
            return new Country(CountryCode.SPAIN, null);
        }
        if (cif == null || cif.length() < 2) {
            return new Country(CountryCode.SPAIN, null);
        }
        return new Country(new CountryCode(cif.substring(0, 2)), null);
    }
}
