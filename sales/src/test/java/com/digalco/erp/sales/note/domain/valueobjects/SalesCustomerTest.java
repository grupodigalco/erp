package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesCustomerTest {

    @Test
    @DisplayName("create with a code and a trade name returns the sales customer")
    void create_with_code_and_trade_name_returns_sales_customer() {
        SalesCustomer customer = SalesCustomer.create(Code.create(7), TradeName.create("Acme"));

        assertThat(customer.code().value()).isEqualTo(7);
        assertThat(customer.tradeName().value()).isEqualTo("Acme");
    }

    @Test
    @DisplayName("create with a null code is rejected")
    void create_with_null_code_is_rejected() {
        assertThatThrownBy(() -> SalesCustomer.create(null, TradeName.create("Acme")))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("customer.code");
    }

    @Test
    @DisplayName("create with a null trade name is rejected")
    void create_with_null_trade_name_is_rejected() {
        assertThatThrownBy(() -> SalesCustomer.create(Code.create(7), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("customer.tradeName");
    }
}
