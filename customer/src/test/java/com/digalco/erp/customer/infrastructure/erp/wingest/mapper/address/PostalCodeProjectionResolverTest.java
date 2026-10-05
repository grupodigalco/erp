package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("PostalCodeProjectionResolver (read-path projection from billingAddress.codpos)")
class PostalCodeProjectionResolverTest {

    private static final String ES = "ES";
    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", ES);
    private static final Country ES_COUNTRY =
            new Country(new CountryCode(ES), null);

    private ErpPostalCodeGateway postalGateway;

    @BeforeEach
    void setUp() {
        postalGateway = mock(ErpPostalCodeGateway.class);
    }

    // ====================================================================
    // Non-blank codpos — the happy path and the legacy-tolerance branch.
    // ====================================================================

    @Nested
    @DisplayName("entity with non-blank codpos")
    class WithCodpos {

        @Test
        @DisplayName("returns the projection when the postal gateway resolves a hit")
        void returns_projection_when_gateway_returns_hit() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000001)
                    .withCodpos("15010")
                    .build();
            when(postalGateway.findByFullCode(eq(ES_COUNTRY), eq("15010")))
                    .thenReturn(Optional.of(SPANISH_PROJECTION));

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isSameAs(SPANISH_PROJECTION);
        }

        @Test
        @DisplayName("returns null when the postal gateway returns Optional.empty() (legacy reference data absent)")
        void returns_null_when_gateway_returns_empty() {
            // The read-path NEVER fails on stale reference data — even when
            // Wingest's poblacio no longer carries the codpos we look up, the
            // customer entity stays valid (we just don't know city/province/
            // country from the projection; AddressMapper uses the entity
            // columns as fallback).
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000002)
                    .withCodpos("99999")
                    .build();
            when(postalGateway.findByFullCode(any(Country.class), eq("99999")))
                    .thenReturn(Optional.empty());

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
        }
    }

    // ====================================================================
    // Blank / absent codpos — short-circuit branches (no JDBC hit).
    // ====================================================================

    @Nested
    @DisplayName("entity with blank or absent codpos")
    class WithoutCodpos {

        @Test
        @DisplayName("returns null without ever calling the postal gateway when codpos is blank")
        void returns_null_when_codpos_is_blank_and_never_calls_gateway() {
            // Write path stores "" for absent address; the read path must
            // short-circuit BEFORE the JDBC hit to avoid pointless lookups
            // on every blank-codpos customer.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000003)
                    .withCodpos("")
                    .build();

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
            verify(postalGateway, never())
                    .findByFullCode(any(Country.class), any(String.class));
        }

        @Test
        @DisplayName("returns null without crashing when address is null")
        void returns_null_when_address_is_null_and_never_calls_gateway() {
            // Defensive: an entity built by reflection that somehow ends up
            // with a null @Embedded address (Hibernate always initialises
            // it, but the test pins the safety net). No crash, no gateway
            // call.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000004)
                    .build();
            try {
                java.lang.reflect.Field f =
                        CustomerEntity.class.getDeclaredField("address");
                f.setAccessible(true);
                f.set(entity, null);
            } catch (Exception ex) {
                throw new AssertionError("cannot null the address embeddable", ex);
            }

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, postalGateway);

            assertThat(result).isNull();
            verify(postalGateway, never())
                    .findByFullCode(any(Country.class), any(String.class));
        }
    }

    // ====================================================================
    // Country resolution — pins the delegation contract with ColumnResolvers.
    // ====================================================================

    @Nested
    @DisplayName("country resolution")
    class CountryDerivation {

        @Test
        @DisplayName("queries the gateway with Country(code = ColumnResolvers.resolveCountryCode(entity), name = null)")
        void queries_gateway_with_country_resolved_from_entity() {
            // The resolver always passes `new Country(code, null)` — the
            // gateway does NOT need a persisted pais to issue the lookup;
            // ColumnResolvers.resolveCountryCode(entity) supplies the code.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000005)
                    .withCodpos("15010")
                    .withTipivacl2(1)    // residenceType → ES
                    .build();
            when(postalGateway.findByFullCode(any(Country.class), eq("15010")))
                    .thenReturn(Optional.of(SPANISH_PROJECTION));

            PostalCodeProjectionResolver.resolve(entity, postalGateway);

            // Verify the gateway received a Country whose code equals the
            // CountryCode resolved by ColumnResolvers.resolveCountryCode
            // (tipivacl2 = 1 → ES), and whose name is null (no DB lookup).
            ArgumentCaptor<Country> captor = ArgumentCaptor.forClass(Country.class);
            verify(postalGateway).findByFullCode(captor.capture(), eq("15010"));
            assertThat(captor.getValue().code().value()).isEqualTo(ES);
            assertThat(captor.getValue().name()).isNull();
        }
    }
}