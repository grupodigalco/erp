package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing;

import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;

import java.util.Map;
import java.util.Optional;

public final class BillingSeriesColumnTranslator {

    // This class is the only place that knows how Wingest writes the billing series in
    // albfacca.SERFAC. The public REST contract speaks the semantic tokens of BillingSeries,
    // never these physical integers.
    private static final Map<BillingSeries, Integer> COLUMN_BY_SERIES = Map.of(
            BillingSeries.MAIN, 1,
            BillingSeries.RECTIFYING, 2,
            BillingSeries.REVERSE_CHARGE, 3);

    private static final Map<Integer, BillingSeries> SERIES_BY_COLUMN = Map.of(
            1, BillingSeries.MAIN,
            2, BillingSeries.RECTIFYING,
            3, BillingSeries.REVERSE_CHARGE);

    private BillingSeriesColumnTranslator() {
    }

    public static int toColumn(BillingSeries series) {
        return COLUMN_BY_SERIES.get(series);
    }

    // Lenient read path: an absent or unknown physical value means "absent", never an exception.
    public static Optional<BillingSeries> toDomain(Integer columnValue) {
        if (columnValue == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(SERIES_BY_COLUMN.get(columnValue));
    }
}
