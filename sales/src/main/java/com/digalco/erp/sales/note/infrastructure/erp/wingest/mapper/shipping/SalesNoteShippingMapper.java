package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.shipping;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityForeignCurrency;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityShipping;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency.SalesNoteForeignCurrencyMapper;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.CommercialReadDefaults;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyConversion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class SalesNoteShippingMapper {

    private SalesNoteShippingMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note, PostalCodeProjection postalCode) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null) {
            return;
        }
        writeShipping(entity, note, shippingDetails, postalCode);
    }

    // An absent shipping is data, not the absence of data: an update clears the block to the
    // documented defaults instead of keeping the shipment of the previous version.
    public static void updateEntity(SalesNoteEntity entity, SalesNote note, PostalCodeProjection postalCode) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null) {
            clearShipping(entity.getShipping());
            return;
        }
        writeShipping(entity, note, shippingDetails, postalCode);
    }

    private static void writeShipping(SalesNoteEntity entity,
                                      SalesNote note,
                                      ShippingDetails shippingDetails,
                                      PostalCodeProjection postalCode) {
        SalesNoteEntityShipping target = entity.getShipping();
        target.setCodposenv(MappingUtils.truncate(postalCode(shippingDetails, postalCode),
                SalesNoteDefaults.CODPOSENV_MAX));
        // The domain transports neither the shipping zone nor the owner data of the shipment.
        target.setCodzonenv("");
        target.setUsuprop("");
        target.setFircli4("");
        target.setCodtra(shippingDetails.carrier() == null ? 0 : shippingDetails.carrier().code().value());
        target.setTippor(MappingUtils.truncate(shippingDetails.transportType().name(),
                SalesNoteDefaults.TIPPOR_MAX));
        target.setImppor(freightCost(shippingDetails, note));
        target.setTracking(MappingUtils.truncate(trackingCode(shippingDetails), SalesNoteDefaults.TRACKING_MAX));
        target.setWebtracking(MappingUtils.truncate(trackingUrl(shippingDetails),
                SalesNoteDefaults.WEBTRACKING_MAX));
        target.setPeso(shippingDetails.weight() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : DecimalScales.scale(shippingDetails.weight().kilograms(), DecimalScales.COLUMN_SCALE));
    }

    private static void clearShipping(SalesNoteEntityShipping target) {
        target.setCodposenv("");
        target.setCodzonenv("");
        target.setUsuprop("");
        target.setFircli4("");
        target.setCodtra(0);
        target.setTippor("");
        target.setImppor(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setTracking("");
        target.setWebtracking("");
        target.setPeso(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
    }

    public static ShippingDetails toDomain(SalesNoteEntityShipping shipping,
                                           SalesNoteEntityForeignCurrency foreignCurrency,
                                           Currency currency) {
        // A legacy row written with nulls comes back without the group: the freight of a
        // foreign currency document is then absent, and the caller maps it to zero.
        BigDecimal freightValue = SalesNoteForeignCurrencyMapper.toDomainAmount(currency,
                shipping.getImppor(), foreignCurrency == null ? null : foreignCurrency.getGasfindiv());
        return new ShippingDetails(
                toDomainTransportType(shipping.getTippor()),
                // The header stores the delivery postal code only: the full address is not part
                // of the note header.
                null,
                toDomainCarrier(shipping.getCodtra()),
                // The package count is not part of the note header.
                null,
                toDomainWeight(shipping.getPeso()),
                toDomainTracking(shipping.getTracking(), shipping.getWebtracking()),
                toDomainAmount(freightValue, currency));
    }

    // The freight is stored in the base currency column, so the write path converts it exactly
    // like the other totals (D8).
    private static BigDecimal freightCost(ShippingDetails shippingDetails, SalesNote note) {
        Amount freightCost = shippingDetails.freightCost();
        if (freightCost == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        BigDecimal exchangeRate = note.currency() == null ? null : note.currency().exchangeRate().rate();
        return CurrencyConversion.toBaseCurrency(freightCost.value(), exchangeRate,
                DecimalScales.COLUMN_SCALE);
    }

    // The delivery postal code is external reference data: the catalogue owns its canonical form,
    // so the projection is the source of truth and the domain value is only the fallback.
    private static String postalCode(ShippingDetails shippingDetails, PostalCodeProjection projection) {
        if (projection != null) {
            return projection.postalCode() == null ? "" : projection.postalCode();
        }
        Address address = shippingDetails.deliveryAddress();
        if (address == null || address.postalCode() == null) {
            return "";
        }
        return address.postalCode().value() == null ? "" : address.postalCode().value();
    }

    private static String trackingCode(ShippingDetails shippingDetails) {
        Tracking tracking = shippingDetails.tracking();
        if (tracking == null || tracking.code() == null) {
            return "";
        }
        return tracking.code();
    }

    private static String trackingUrl(ShippingDetails shippingDetails) {
        Tracking tracking = shippingDetails.tracking();
        if (tracking == null || tracking.url() == null) {
            return "";
        }
        return tracking.url();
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
        return new Weight(peso.setScale(3, RoundingMode.HALF_UP));
    }

    private static Tracking toDomainTracking(String trackingCode, String trackingUrl) {
        String code = MappingUtils.nullIfBlank(trackingCode);
        if (code == null && MappingUtils.nullIfBlank(trackingUrl) == null) {
            return null;
        }
        return new Tracking(code, MappingUtils.nullIfBlank(trackingUrl));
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
