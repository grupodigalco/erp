package com.digalco.erp.customer.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.others.OthersMapper;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;

public final class ColumnResolvers {

    // Cap mirrors @Column(length=20) on CustomerEntityIdentification.cif.
    // The cap is per table and lives in the module that owns the column.
    public static final int CIF_MAX = 20;

    private ColumnResolvers() {
    }

    public static String toColumn(CustomerIdentification id) {
        return CifColumnTranslator.toColumn(id.vatNumber().value(), id.country().code());
    }

    static String toColumn(Currency currency) {
        return OthersMapper.toColumn(currency);
    }
}
