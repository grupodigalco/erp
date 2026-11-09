package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial.CommercialMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.GroupCodeColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.IdentificationMapper;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification.WithholdingRateColumnTranslator;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others.OthersMapper;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatRegimeColumnTranslator;

import java.math.BigDecimal;

public final class ColumnResolvers {

    // Cap mirrors @Column(length=20) on CustomerEntityIdentification.cif.
    // The cap is per table and lives in the module that owns the column.
    public static final int CIF_MAX = 20;

    private ColumnResolvers() {
    }

    public static String resolveCif(CustomerIdentification id) {
        return CifColumnTranslator.toColumn(id.vatNumber().value(), id.country().code());
    }

    static String resolveTipcli(CustomerTypeName type, CustomerIdentification id) {
        return CommercialMapper.resolveTipcli(type, id);
    }

    static String resolveTipivacli(VatRegime vatRegime) {
        return VatRegimeColumnTranslator.toVatTypeColumn(vatRegime);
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