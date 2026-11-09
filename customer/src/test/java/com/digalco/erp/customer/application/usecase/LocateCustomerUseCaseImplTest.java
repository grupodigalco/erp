package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@DisplayName("LocateCustomerUseCaseImpl (customer reference lookup)")
class LocateCustomerUseCaseImplTest {

    private final ErpCustomerReferenceGateway gateway = Mockito.mock(ErpCustomerReferenceGateway.class);
    private final LocateCustomerUseCase useCase = new LocateCustomerUseCaseImpl(gateway);

    @Test
    @DisplayName("locate returns the reference projection when the customer exists in the ERP")
    void locateReturnsProjectionWhenCustomerExists() {
        when(gateway.findReferenceByCode(Code.create(1234567)))
                .thenReturn(Optional.of(new CustomerReferenceProjection(1234567, "ACME S.L.")));

        Optional<CustomerReferenceProjection> result = useCase.locate(Code.create(1234567));

        assertThat(result).isPresent();
        assertThat(result.get().code()).isEqualTo(1234567);
        assertThat(result.get().name()).isEqualTo("ACME S.L.");
    }

    @Test
    @DisplayName("locate returns an empty optional when the customer does not exist in the ERP")
    void locateReturnsEmptyWhenCustomerDoesNotExist() {
        when(gateway.findReferenceByCode(Code.create(9999999))).thenReturn(Optional.empty());

        Optional<CustomerReferenceProjection> result = useCase.locate(Code.create(9999999));

        assertThat(result).isEmpty();
    }
}
