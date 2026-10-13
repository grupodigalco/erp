package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial.CommercialMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.CifColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.CountryColumnResolver;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.GroupCodeColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.IdentificationMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.VatRegimeColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.WithholdingRateColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others.OthersMapper;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;

import java.math.BigDecimal;

public final class ColumnResolvers {

    public static final int CIF_MAX = CifColumnTranslator.CIF_MAX;

    private ColumnResolvers() {
    }

    public static String resolveCif(CustomerIdentification id) {
        return CifColumnTranslator.toColumn(id);
    }

    public static CountryCode resolveCountryCode(CustomerEntity entity) {
        return CountryColumnResolver.resolveCountryCode(entity);
    }

    static String resolveTipcli(CustomerTypeName type, CustomerIdentification id) {
        return CommercialMapper.resolveTipcli(type, id);
    }

    static String resolveTipivacli(VatRegime vatRegime) {
        return VatRegimeColumnTranslator.toColumn(vatRegime);
    }

    static boolean resolveTaxInvestment(CustomerEntity entity) {
        return IdentificationMapper.resolveTaxInvestment(entity.getCommercial().getTipcli());
    }

    static String resolveCoddiv(Currency currency) {
        return OthersMapper.resolveCoddiv(currency);
    }

    static GroupCode resolveGroupCode(String codter) {
        return GroupCodeColumnTranslator.toDomain(codter);
    }

    static VatRegime resolveVatRegime(String regiva) {
        return VatRegimeColumnTranslator.toDomain(regiva);
    }

    static WithholdingRate resolveWithholdings(BigDecimal tanirpf) {
        return WithholdingRateColumnTranslator.toDomain(tanirpf);
    }
}