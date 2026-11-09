package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial.TipcliColumnResolver;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatRegimeColumnTranslator;

public final class IdentificationMapper {

    private static final String TIPCLI_DIS2 = "DIS2";
    private static final int NOM_MAX = 120;
    private static final int NOMCOM_MAX = 50;

    public static void toEntity(CustomerEntity entity, CustomerIdentification id) {
        entity.setCodcli(id.code().value());
        CustomerEntityIdentification w = entity.getIdentification();
        w.setNom(MappingUtils.truncate(id.legalName().value(), NOM_MAX));
        w.setNomcom(MappingUtils.truncate(id.tradeName().value(), NOMCOM_MAX));
        w.setCif(CifColumnTranslator.toColumn(id.vatNumber().value(), id.country().code()));
        w.setTipodni(TipodniColumnTranslator.toColumn(id.identificationType()));
        w.setTipivacl2(ResidenceTypeColumnTranslator.toColumn(id.residenceType()));
        w.setTipivacli(VatRegimeColumnTranslator.toVatTypeColumn(id.vatRegime()));
        w.setCodter(GroupCodeColumnTranslator.toColumn(id.groupCode()));
        w.setEsvies(id.identificationType() == IdentificationType.NIF_IVA);
        if (id.vatRegime() != null) {
            w.setRegiva(VatRegimeColumnTranslator.toRegivaColumn(id.vatRegime()));
        }
        if (id.withholdings() != null) {
            w.setTanirpf(id.withholdings().value());
        }
    }

    public static CustomerIdentification toDomain(CustomerEntity entity,
                                              PostalCodeProjection postalProjection,
                                              String commercialTipcli) {
        CustomerEntityIdentification id = entity.getIdentification();
        Country country = CountryColumnResolver.resolveCountry(entity, postalProjection);
        return new CustomerIdentification(
                new Code(entity.getCodcli()),
                country,
                ResidenceTypeColumnTranslator.toDomain(id.getTipivacl2()),
                CifColumnTranslator.toDomain(id.getCif(), country),
                TipodniColumnTranslator.toDomain(id.getTipodni()),
                PersonTypeColumnResolver.toDomain(commercialTipcli),
                VatRegimeColumnTranslator.toDomain(id.getRegiva()),
                WithholdingRateColumnTranslator.toDomain(id.getTanirpf()),
                resolveTaxInvestment(commercialTipcli),
                MappingUtils.valueObjectOrNull(id.getNom(), LegalName::create),
                MappingUtils.valueObjectOrNull(id.getNomcom(), TradeName::create),
                TipcliColumnResolver.resolveActivity(commercialTipcli),
                GroupCodeColumnTranslator.toDomain(id.getCodter()));
    }

    public static boolean resolveTaxInvestment(String commercialTipcli) {
        return TIPCLI_DIS2.equals(commercialTipcli);
    }

    private IdentificationMapper() {
    }
}