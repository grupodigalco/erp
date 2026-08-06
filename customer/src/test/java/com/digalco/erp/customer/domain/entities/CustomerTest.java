package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Customer aggregate")
class CustomerTest {

    private static Code code() { return Code.of(42); }
    private static LegalName legalName() { return new LegalName("ACME S.A."); }
    private static TradeName tradeName() { return new TradeName("ACME Store"); }
    private static VatNumber vatNumber() { return VatNumber.of(CountryCode.ES, "12345678E"); }

    @Nested
    @DisplayName("full factory — happy path")
    class FullFactory {

        @Test
        @DisplayName("returns a Customer with the supplied billingType")
        void fullFactory_returnsCustomerWithSuppliedBillingType() {
            Customer c = Customer.create(
                    code(), legalName(), tradeName(), vatNumber(), BillingType.MONTHLY);
            assertThat(c.code()).isEqualTo(code());
            assertThat(c.legalName()).isEqualTo(legalName());
            assertThat(c.tradeName()).isEqualTo(tradeName());
            assertThat(c.vatNumber()).isEqualTo(vatNumber());
            assertThat(c.billingType()).isEqualTo(BillingType.MONTHLY);
        }

        @Test
        @DisplayName("accepts every declared BillingType")
        void acceptsEveryBillingType() {
            for (BillingType bt : BillingType.values()) {
                Customer c = Customer.create(
                        code(), legalName(), tradeName(), vatNumber(), bt);
                assertThat(c.billingType()).isEqualTo(bt);
            }
        }
    }

    @Nested
    @DisplayName("default overload — DAILY")
    class DefaultOverload {

        @Test
        @DisplayName("omitting billingType defaults to BillingType.DAILY")
        void defaultOverload_usesDaily() {
            Customer c = Customer.create(code(), legalName(), tradeName(), vatNumber());
            assertThat(c.billingType()).isEqualTo(BillingType.DAILY);
        }

        @Test
        @DisplayName("default overload preserves all other fields")
        void defaultOverload_preservesAllOtherFields() {
            Customer c = Customer.create(code(), legalName(), tradeName(), vatNumber());
            assertThat(c.code()).isEqualTo(code());
            assertThat(c.legalName()).isEqualTo(legalName());
            assertThat(c.tradeName()).isEqualTo(tradeName());
            assertThat(c.vatNumber()).isEqualTo(vatNumber());
        }
    }

    @Nested
    @DisplayName("null rejections — every required field")
    class NullRejections {

        @Test
        @DisplayName("null code throws InvalidCustomerException(fieldName=code)")
        void nullCode_rejected() {
            assertThatThrownBy(() -> Customer.create(null, legalName(), tradeName(), vatNumber()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("code"));
        }

        @Test
        @DisplayName("null legalName throws InvalidCustomerException(fieldName=legalName)")
        void nullLegalName_rejected() {
            assertThatThrownBy(() -> Customer.create(code(), null, tradeName(), vatNumber()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("legalName"));
        }

        @Test
        @DisplayName("null tradeName throws InvalidCustomerException(fieldName=tradeName)")
        void nullTradeName_rejected() {
            assertThatThrownBy(() -> Customer.create(code(), legalName(), null, vatNumber()))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }

        @Test
        @DisplayName("null vatNumber throws InvalidCustomerException(fieldName=vatNumber)")
        void nullVatNumber_rejected() {
            assertThatThrownBy(() -> Customer.create(code(), legalName(), tradeName(), null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("vatNumber"));
        }

        @Test
        @DisplayName("null billingType in full overload throws InvalidCustomerException")
        void nullBillingType_fullOverload_rejected() {
            assertThatThrownBy(() -> Customer.create(
                    code(), legalName(), tradeName(), vatNumber(), null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("billingType"));
        }
    }

    @Nested
    @DisplayName("equality & accessors")
    class EqualityAndAccessors {

        @Test
        @DisplayName("two Customers with the same code are equal (DDD natural identifier)")
        void equality_byCode() {
            Customer a = Customer.create(code(), legalName(), tradeName(), vatNumber(),
                    BillingType.DAILY);
            Customer b = Customer.create(code(),
                    new LegalName("OTRA S.L."),
                    new TradeName("Otro"),
                    VatNumber.of(CountryCode.PT, "123456789"),
                    BillingType.MONTHLY);
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two Customers with different codes are not equal")
        void inequality_byDifferentCode() {
            Customer a = Customer.create(Code.of(1), legalName(), tradeName(), vatNumber());
            Customer b = Customer.create(Code.of(2), legalName(), tradeName(), vatNumber());
            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("accessors return the same VOs passed in (no defensive copies needed — VOs are immutable)")
        void accessors_returnSameVOs() {
            Code code = code();
            LegalName ln = legalName();
            TradeName tn = tradeName();
            VatNumber vn = vatNumber();
            Customer c = Customer.create(code, ln, tn, vn, BillingType.WEEKLY);
            assertThat(c.code()).isSameAs(code);
            assertThat(c.legalName()).isSameAs(ln);
            assertThat(c.tradeName()).isSameAs(tn);
            assertThat(c.vatNumber()).isSameAs(vn);
            assertThat(c.billingType()).isEqualTo(BillingType.WEEKLY);
        }

        @Test
        @DisplayName("Customer is not equal to null or other types")
        void inequality_otherTypes() {
            Customer c = Customer.create(code(), legalName(), tradeName(), vatNumber());
            assertThat(c).isNotEqualTo(null);
            assertThat(c).isNotEqualTo("Customer");
        }
    }
}
