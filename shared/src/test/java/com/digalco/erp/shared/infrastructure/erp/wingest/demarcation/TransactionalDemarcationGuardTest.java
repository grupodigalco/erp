package com.digalco.erp.shared.infrastructure.erp.wingest.demarcation;

import com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository.WingestCategoryGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Transactional demarcation of the shared Wingest adapters")
class TransactionalDemarcationGuardTest {

    @Test
    @DisplayName("the postal code gateway exposes only read queries and every one is a read-only transaction")
    void postalCodeGatewayQueriesAreReadOnlyTransactions() throws Exception {
        assertDeclaredPublicMethodsAreExactly(WingestPostalCodeGateway.class,
                "findByCodeContaining", "findByCountry");
        assertReadOnlyTransaction(WingestPostalCodeGateway.class, "findByCodeContaining");
        assertReadOnlyTransaction(WingestPostalCodeGateway.class, "findByCountry");
    }

    @Test
    @DisplayName("the payment method gateway exposes only read queries and every one is a read-only transaction")
    void paymentMethodGatewayQueriesAreReadOnlyTransactions() throws Exception {
        assertDeclaredPublicMethodsAreExactly(WingestPaymentMethodGateway.class,
                "findByName", "findByCode");
        assertReadOnlyTransaction(WingestPaymentMethodGateway.class, "findByName");
        assertReadOnlyTransaction(WingestPaymentMethodGateway.class, "findByCode");
    }

    @Test
    @DisplayName("the category gateway exposes only read queries and every one is a read-only transaction")
    void categoryGatewayQueriesAreReadOnlyTransactions() throws Exception {
        assertDeclaredPublicMethodsAreExactly(WingestCategoryGateway.class,
                "findByCategoryText");
        assertReadOnlyTransaction(WingestCategoryGateway.class, "findByCategoryText");
    }

    @Test
    @DisplayName("the counter repository reads the stored number in a read-only transaction")
    void counterRepositoryReadIsAReadOnlyTransaction() throws Exception {
        assertReadOnlyTransaction(WingestNewContadorJpaRepository.class, "findNumeroById");
    }

    @Test
    @DisplayName("the counter repository mutations stay read-write transactions")
    void counterRepositoryMutationsAreNotReadOnly() throws Exception {
        assertNotReadOnlyTransaction(WingestNewContadorJpaRepository.class, "advanceIfGreater");
        assertNotReadOnlyTransaction(WingestNewContadorJpaRepository.class, "increment");
        assertNotReadOnlyTransaction(WingestNewContadorJpaRepository.class, "incrementBy");
    }

    private static void assertDeclaredPublicMethodsAreExactly(Class<?> type, String... expected)
            throws NoSuchMethodException {
        Set<String> actual = Arrays.stream(type.getDeclaredMethods())
                .filter(method -> java.lang.reflect.Modifier.isPublic(method.getModifiers()))
                .map(Method::getName)
                .collect(Collectors.toSet());

        assertThat(actual)
                .as("the public methods declared by %s", type.getSimpleName())
                .containsExactlyInAnyOrder(expected);
    }

    private static void assertReadOnlyTransaction(Class<?> type, String methodName) throws Exception {
        Transactional transactional = transactionalOf(type, methodName);

        assertThat(transactional)
                .as("%s.%s must declare a transaction", type.getSimpleName(), methodName)
                .isNotNull();
        assertThat(transactional.readOnly())
                .as("%s.%s must be a read-only transaction", type.getSimpleName(), methodName)
                .isTrue();
    }

    private static void assertNotReadOnlyTransaction(Class<?> type, String methodName) throws Exception {
        Transactional transactional = transactionalOf(type, methodName);

        assertThat(transactional)
                .as("%s.%s must declare a transaction", type.getSimpleName(), methodName)
                .isNotNull();
        assertThat(transactional.readOnly())
                .as("%s.%s mutates rows and must not be a read-only transaction",
                        type.getSimpleName(), methodName)
                .isFalse();
    }

    private static Transactional transactionalOf(Class<?> type, String methodName) throws Exception {
        Method method = type.getDeclaredMethod(methodName, parameterTypesOf(type, methodName));
        return method.getAnnotation(Transactional.class);
    }

    private static Class<?>[] parameterTypesOf(Class<?> type, String methodName) throws Exception {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(methodName))
                .findFirst()
                .orElseThrow(() -> new NoSuchMethodException(type.getName() + "#" + methodName))
                .getParameterTypes();
    }
}
