package com.digalco.erp.shared.infrastructure.erp.wingest.counter.key;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Wingest counter keys (segregated counter families)")
class WingestCounterKeyTest {

    @Test
    @DisplayName("the counter key hierarchy is sealed and permits exactly the two counter families")
    void counterKeyHierarchyIsSealedWithTheTwoCounterFamilies() {
        assertThat(WingestCounterKey.class.isSealed())
                .as("the counter key must be a closed hierarchy")
                .isTrue();

        assertThat(WingestCounterKey.class.getPermittedSubclasses())
                .as("only the domain family and the technical family may implement the key")
                .containsExactlyInAnyOrder(DomainCounterKey.class, TechnicalSequenceKey.class);
    }

    @Test
    @DisplayName("ensureAndAdvance() only accepts a Datom-owned domain counter key")
    void ensureAndAdvanceOnlyAcceptsADomainCounterKey() throws Exception {
        Method ensureAndAdvance = WingestCounterService.class.getMethod(
                "ensureAndAdvance", DomainCounterKey.class, long.class, String.class);

        assertThat(ensureAndAdvance.getParameterTypes()[0])
                .as("a domain counter key is the only key a Datom-owned counter accepts")
                .isEqualTo(DomainCounterKey.class);
    }

    @Test
    @DisplayName("nextValue() only accepts a Wingest-internal technical sequence key")
    void nextValueOnlyAcceptsATechnicalSequenceKey() throws Exception {
        Method nextValue = WingestCounterService.class.getMethod(
                "nextValue", TechnicalSequenceKey.class, String.class);

        assertThat(nextValue.getParameterTypes()[0])
                .as("a technical sequence key is the only key an allocated sequence accepts")
                .isEqualTo(TechnicalSequenceKey.class);
    }

    @Test
    @DisplayName("nextLineIds() only accepts a Wingest-internal technical sequence key")
    void nextLineIdsOnlyAcceptsATechnicalSequenceKey() throws Exception {
        Method nextLineIds = WingestCounterService.class.getMethod(
                "nextLineIds", TechnicalSequenceKey.class, int.class, String.class);

        assertThat(nextLineIds.getParameterTypes()[0])
                .as("a technical sequence key is the only key a reserved block accepts")
                .isEqualTo(TechnicalSequenceKey.class);
    }

    @Test
    @DisplayName("the counter service exposes only the three family segregated methods")
    void counterServiceExposesOnlyTheThreeFamilySegregatedMethods() {
        Set<String> publicMethods = Arrays.stream(WingestCounterService.class.getDeclaredMethods())
                .filter(method -> java.lang.reflect.Modifier.isPublic(method.getModifiers()))
                .map(Method::getName)
                .collect(java.util.stream.Collectors.toSet());

        assertThat(publicMethods)
                .as("the convenience methods that hid the counter family are gone")
                .containsExactlyInAnyOrder("ensureAndAdvance", "nextValue", "nextLineIds");
    }

    @Test
    @DisplayName("the domain factories resolve to their expected physical counter rows")
    void domainFactoriesResolveToTheirExpectedPhysicalRows() {
        assertThat(DomainCounterKey.forSalesNote(2024).id())
                .isEqualTo(new NewContadorEntityId("B", 24, "NUMALBCLI"));
        assertThat(DomainCounterKey.forPurchaseNote(2024).id())
                .isEqualTo(new NewContadorEntityId("B", 24, "NUMALBPRO"));
        assertThat(DomainCounterKey.forCustomer().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "CODCLI"));
        assertThat(DomainCounterKey.forProvider().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "CODPRO"));
    }

    @Test
    @DisplayName("the technical factories resolve to their expected physical counter rows")
    void technicalFactoriesResolveToTheirExpectedPhysicalRows() {
        assertThat(TechnicalSequenceKey.forSalesId().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "IDVENTA"));
        assertThat(TechnicalSequenceKey.forPurchaseId().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "IDCOMPRA"));
        assertThat(TechnicalSequenceKey.forShippingLineId().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "IDENVLIN"));
        assertThat(TechnicalSequenceKey.forRelatedAccount().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "ACUENREL"));
        assertThat(TechnicalSequenceKey.forLineId().id())
                .isEqualTo(new NewContadorEntityId("ZZ", 99, "IDLINEA"));
    }

    @Test
    @DisplayName("a domain counter key rejects a technical counter element")
    void domainCounterKeyRejectsATechnicalElement() {
        NewContadorEntityId technicalId = new NewContadorEntityId("ZZ", 99, "IDVENTA");

        assertThatThrownBy(() -> new DomainCounterKey(technicalId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("IDVENTA");
    }

    @Test
    @DisplayName("a technical sequence key rejects a domain counter element")
    void technicalSequenceKeyRejectsADomainElement() {
        NewContadorEntityId domainId = new NewContadorEntityId("B", 24, "NUMALBCLI");

        assertThatThrownBy(() -> new TechnicalSequenceKey(domainId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NUMALBCLI");
    }

    @Test
    @DisplayName("a counter key rejects a missing physical key")
    void counterKeyRejectsAMissingPhysicalKey() {
        assertThatThrownBy(() -> new DomainCounterKey(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TechnicalSequenceKey(null))
                .isInstanceOf(NullPointerException.class);
    }
}
