package com.digalco.erp.purchase.domain.model;

import com.digalco.erp.purchase.domain.model.vo.Channel;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.ProviderCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PurchaseNote {

    private final PurchaseNoteId id;
    private final Channel channel;
    private final LocalDate issueDate;
    private final ProviderCode providerCode;
    private final PaymentMethodCode paymentMethodCode;
    private final MonetaryAmount taxableBase;
    private final MonetaryAmount vatAmount;
    private final MonetaryAmount totalAmount;
    private final List<PurchaseNoteLine> lines;

    public PurchaseNote(PurchaseNoteId id, Channel channel, LocalDate issueDate, ProviderCode providerCode,
                        PaymentMethodCode paymentMethodCode, MonetaryAmount taxableBase, MonetaryAmount vatAmount,
                        MonetaryAmount totalAmount, List<PurchaseNoteLine> lines) {
        this.id = id;
        this.channel = channel;
        this.issueDate = issueDate;
        this.providerCode = providerCode;
        this.paymentMethodCode = paymentMethodCode;
        this.taxableBase = taxableBase;
        this.vatAmount = vatAmount;
        this.totalAmount = totalAmount;
        this.lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public static PurchaseNote create(PurchaseNoteId id, Channel channel, LocalDate issueDate, ProviderCode providerCode,
                                      PaymentMethodCode paymentMethodCode, MonetaryAmount taxableBase,
                                      MonetaryAmount vatAmount, MonetaryAmount totalAmount,
                                      List<PurchaseNoteLine> lines) {
        requireNonNull(id, "id");
        requireNonNull(channel, "channel");
        requireNonNull(issueDate, "issueDate");
        requireNonNull(providerCode, "providerCode");
        requireNonNull(paymentMethodCode, "paymentMethodCode");
        requireNonNull(taxableBase, "taxableBase");
        requireNonNull(vatAmount, "vatAmount");
        requireNonNull(totalAmount, "totalAmount");

        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("a purchase note must have at least one line");
        }

        MonetaryAmount lineSum = sumLineTaxableAmounts(lines);
        if (taxableBase.compareTo(lineSum) != 0) {
            throw new IllegalArgumentException(
                    "purchase note taxable base " + taxableBase.value() + " does not match the sum of its lines "
                            + lineSum.value());
        }

        return new PurchaseNote(id, channel, issueDate, providerCode, paymentMethodCode, taxableBase, vatAmount,
                totalAmount, lines);
    }

    private static void requireNonNull(Object value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException("purchase note " + fieldName + " must not be null");
        }
    }

    private static MonetaryAmount sumLineTaxableAmounts(List<PurchaseNoteLine> lines) {
        BigDecimal sum = BigDecimal.ZERO;
        for (PurchaseNoteLine line : lines) {
            sum = sum.add(line.taxableAmount().value());
        }
        return MonetaryAmount.create(sum);
    }

    public PurchaseNoteId id() {
        return id;
    }

    public Channel channel() {
        return channel;
    }

    public LocalDate issueDate() {
        return issueDate;
    }

    public ProviderCode providerCode() {
        return providerCode;
    }

    public PaymentMethodCode paymentMethodCode() {
        return paymentMethodCode;
    }

    public MonetaryAmount taxableBase() {
        return taxableBase;
    }

    public MonetaryAmount vatAmount() {
        return vatAmount;
    }

    public MonetaryAmount totalAmount() {
        return totalAmount;
    }

    public List<PurchaseNoteLine> lines() {
        return lines;
    }

    // Identity is the exercise plus the note number only, so the aggregate matches the persistence key.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PurchaseNote note)) {
            return false;
        }
        return id == null ? note.id == null : id.equals(note.id);
    }

    @Override
    public int hashCode() {
        return id == null ? 0 : id.hashCode();
    }

    @Override
    public String toString() {
        return "PurchaseNote{id=" + id + ", channel=" + channel + ", issueDate=" + issueDate + ", providerCode="
                + providerCode + ", paymentMethodCode=" + paymentMethodCode + ", taxableBase=" + taxableBase
                + ", vatAmount=" + vatAmount + ", totalAmount=" + totalAmount + ", lines=" + lines + '}';
    }
}
