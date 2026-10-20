package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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

    private LocatePostalCodeUseCase locatePostalCodeUseCase;

    @BeforeEach
    void setUp() {
        locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);
    }

    // ====================================================================
    // Non-blank codpos — the happy path and the legacy-tolerance branch.
    // ====================================================================

    @Nested
    @DisplayName("entity with non-blank codpos")
    class WithCodpos {

        @Test
        @DisplayName("returns the projection when the locate use case resolves a hit")
        void returns_projection_when_lookup_returns_hit() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000001)
                    .withCodpos("15010")
                    .build();
            when(locatePostalCodeUseCase.locate(eq(ES_COUNTRY), eq("15010")))
                    .thenReturn(new Result.Ok<PostalCodeProjection, PostalCodeError>(SPANISH_PROJECTION));

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, locatePostalCodeUseCase);

            assertThat(result).isSameAs(SPANISH_PROJECTION);
        }

        @Test
        @DisplayName("returns null when the locate use case returns an Error (legacy reference data absent)")
        void returns_null_when_lookup_returns_error() {
            // The read-path NEVER fails on stale reference data — even when
            // Wingest's poblacio no longer carries the codpos we look up, the
            // customer entity stays valid (we just don't know city/province/
            // country from the projection; AddressMapper uses the entity
            // columns as fallback).
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000002)
                    .withCodpos("99999")
                    .build();
            when(locatePostalCodeUseCase.locate(any(Country.class), eq("99999")))
                    .thenReturn(new Result.Error<PostalCodeProjection, PostalCodeError>(
                            new PostalCodeError.NotFound()));

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, locatePostalCodeUseCase);

            assertThat(result).isNull();
        }
    }

    // ====================================================================
    // Blank / absent codpos — short-circuit branches (no lookup).
    // ====================================================================

    @Nested
    @DisplayName("entity with blank or absent codpos")
    class WithoutCodpos {

        @Test
        @DisplayName("returns null without ever calling the locate use case when codpos is blank")
        void returns_null_when_codpos_is_blank_and_never_calls_lookup() {
            // Write path stores "" for absent address; the read path must
            // short-circuit BEFORE the lookup to avoid pointless lookups
            // on every blank-codpos customer.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000003)
                    .withCodpos("")
                    .build();

            PostalCodeProjection result =
                    PostalCodeProjectionResolver.resolve(entity, locatePostalCodeUseCase);

            assertThat(result).isNull();
            verify(locatePostalCodeUseCase, never())
                    .locate(any(Country.class), any(String.class));
        }

        @Test
        @DisplayName("returns null without crashing when address is null")
        void returns_null_when_address_is_null_and_never_calls_lookup() {
            // Defensive: an entity built by reflection that somehow ends up
            // with a null @Embedded address (Hibernate always initialises
            // it, but the test pins the safety net). No crash, no lookup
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
                    PostalCodeProjectionResolver.resolve(entity, locatePostalCodeUseCase);

            assertThat(result).isNull();
            verify(locatePostalCodeUseCase, never())
                    .locate(any(Country.class), any(String.class));
        }
    }

    // ====================================================================
    // Country resolution — pins the delegation contract with ColumnResolvers.
    // ====================================================================

    @Nested
    @DisplayName("country resolution")
    class CountryDerivation {

        @Test
        @DisplayName("queries the locate use case with Country(code = ColumnResolvers.resolveCountryCode(entity), name = null)")
        void queries_lookup_with_country_resolved_from_entity() {
            // The resolver always passes `new Country(code, null)` — the
            // lookup does NOT need a persisted pais to issue the query;
            // ColumnResolvers.resolveCountryCode(entity) supplies the code.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7000005)
                    .withCodpos("15010")
                    .withTipivacl2(1)    // residenceType → ES
                    .build();
            when(locatePostalCodeUseCase.locate(any(Country.class), eq("15010")))
                    .thenReturn(new Result.Ok<PostalCodeProjection, PostalCodeError>(SPANISH_PROJECTION));

            PostalCodeProjectionResolver.resolve(entity, locatePostalCodeUseCase);

            // Verify the lookup received a Country whose code equals the
            // CountryCode resolved by ColumnResolvers.resolveCountryCode
            // (tipivacl2 = 1 → ES), and whose name is null (no DB lookup).
            ArgumentCaptor<Country> captor = ArgumentCaptor.forClass(Country.class);
            verify(locatePostalCodeUseCase).locate(captor.capture(), eq("15010"));
            assertThat(captor.getValue().code().value()).isEqualTo(ES);
            assertThat(captor.getValue().name()).isNull();
        }
    }
}
