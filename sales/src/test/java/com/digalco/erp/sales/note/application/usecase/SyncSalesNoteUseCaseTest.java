package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.result.Result;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("SyncSalesNoteUseCase (RF-7 sales note synchronization)")
class SyncSalesNoteUseCaseTest {

    private static final int CUSTOMER_CODE = 1001;

    private static final String PAYMENT_METHOD_NAME = SalesNoteDtoMother.PAYMENT_METHOD_NAME;

    private static final String PAYMENT_METHOD_CODE = "30";

    private static final String MISSING_SKU = "INEXISTENTE_999";

    // The canonical code of the catalogue for the postal code Datom sent: the projection is the
    // canonical form, never the raw value of the payload.
    private static final String CANONICAL_POSTAL_CODE = "15010";

    private static final String UNKNOWN_POSTAL_CODE = "99999";

    private static final String EXISTING_SKU = "SKU-1";

    private final ErpSalesNoteGateway gateway = mock(ErpSalesNoteGateway.class);

    private final SalesNoteDtoMapper mapper = new SalesNoteDtoMapper();

    private final LocateCustomerUseCase locateCustomerUseCase = mock(LocateCustomerUseCase.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final LocateProductUseCase locateProductUseCase = mock(LocateProductUseCase.class);

    private final LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);

    private final SalesNotePaymentMethodResolver paymentMethodResolver =
            new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase);

    private final SalesNotePostalCodeResolver postalCodeResolver =
            new SalesNotePostalCodeResolver(locatePostalCodeUseCase);

    private final SyncSalesNoteUseCase useCase =
            new SyncSalesNoteUseCase(gateway, mapper, locateCustomerUseCase, paymentMethodResolver,
                    locateProductUseCase, postalCodeResolver);

    // The note the gateway hands back after the write: it is the state the external ERP holds.
    private static final SalesNote REHYDRATED_NOTE =
            new SalesNoteDtoMapper().toDomain(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

    @BeforeEach
    void resolveThePaymentMethodByDefault() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection(PAYMENT_METHOD_CODE, PAYMENT_METHOD_NAME, false)));
        when(locateProductUseCase.existsBySku(any())).thenReturn(true);
        when(locatePostalCodeUseCase.locate(any(), any()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection(CANONICAL_POSTAL_CODE, "A Coruña",
                        "A Coruña", "España", "ES")));
        // The gateway hands back the note rehydrated from the persisted rows.
        when(gateway.create(any(), any(), any())).thenReturn(REHYDRATED_NOTE);
        when(gateway.update(any(), any(), any())).thenReturn(REHYDRATED_NOTE);
    }

    @Nested
    @DisplayName("AlreadyInvoiced")
    class AlreadyInvoiced {

        @Test
        @DisplayName("aborts with SalesNoteAlreadyInvoicedException when the note is invoiced in the external ERP")
        void execute_rejects_a_note_that_is_already_invoiced() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class)
                    .hasMessageContaining("2026/42");
        }

        @Test
        @DisplayName("never writes to the external ERP when the note is invoiced")
        void execute_never_writes_when_the_note_is_invoiced() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            verify(gateway, never()).update(any(), any(), any());
            verify(gateway, never()).create(any(), any(), any());
        }
    }

    @Nested
    @DisplayName("ExistingNotInvoiced")
    class ExistingNotInvoiced {

        @Test
        @DisplayName("updates the note and returns the rehydrated note")
        void execute_updates_an_existing_note() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            SalesNoteDto result = useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<SalesNote> captor = ArgumentCaptor.forClass(SalesNote.class);
            verify(gateway).update(captor.capture(), any(), any());
            verify(gateway, never()).create(any(), any(), any());
            assertThat(captor.getValue().id().exercise().value()).isEqualTo(2026);
            assertThat(captor.getValue().series().name()).isEqualTo("MAIN");
            assertThat(captor.getValue().id().number().value()).isEqualTo(42);
            assertThat(result.exercise()).isEqualTo(2026);
            assertThat(result.series()).isEqualTo("MAIN");
            assertThat(result.number()).isEqualTo(42);
        }

        @Test
        @DisplayName("looks the note up by its natural key: exercise and number")
        void execute_looks_the_note_up_by_its_natural_key() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            verify(gateway).findNoteStatus(SalesNoteId.create(2026, 42));
        }
    }

    @Nested
    @DisplayName("NotFound")
    class NotFound {

        @Test
        @DisplayName("creates the note and returns the rehydrated note")
        void execute_creates_a_note_that_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            SalesNoteDto result = useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<SalesNote> captor = ArgumentCaptor.forClass(SalesNote.class);
            verify(gateway).create(captor.capture(), any(), any());
            verify(gateway, never()).update(any(), any(), any());
            assertThat(captor.getValue().id().exercise().value()).isEqualTo(2026);
            assertThat(captor.getValue().series().name()).isEqualTo("MAIN");
            assertThat(captor.getValue().id().number().value()).isEqualTo(42);
            assertThat(result.exercise()).isEqualTo(2026);
            assertThat(result.series()).isEqualTo("MAIN");
            assertThat(result.number()).isEqualTo(42);
        }

        @Test
        @DisplayName("returns the note the gateway rehydrated, not the note that was sent")
        void execute_returns_the_rehydrated_note_of_the_gateway() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            SalesNoteDto result = useCase.execute(minimalValidNoteDto());

            assertThat(result).isEqualTo(new SalesNoteDtoMapper().toDto(REHYDRATED_NOTE));
        }
    }

    @Nested
    @DisplayName("CustomerExistence")
    class CustomerExistence {

        @Test
        @DisplayName("creates the note when the customer exists in the external ERP")
        void execute_creates_the_note_when_the_customer_exists() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            verify(gateway).create(any(), any(), any());
        }

        @Test
        @DisplayName("aborts with SalesNoteCustomerNotFoundException when the customer does not exist")
        void execute_rejects_a_note_whose_customer_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class)
                    .hasMessageContaining(String.valueOf(CUSTOMER_CODE));
        }

        @Test
        @DisplayName("never writes to the external ERP when the customer does not exist")
        void execute_never_writes_when_the_customer_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class);

            verify(gateway, never()).create(any(), any(), any());
            verify(gateway, never()).update(any(), any(), any());
        }

        @Test
        @DisplayName("the already invoiced guard wins over the customer existence check")
        void execute_reports_the_already_invoiced_note_before_the_customer_check() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        }
    }

    @Nested
    @DisplayName("PaymentMethodExistence")
    class PaymentMethodExistence {

        @Test
        @DisplayName("aborts with SalesNotePaymentMethodNotFoundException when the payment method does not exist")
        void execute_rejects_a_note_whose_payment_method_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPaymentMethod();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNotePaymentMethodNotFoundException.class)
                    .hasMessageContaining(PAYMENT_METHOD_NAME);
        }

        @Test
        @DisplayName("never writes to the external ERP when the payment method does not exist")
        void execute_never_writes_when_the_payment_method_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPaymentMethod();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNotePaymentMethodNotFoundException.class);

            verify(gateway, never()).create(any(), any(), any());
            verify(gateway, never()).update(any(), any(), any());
        }

        @Test
        @DisplayName("hands the resolved payment method projection to the gateway")
        void execute_hands_the_resolved_projection_to_the_gateway() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<PaymentMethodProjection> projection =
                    ArgumentCaptor.forClass(PaymentMethodProjection.class);
            verify(gateway).create(any(), projection.capture(), any());
            assertThat(projection.getValue().paymentMethodCode()).isEqualTo(PAYMENT_METHOD_CODE);
        }

        @Test
        @DisplayName("hands the resolved payment method projection to the gateway on an update")
        void execute_hands_the_resolved_projection_to_the_gateway_on_an_update() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, false, new BigDecimal("48.40"))));
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<PaymentMethodProjection> projection =
                    ArgumentCaptor.forClass(PaymentMethodProjection.class);
            verify(gateway).update(any(), projection.capture(), any());
            assertThat(projection.getValue().paymentMethodCode()).isEqualTo(PAYMENT_METHOD_CODE);
        }

        @Test
        @DisplayName("does not look the payment method up when the note carries none")
        void execute_does_not_look_the_payment_method_up_when_the_note_carries_none() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(SalesNoteDtoMother.aNoteDtoWithoutPaymentMethod(CUSTOMER_CODE));

            verify(locatePaymentMethodUseCase, never()).locate(any());
        }

        @Test
        @DisplayName("hands an absent projection to the gateway when the note carries no payment method")
        void execute_hands_an_absent_projection_to_the_gateway_when_the_note_carries_none() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(SalesNoteDtoMother.aNoteDtoWithoutPaymentMethod(CUSTOMER_CODE));

            ArgumentCaptor<PaymentMethodProjection> projection =
                    ArgumentCaptor.forClass(PaymentMethodProjection.class);
            verify(gateway).create(any(), projection.capture(), any());
            assertThat(projection.getValue()).isNull();
        }

        @Test
        @DisplayName("the already invoiced guard wins over the payment method existence check")
        void execute_reports_the_already_invoiced_note_before_the_payment_method_check() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();
            givenAnUnknownPaymentMethod();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        }

        @Test
        @DisplayName("the customer existence guard wins over the payment method existence check")
        void execute_reports_the_unknown_customer_before_the_payment_method_check() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());
            givenAnUnknownPaymentMethod();

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class);
        }

        @Test
        @DisplayName("aborts with a technical error when the payment method lookup fails")
        void execute_aborts_with_a_technical_error_when_the_payment_method_lookup_fails() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            when(locatePaymentMethodUseCase.locate(any()))
                    .thenReturn(new Result.Error<>(new PaymentMethodError.Technical("the catalogue is unreachable")));

            assertThatThrownBy(() -> useCase.execute(minimalValidNoteDto()))
                    .isInstanceOf(SalesNotePaymentMethodLookupException.class)
                    .isNotInstanceOf(com.digalco.erp.shared.domain.exception.DomainException.class);
            verify(gateway, never()).create(any(), any(), any());
        }
    }

    @Nested
    @DisplayName("PostalCodeExistence")
    class PostalCodeExistence {

        @Test
        @DisplayName("hands the resolved postal code projection to the gateway")
        void execute_hands_the_resolved_postal_code_projection_to_the_gateway() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                    CUSTOMER_CODE, SalesNoteDtoMother.SHIPPING_POSTAL_CODE));

            ArgumentCaptor<PostalCodeProjection> projection =
                    ArgumentCaptor.forClass(PostalCodeProjection.class);
            verify(gateway).create(any(), any(), projection.capture());
            assertThat(projection.getValue().postalCode()).isEqualTo(CANONICAL_POSTAL_CODE);
        }

        @Test
        @DisplayName("aborts with SalesNotePostalCodeNotFoundException when the postal code does not exist")
        void execute_rejects_a_note_whose_postal_code_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPostalCode();

            assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                    CUSTOMER_CODE, UNKNOWN_POSTAL_CODE)))
                    .isInstanceOf(SalesNotePostalCodeNotFoundException.class)
                    .hasMessageContaining(UNKNOWN_POSTAL_CODE);
        }

        @Test
        @DisplayName("never writes to the external ERP when the postal code does not exist")
        void execute_never_writes_when_the_postal_code_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPostalCode();

            assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                    CUSTOMER_CODE, UNKNOWN_POSTAL_CODE)))
                    .isInstanceOf(SalesNotePostalCodeNotFoundException.class);

            verify(gateway, never()).create(any(), any(), any());
            verify(gateway, never()).update(any(), any(), any());
        }

        @Test
        @DisplayName("hands an absent projection to the gateway when the note carries no shipping details")
        void execute_hands_an_absent_projection_to_the_gateway_when_the_note_carries_no_shipping() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(minimalValidNoteDto());

            ArgumentCaptor<PostalCodeProjection> projection =
                    ArgumentCaptor.forClass(PostalCodeProjection.class);
            verify(gateway).create(any(), any(), projection.capture());
            assertThat(projection.getValue()).isNull();
            verify(locatePostalCodeUseCase, never()).locate(any(), any());
        }

        @Test
        @DisplayName("the payment method existence guard wins over the postal code existence check")
        void execute_reports_the_unknown_payment_method_before_the_postal_code_check() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPaymentMethod();
            givenAnUnknownPostalCode();

            assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                    CUSTOMER_CODE, UNKNOWN_POSTAL_CODE)))
                    .isInstanceOf(SalesNotePaymentMethodNotFoundException.class);
        }

        @Test
        @DisplayName("the customer existence guard wins over the postal code existence check")
        void execute_reports_the_unknown_customer_before_the_postal_code_check() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());
            givenAnUnknownPostalCode();

            assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDtoWithShippingAddress(
                    CUSTOMER_CODE, UNKNOWN_POSTAL_CODE)))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("ProductExistence")
    class ProductExistence {

        @Test
        @DisplayName("aborts with SalesNoteProductNotFoundException when a line product does not exist")
        void execute_rejects_a_note_whose_product_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownProduct();

            assertThatThrownBy(() -> useCase.execute(noteDtoWithSku(MISSING_SKU)))
                    .isInstanceOf(SalesNoteProductNotFoundException.class)
                    .hasMessageContaining(MISSING_SKU);
        }

        @Test
        @DisplayName("never writes to the external ERP when a line product does not exist")
        void execute_never_writes_when_a_product_does_not_exist() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownProduct();

            assertThatThrownBy(() -> useCase.execute(noteDtoWithSku(MISSING_SKU)))
                    .isInstanceOf(SalesNoteProductNotFoundException.class);

            verify(gateway, never()).create(any(), any(), any());
            verify(gateway, never()).update(any(), any(), any());
        }

        @Test
        @DisplayName("creates the note when every line product exists")
        void execute_creates_the_note_when_every_product_exists() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();

            useCase.execute(noteDtoWithSku(EXISTING_SKU));

            verify(gateway).create(any(), any(), any());
        }

        @Test
        @DisplayName("the already invoiced guard wins over the product existence check")
        void execute_reports_the_already_invoiced_note_before_the_product_check() {
            when(gateway.findNoteStatus(any()))
                    .thenReturn(Optional.of(new ExternalSalesNoteStatus(true, true, new BigDecimal("48.40"))));
            givenAnExistingCustomer();
            givenAnUnknownProduct();

            assertThatThrownBy(() -> useCase.execute(noteDtoWithSku(MISSING_SKU)))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        }

        @Test
        @DisplayName("the customer existence guard wins over the product existence check")
        void execute_reports_the_unknown_customer_before_the_product_check() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            when(locateCustomerUseCase.locate(any())).thenReturn(Optional.empty());
            givenAnUnknownProduct();

            assertThatThrownBy(() -> useCase.execute(noteDtoWithSku(MISSING_SKU)))
                    .isInstanceOf(SalesNoteCustomerNotFoundException.class);
        }

        @Test
        @DisplayName("the payment method existence guard wins over the product existence check")
        void execute_reports_the_unknown_payment_method_before_the_product_check() {
            when(gateway.findNoteStatus(any())).thenReturn(Optional.empty());
            givenAnExistingCustomer();
            givenAnUnknownPaymentMethod();
            givenAnUnknownProduct();

            assertThatThrownBy(() -> useCase.execute(noteDtoWithSku(MISSING_SKU)))
                    .isInstanceOf(SalesNotePaymentMethodNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("InvalidPayload")
    class InvalidPayload {

        @Test
        @DisplayName("propagates the domain error and never touches the external ERP")
        void execute_propagates_the_domain_error_of_an_invalid_note() {
            assertThatThrownBy(() -> useCase.execute(noteDtoWithoutCurrency()))
                    .isInstanceOf(InvalidSalesNoteException.class)
                    .hasMessageContaining("currency");

            verifyNoInteractions(gateway);
        }
    }

    private void givenAnExistingCustomer() {
        when(locateCustomerUseCase.locate(any()))
                .thenReturn(Optional.of(new CustomerReferenceProjection(CUSTOMER_CODE, "Cliente Uno S.L.")));
    }

    private void givenAnUnknownPaymentMethod() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Error<>(new PaymentMethodError.NotFound(PAYMENT_METHOD_NAME)));
    }

    private void givenAnUnknownPostalCode() {
        when(locatePostalCodeUseCase.locate(any(), any()))
                .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));
    }

    private void givenAnUnknownProduct() {
        when(locateProductUseCase.existsBySku(ProductSku.create(MISSING_SKU))).thenReturn(false);
    }

    private static SalesNoteDto noteDtoWithSku(String sku) {
        return SalesNoteDtoMother.aNoteDtoWithSku(CUSTOMER_CODE, sku);
    }

    private static SalesNoteDto minimalValidNoteDto() {
        return SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE);
    }

    private static SalesNoteDto noteDtoWithoutCurrency() {
        return SalesNoteDtoMother.aNoteDtoWithoutCurrency(CUSTOMER_CODE);
    }
}
