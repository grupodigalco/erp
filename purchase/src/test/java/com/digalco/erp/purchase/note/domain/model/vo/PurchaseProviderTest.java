package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseProvider value object")
class PurchaseProviderTest {

    @Test
    @DisplayName("the provider carries its code and its trade name")
    void theProviderCarriesItsCodeAndItsTradeName() {
        PurchaseProvider provider = PurchaseProvider.create(Code.create(42), TradeName.create("Proveedor"));

        assertThat(provider.code().value()).isEqualTo(42);
        assertThat(provider.tradeName().value()).isEqualTo("Proveedor");
    }

    @Test
    @DisplayName("the code of the provider is mandatory")
    void theCodeOfTheProviderIsMandatory() {
        assertThatThrownBy(() -> PurchaseProvider.create(null, TradeName.create("Proveedor")))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("provider.code");
    }

    @Test
    @DisplayName("the trade name of the provider is mandatory")
    void theTradeNameOfTheProviderIsMandatory() {
        assertThatThrownBy(() -> PurchaseProvider.create(Code.create(42), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("provider.tradeName");
    }
}
