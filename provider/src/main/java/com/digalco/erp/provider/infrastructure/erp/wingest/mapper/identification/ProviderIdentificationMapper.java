package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.infrastructure.erp.mapping.CountryProjectionResolver;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.CountryCodeResolver;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatRegimeColumnTranslator;

public final class ProviderIdentificationMapper {

    private static final int NOM_MAX = 100;

    private ProviderIdentificationMapper() {
    }

    public static void toEntity(ProviderEntity entity, ProviderIdentification id) {
        entity.setCodpro(id.code().value());
        var w = entity.getIdentification();
        w.setNom(MappingUtils.truncate(id.legalName().value(), NOM_MAX));
        w.setCif(CifColumnTranslator.toColumn(id.vatNumber().value(), id.country().code()));
        w.setTipodni(ProviderTipodniColumnTranslator.toColumn(id.identificationType()));
        w.setTipivacl2(ProviderResidenceTypeColumnTranslator.toColumn(id.residenceType()));
        w.setTipiva(VatRegimeColumnTranslator.toVatTypeColumn(id.vatRegime()));
        if (id.vatRegime() != null) {
            w.setRegiva(VatRegimeColumnTranslator.toRegivaColumn(id.vatRegime()));
        }
        if (id.financialExpenseRate() != null) {
            w.setTangasfin(id.financialExpenseRate().value());
        }
    }

    public static ProviderIdentification toDomain(ProviderEntity entity,
                                                  PostalCodeProjection postalProjection) {
        var id = entity.getIdentification();
        Country country = toDomainCountry(entity, postalProjection);
        return new ProviderIdentification(
                new Code(entity.getCodpro()),
                country,
                ProviderResidenceTypeColumnTranslator.toDomain(id.getTipivacl2()),
                CifColumnTranslator.toDomain(id.getCif(), country),
                ProviderTipodniColumnTranslator.toDomain(id.getTipodni()),
                PersonType.LEGAL,
                VatRegimeColumnTranslator.toDomain(id.getRegiva()),
                ProviderFinancialExpenseRateColumnTranslator.toDomain(id.getTangasfin()),
                false,
                MappingUtils.valueObjectOrNull(id.getNom(), LegalName::create),
                // The provider read path has no ERP source for the trade name: absence is null, never an empty value object (ADR-007).
                null);
    }

    static Country toDomainCountry(ProviderEntity entity, PostalCodeProjection postalProjection) {
        if (postalProjection != null) {
            return CountryProjectionResolver.toCountry(postalProjection);
        }
        Integer tipivacl2 = entity.getIdentification().getTipivacl2();
        String cif = entity.getIdentification().getCif();
        return new Country(CountryCodeResolver.resolve(tipivacl2, cif), null);
    }
}
