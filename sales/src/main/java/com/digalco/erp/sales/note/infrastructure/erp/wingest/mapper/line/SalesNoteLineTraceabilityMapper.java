package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityTraceability;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class SalesNoteLineTraceabilityMapper {

    // The serial numbers of a line travel in a single text column separated by this character.
    // Wingest stores them comma separated and without spaces (e.g. "GM0SBQHB,GM0SB3AQ,GM0SB36E").
    private static final String SERIAL_SEPARATOR = ",";

    // The read path tolerates the semicolon the bridge used to write: the rows already stored in
    // the database keep the legacy separator, so both delimiters are accepted when rehydrating.
    private static final String SERIAL_SEPARATOR_PATTERN = "[,;]";

    private SalesNoteLineTraceabilityMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line, SalesNote note) {
        SalesNoteLineEntityTraceability target = entity.getTraceability();
        target.setSerie(serialNumbers(line));
        if (!isForeignCurrency(note)) {
            // The Wingest DDL forbids null in these columns, so a line without foreign currency
            // persists zero. An update reuses the entity loaded from the database, so the columns
            // are cleared explicitly: a line that went from a foreign currency to euros would
            // otherwise keep the old amounts.
            clearForeignCurrency(target);
            return;
        }
        LineCommercialPricing pricing = line == null ? null : line.pricing();
        target.setPrediv(amount(pricing == null ? null : pricing.unitPrice()));
        target.setSubtotdiv(amount(pricing == null ? null : pricing.lineTotal()));
        // PUNVERDIV is an amount column and the domain has no source for it (D6): the honest
        // value is zero. The exchange rate travels in ULTVAL of the header and in
        // DocumentCurrency, so nobody should turn this column back into a rate.
        target.setPunverdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
    }

    private static void clearForeignCurrency(SalesNoteLineEntityTraceability target) {
        BigDecimal zero = SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE);
        target.setPrediv(zero);
        target.setSubtotdiv(zero);
        target.setPunverdiv(zero);
    }

    public static List<SerialNumber> toDomainSerialNumbers(SalesNoteLineEntity entity) {
        String serie = entity.getTraceability().getSerie();
        List<SerialNumber> serialNumbers = new ArrayList<>();
        if (serie == null || serie.isBlank()) {
            return serialNumbers;
        }
        for (String part : serie.split(SERIAL_SEPARATOR_PATTERN)) {
            String value = part.trim();
            if (value.isEmpty()) {
                continue;
            }
            serialNumbers.add(new SerialNumber(value));
        }
        return serialNumbers;
    }

    private static boolean isForeignCurrency(SalesNote note) {
        return note != null && note.currency() != null && note.currency().currency() != Currency.EUR;
    }

    private static String serialNumbers(SalesNoteLine line) {
        if (line == null || line.serialNumbers() == null || line.serialNumbers().isEmpty()) {
            return "";
        }
        StringBuilder serie = new StringBuilder();
        for (SerialNumber serialNumber : line.serialNumbers()) {
            if (serialNumber == null || serialNumber.value() == null) {
                continue;
            }
            if (serie.length() > 0) {
                serie.append(SERIAL_SEPARATOR);
            }
            serie.append(serialNumber.value());
        }
        return serie.toString();
    }

    private static BigDecimal amount(Amount value) {
        if (value == null || value.value() == null) {
            return SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE);
        }
        return SalesNoteDefaults.scale(value.value(), SalesNoteDefaults.AMOUNT_SCALE);
    }
}
