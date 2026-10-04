package com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.GroupCode;

public final class GroupCodeColumnTranslator {

    static String toColumn(GroupCode groupCode) {
        if (groupCode == null) {
            return "";
        }
        return String.valueOf(groupCode.value());
    }

    public static GroupCode toDomain(String codter) {
        if (codter == null || codter.isEmpty()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(codter);
            if (parsed <= 0) {
                return null;
            }
            return new GroupCode(parsed);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private GroupCodeColumnTranslator() {
    }
}