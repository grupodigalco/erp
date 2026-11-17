package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.shipping;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.Carrier;
import com.digalco.erp.purchase.note.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.note.domain.model.vo.Tracking;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityForeignCurrency;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityShipping;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.currency.PurchaseNoteForeignCurrencyMapper;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.CommercialReadDefaults;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyConversion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class PurchaseNoteShippingMapper {

    private PurchaseNoteShippingMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null) {
            return;
        }
        writeShipping(entity, note, shippingDetails);
    }

    // An absent shipping is data, not the absence of data: an update clears the block to the
    // documented defaults instead of keeping the shipment of the previous version.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null) {
            clearShipping(entity.getShipping());
            return;
        }
        writeShipping(entity, note, shippingDetails);
    }

    private static void writeShipping(PurchaseNoteEntity entity, PurchaseNote note,
                                      ShippingDetails shippingDetails) {
        PurchaseNoteEntityShipping target = entity.getShipping();
        target.setCodtra(shippingDetails.carrier() == null ? 0 : shippingDetails.carrier().code().value());
        target.setTippor(MappingUtils.truncate(shippingDetails.transportType().name(),
                PurchaseNoteDefaults.TIPPOR_MAX));
        target.setImppor(freightCost(shippingDetails, note));
        target.setTracking(MappingUtils.truncate(trackingCode(shippingDetails), PurchaseNoteDefaults.TRACKING_MAX));
        target.setPeso(shippingDetails.weight() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : DecimalScales.scale(shippingDetails.weight().kilograms(), DecimalScales.COLUMN_SCALE));
        // The domain does not transport the volume of the shipment.
        target.setVol(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
    }

    private static void clearShipping(PurchaseNoteEntityShipping target) {
        target.setCodtra(0);
        target.setTippor("");
        target.setImppor(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setTracking("");
        target.setPeso(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setVol(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
    }

    // The purchase header has no address columns and no package count column, so the block of the
    // shipping of a purchase note carries neither of them (ADR-063).
    public static ShippingDetails toDomain(PurchaseNoteEntityShipping shipping,
                                           PurchaseNoteEntityForeignCurrency foreignCurrency,
                                           Currency currency) {
        // A legacy row written with nulls comes back without the group: the freight of a
        // foreign currency document is then absent, and the caller maps it to zero.
        BigDecimal freightValue = PurchaseNoteForeignCurrencyMapper.toDomainAmount(currency,
                shipping.getImppor(), foreignCurrency == null ? null : foreignCurrency.getGasfindiv());
        return new ShippingDetails(
                toDomainTransportType(shipping.getTippor()),
                toDomainCarrier(shipping.getCodtra()),
                toDomainWeight(shipping.getPeso()),
                toDomainTracking(shipping.getTracking()),
                toDomainAmount(freightValue, currency));
    }

    // The freight is stored in the base currency column, so the write path converts it exactly
    // like the other totals (ADR-063 D8).
    private static BigDecimal freightCost(ShippingDetails shippingDetails, PurchaseNote note) {
        Amount freightCost = shippingDetails.freightCost();
        if (freightCost == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        BigDecimal exchangeRate = note.currency() == null ? null : note.currency().exchangeRate().rate();
        return CurrencyConversion.toBaseCurrency(freightCost.value(), exchangeRate,
                DecimalScales.COLUMN_SCALE);
    }

    private static String trackingCode(ShippingDetails shippingDetails) {
        Tracking tracking = shippingDetails.tracking();
        if (tracking == null || tracking.code() == null) {
            return "";
        }
        return tracking.code();
    }

    private static TransportType toDomainTransportType(String tippor) {
        if (tippor == null) {
            return CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE;
        }
        return switch (tippor.trim().toUpperCase(Locale.ROOT)) {
            case "DUE" -> TransportType.DUE;
            case "PAID" -> TransportType.PAID;
            default -> CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE;
        };
    }

    private static Carrier toDomainCarrier(Integer codtra) {
        if (codtra == null || codtra == 0) {
            return null;
        }
        return new Carrier(new Code(codtra), ShippingServiceName.create(null));
    }

    private static Weight toDomainWeight(BigDecimal peso) {
        if (peso == null) {
            return Weight.ZERO;
        }
        // ADR-007 bypass: the weight comes from an already persisted row, so a legacy negative
        // value is rehydrated verbatim — the read path never throws.
        return new Weight(peso.setScale(PurchaseNoteDefaults.WEIGHT_SCALE, RoundingMode.HALF_UP));
    }

    // The purchase header has no column for the tracking URL, so the URL is always absent.
    private static Tracking toDomainTracking(String trackingCode) {
        String code = MappingUtils.nullIfBlank(trackingCode);
        if (code == null) {
            return null;
        }
        return new Tracking(code, null);
    }

    private static Amount toDomainAmount(BigDecimal value, Currency currency) {
        if (value == null) {
            return null;
        }
        // ADR-007 bypass: the freight comes from an already persisted row, so a legacy negative
        // amount is rehydrated verbatim — the read path never throws.
        return new Amount(value.setScale(2, RoundingMode.HALF_UP), currency);
    }
}
