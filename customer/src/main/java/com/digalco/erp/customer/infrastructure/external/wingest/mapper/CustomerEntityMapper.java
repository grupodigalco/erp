package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityAddress;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityCommercial;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityContact;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityIdentification;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityOthersFields;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.AgentName;
import com.digalco.erp.shared.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure static mapper from the domain {@link Customer} aggregate to the Wingest
 * JPA mirror {@link CustomerEntity}.
 *
 * <h2>Composition</h2>
 *
 * Two phase methods build up the entity from the two embedded groups:
 * <ul>
 *   <li>{@link #applyIdentification(CustomerEntity, CustomerIdentification)} —
 *       populates {@link CustomerEntity#getIdentification()}.</li>
 *   <li>{@link #applyCommercial(CustomerEntity, CustomerCommercial,
 *       CustomerIdentification, String)} — populates
 *       {@link CustomerEntity#getCommercial()}.</li>
 * </ul>
 * The top-level {@link #toEntity(Customer, String)} chains them in the
 * order the adapter invokes.
 *
 * <h2>Side-effect of the architecture decision on this mapper</h2>
 *
 * Per the user's chosen path (option B), the adapter injects the
 * {@code LocatePostalCodeUseCase} and {@code LocatePaymentMethodUseCase}
 * and resolves external codes BEFORE calling the mapper. That is why
 * {@link #toEntity(Customer, String)} accepts a pre-resolved
 * {@code forpagCode}: the mapper itself never touches a port. Same logic
 * will apply to {@code postalCodeProjection} when the Address phase lands.
 *
 * <h2>{@code vatNumber → cif} composition rule</h2>
 *
 * <pre>
 *   countryCode == "ES" → cif = vatNumber.value()
 *   otherwise          → cif = countryCode.code() + vatNumber.value()
 * </pre>
 *
 * Example: a Portuguese customer with {@code vatNumber} {@code "123456789"}
 * produces {@code cif == "PT123456789"}; a Spanish customer with the same
 * {@code vatNumber} produces {@code cif == "123456789"}. The
 * country-prefixed shape matches Wingest's convention for non-Spanish
 * intracomunity VAT identifiers in the {@code CIF} column.
 *
 * <h2>Conventions</h2>
 *
 * Spring-free, no Lombok, no annotations — same shape as
 * {@code PostalCodesEntityMapper}. Lives under
 * {@code external/wingest/mapper/} per ADR-004 §2.2.
 */
public final class CustomerEntityMapper {

    /** ISO 3166-1 alpha-2 code for Spain. The home market whose VAT has no prefix in {@code cif}. */
    private static final String SPAIN_CODE = "ES";

    /** Default {@code codrep} when the agent name does not match a known persona. */
    private static final int DEFAULT_CODREP = 4;

    /** Special {@code tippor} overrides from the {@code ShippingServiceName} value. */
    private static final String TIPPOR_RECOGERAN = "Recogerán";
    private static final String TIPPOR_RECOGEN_AGENCIA = "Recogen en Agencia";
    private static final String TIPPOR_PORTES_DEBIDOS = "Portes Debidos";
    private static final String TIPPOR_PORTES_PAGADOS = "Portes Pagados";

    private CustomerEntityMapper() {
    }

    /**
     * Translate a domain {@link Customer} into a fully-populated
     * {@link CustomerEntity}. The {@code forpagCode} argument is the Wingest
     * payment-method code already resolved by the adapter via
     * {@code LocatePaymentMethodUseCase} — the mapper does not own that
     * lookup. Future phases (Address) will accept an additional
     * {@code postalCodeProjection} argument.
     *
     * @param customer    the domain aggregate (must be non-null)
     * @param forpagCode  the Wingest payment-method code (non-null, exactly 2 chars)
     * @return a new {@code CustomerEntity} with both embedded groups populated
     */
    public static CustomerEntity toEntity(Customer customer,
                                       String forpagCode,
                                       PostalCodeProjection postalProjection) {
        CustomerEntity entity = new CustomerEntity();
        applyIdentification(entity, customer.identification());
        applyCommercial(entity, customer.commercial(), customer.identification());
        applyPaymentMethod(entity, customer, forpagCode);
        applyContact(entity, customer.contact());
        applyAddress(entity, customer.billingAddress(), postalProjection, customer.identification());
        applyOthersFields(entity, customer);
        return entity;
    }

    /**
     * Translate a JPA {@link CustomerEntity} into a domain {@link Customer}.
     *
     * <p><strong>Scope (intentionally minimal in this iteration)</strong>:
     * only the two fields the port's {@code findByCode} contract needs are
     * faithfully mapped from the entity:
     * <ul>
     *   <li>{@code codcli} → {@code identification.code()}</li>
     *   <li>{@code identification.nom} → {@code identification.legalName()}</li>
     *   <li>{@code identification.nomcom} → {@code identification.tradeName()}</li>
     *   <li>{@code paymentMethod.diapag*} → {@code paymentMethod.paymentDays()}</li>
     *   <li>{@code othersFields.bloquear} → {@code active()}</li>
     * </ul>
     * Every other VO uses a placeholder value built through the bypass
     * canonical constructors (ADR-007): the aggregate's structural invariants
     * are kept (non-null {@code identification}, {@code commercial},
     * {@code paymentMethod}) but the field-level content is lossy.
     *
     * <p>Full reverse mapping (cif → fiscal country + vatNumber unmasking,
     * forpag → payment-method name reverse-lookup, address + contact
     * reconstruction from {@code CustomerEntityAddress} / {@code CustomerEntityContact},
     * etc.) is deferred to a follow-up change. Until that lands, callers
     * that depend on field round-tripping — notably the future
     * {@code save(...)} reload that echoes the DTO back to the controller
     * — must not rely on this method's output. The current sole consumer
     * is the {@code findByCode(...)} IT scenario
     * {@code findByCodeReturnsCustomerWhenExists}, which only asserts on
     * the natural identifier and the legal name.
     *
     * @param entity the JPA mirror (must be non-null; codcli must be non-null)
     * @return a domain {@link Customer} with the minimal mapped fields populated
     */
    public static Customer toDomain(CustomerEntity entity) {
        if (entity == null) {
            return null;
        }
        CustomerEntityIdentification id = entity.getIdentification();
        CustomerEntityCommercial commercial = entity.getCommercial();
        CustomerEntityPaymentMethod pm = entity.getPaymentMethod();
        CustomerEntityOthersFields others = entity.getOthersFields();

        // --- Identification (mapped: codcli, nom, nomcom) ---
        CustomerIdentification identification = new CustomerIdentification(
                new Code(entity.getCodcli()),
                new Country("ES"),
                ResidenceType.SPAIN,
                new VatNumber(new Country("ES"), "00000000X"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                null,  // vatRegime — unmasking from regiva is future work
                null,  // withholdings — unmasking from tanirpf is future work
                false, // taxInvestment — not stored on CustomerEntity today
                new LegalName(nz(id.getNom())),
                new TradeName(nz(id.getNomcom())),
                new Activity(Set.of("Empresa")));  // placeholder — see Javadoc

        // --- Commercial (placeholder; only riecon is mapped) ---
        CustomerCommercial commercialVO = new CustomerCommercial(
                BillingType.MONTHLY,
                commercial.getRiecon() != null ? new CreditRisk(commercial.getRiecon()) : null,
                new CustomerTypeName(""),         // tipcli → name is future work
                new AgentName(""),                // codrep → name is future work
                TransportType.PAID,
                new ShippingServiceName(nz(commercial.getTippor())));

        // --- PaymentMethod (placeholder name; days mapped) ---
        List<Integer> dayList = new ArrayList<>();
        if (pm.getDiapag1() != null && pm.getDiapag1() != 0) {
            dayList.add(pm.getDiapag1());
        }
        if (pm.getDiapag2() != null && pm.getDiapag2() != 0) {
            dayList.add(pm.getDiapag2());
        }
        CustomerPaymentMethod paymentMethodVO = new CustomerPaymentMethod(
                new PaymentMethodName(""),  // forpag → name reverse-lookup is future work
                dayList.isEmpty() ? null : PaymentDays.of(dayList));

        return new Customer(
                identification,
                commercialVO,
                paymentMethodVO,
                null,   // billingAddress — full reconstruction is future work
                null,   // contact — full reconstruction is future work
                null,   // registrationDate — derivation from fecalt is future work
                null,   // notes — obs is not read in this iteration
                !others.isBloquear());  // active is the inverse of bloquear
    }

    /**
     * Apply the seven {@link CustomerIdentification}-derived columns onto an
     * existing entity. Package-private seam used both by
     * {@link #toEntity(Customer, String)} and by any future wiring that wants
     * to apply only this slice (e.g. an UPDATE that touches only
     * Identification).
     *
     * <p>Nullable VOs ({@code vatRegime}, {@code withholdings}) are skipped
     * when {@code null} — the column keeps whatever value the caller passed
     * to the entity constructor / setter.
     */
    static void applyIdentification(CustomerEntity entity, CustomerIdentification id) {
        entity.setCodcli(id.code().value());
        CustomerEntityIdentification w = entity.getIdentification();
        w.setNom(id.legalName().value());
        w.setNomcom(id.tradeName().value());
        w.setCif(resolveCif(id));
        w.setTipodni(id.identificationType().ordinal());
        if (id.vatRegime() != null) {
            w.setRegiva(id.vatRegime().code());
        }
        if (id.withholdings() != null) {
            w.setTanirpf(id.withholdings().value());
        }
    }

    /**
     * Apply the nine {@link CustomerCommercial}-derived columns onto an
     * existing entity. Receives the pre-resolved {@code forpagCode} from the
     * adapter; the mapper never queries Wingest directly.
     *
     * <p>Two composite decision rules live inline as private static helpers
     * (see {@link #resolveTippor} and {@link #resolveTipcli}): the codec
     * composition for {@code tippor} (shipping override + transport fallback)
     * and the multi-branch customer-type classifier for {@code tipcli}.
     * These are presentation-level composition rules, not domain
     * invariants, and remain in the infrastructure layer on purpose.
     */
    static void applyCommercial(CustomerEntity entity,
                                CustomerCommercial commercial,
                                CustomerIdentification identification) {
        CustomerEntityCommercial w = entity.getCommercial();
        w.setTipfac(mapBillingType(commercial.billingType()));
        w.setRiecon(commercial.creditRisk().amount());
        w.setConrie(commercial.creditRisk().amount().signum() > 0);
        w.setTippor(resolveTippor(commercial.transportType(), commercial.shippingService()));
        w.setCodrep(mapAgent(commercial.agent()));
        w.setTipcli(resolveTipcli(commercial.customerType(), identification));
    }

    /**
     * Apply the three {@code CustomerPaymentMethod}-derived columns
     * (the Wingest {@code forpag} code and the two {@code diapag*}
     * day slots) onto the entity. Receives the pre-resolved
     * {@code forpagCode} from the adapter — the mapper never queries
     * Wingest directly.
     *
     * <p>Behavior of the day slots:
     * <ul>
     *   <li>{@code paymentDays} is {@code null} → both columns are 0
     *       (no fixed days; Wingest computes maturity from the offset).</li>
     *   <li>{@code paymentDays.days().size() == 1} →
     *       {@code diapag1 = first}, {@code diapag2 = 0}.</li>
     *   <li>{@code paymentDays.days().size() == 2} →
     *       {@code diapag1 = first}, {@code diapag2 = second}.</li>
     *   <li>{@code paymentDays.days().size() > 2} → throws
     *       {@link IllegalStateException}; the size cap ({@code 2}) is
     *       enforced in the adapter before this method is reached.</li>
     * </ul>
     */
    static void applyPaymentMethod(CustomerEntity entity,
                                    Customer customer,
                                    String forpagCode) {
        CustomerEntityPaymentMethod w = entity.getPaymentMethod();
        w.setForpag(forpagCode);
        mapPaymentDays(w, customer.paymentMethod().paymentDays());
    }

    /**
     * Apply the three {@link CustomerContact}-derived columns onto an
     * existing entity. The contact itself is optional at the aggregate
     * level (the {@link Customer} may carry {@code null}), so this method
     * is a no-op when the input is {@code null} and leaves the entity
     * columns at their constructor / Mother defaults.
     *
     * <p>Composition rules:
     * <ul>
     *   <li>{@code tel1} = {@code "<prefix> <number>"} (country is dropped
     *       — Wingest's {@code TEL1} carries the prefix already; the
     *       country itself lands in {@code codpais}/{@code pais} via
     *       the future Address phase).</li>
     *   <li>{@code email} = {@code contact.email().value()}.</li>
     *   <li>{@code percon} = {@code "<first> <last>"} when {@code last}
     *       is non-blank, otherwise {@code first} (handles contacts with
     *       no last name without leaving a trailing space).</li>
     * </ul>
     */
    static void applyContact(CustomerEntity entity, CustomerContact contact) {
        if (contact == null) {
            return;
        }
        CustomerEntityContact w = entity.getContact();
        w.setTel1(contact.phone().prefix() + " " + contact.phone().number());
        w.setEmail(contact.email().value());
        w.setPercon(concatContactName(
                contact.contactPersonFirstName().value(),
                contact.contactPersonLastName().value()));
    }

    /**
     * Apply the eight {@code CustomerEntityAddress} columns onto an
     * existing entity. The billing address is optional at the aggregate
     * level — when {@code address == null} the method is a no-op and
     * the entity columns keep their constructor / Mother defaults.
     *
     * <p>The mapper consumes a pre-resolved {@link PostalCodeProjection}
     * (Q1 resolved): the adapter takes care of the postal lookup. When
     * the customer carries no address the adapter hands in a
     * {@code null} projection and only the domain-VO-derived columns
     * ({@code cal1}, {@code cal2}, {@code codpos}, {@code usuprop})
     * are populated; the projection-derived columns
     * ({@code pob}, {@code codpais}, {@code estado}, {@code pais})
     * keep their constructor defaults.
     *
     * <h2>Source → column mapping</h2>
     *
     * <ul>
     *   <li>{@code concatStreet(type, name, number, floor, apartment)}
     *       → {@code cal1} (truncated to 100 chars)</li>
     *   <li>{@code city} → {@code cal2}</li>
     *   <li>{@code postalCode} → {@code codpos}</li>
     *   <li>{@code projection.city()} → {@code pob}</li>
     *   <li>{@code projection.province()} → {@code estado}</li>
     *   <li>{@code projection.country()} → {@code pais}</li>
     *   <li>{@code buildUsuprop(...)} → {@code usuprop} (4-line composite,
     *       {@code \n}-separated)</li>
     * </ul>
     */
    static void applyAddress(CustomerEntity entity,
                             CustomerAddress address,
                             PostalCodeProjection projection,
                             CustomerIdentification identification) {
        if (address == null) {
            return;
        }
        CustomerEntityAddress w = entity.getAddress();
        w.setCal1(concatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value()));
        w.setCal2(address.city().value());
        w.setCodpos(address.postalCode().value());
        if (projection != null) {
            w.setPob(projection.city());
            // codpais is a vestigial column in Wingest's clientes table — it
            // is not populated by the bridge (stays at the DDL default 0).
            // The country for the customer's address lives in the poblacio
            // reference table, not in the customer row. See ADR-007.
            w.setEstado(projection.province());
            w.setPais(projection.country());
        }
        // Line 3 — postalCode + " " + city (the address-city, per Q4).
        String line3 = address.postalCode().value() + " " + address.city().value();
        // Line 4 — "<province> (<country>)" per Q5; empty when projection absent.
        String line4 = projection == null
                ? ""
                : projection.province() + " (" + projection.country() + ")";
        w.setUsuprop(buildUsuprop(
                identification.legalName().value(),
                w.getCal1(),
                line3,
                line4));
    }

    /**
     * Apply the three aggregate-scalar columns:
     * <ul>
     *   <li>{@code customer.active()} → {@code entity.bloquear} —
     *       primitive boolean, direct.</li>
     *   <li>{@code customer.notes()} → {@code entity.obs} — nullable in
     *       the domain, defaults to {@code ""} (column is NOT NULL).</li>
     *   <li>{@code customer.registrationDate().dateTime().value()} →
     *       {@code entity.fecalt} — skipped when the VO is {@code null};
     *       the entity constructor's {@code LocalDateTime.now()} default
     *       stays as a sensible "creation timestamp" fallback.</li>
     * </ul>
     *
     * <p>Unlike the four component-embeddable {@code apply*} steps, the
     * three scalar columns stay physically on {@link CustomerEntity} (in
     * regions 3, 21 and 18 respectively). They are not enough of a
     * cohesive group to warrant a fifth embeddable — the existing region
     * organization already gives them adequate locality.
     */
    static void applyOthersFields(CustomerEntity entity, Customer customer) {
        CustomerEntityOthersFields w = entity.getOthersFields();
        w.setBloquear(customer.active());
        w.setObs(customer.notes() != null ? customer.notes() : "");
        if (customer.registrationDate() != null) {
            w.setFecalt(customer.registrationDate().dateTime().value());
        }
    }

    /**
     * Compose the {@code cif} column from the fiscal {@code vatNumber} and the
     * issuing {@code countryCode}. Spanish VAT is stored verbatim; every other
     * country is prefixed with the alpha-2 code (see class Javadoc).
     */
    private static String resolveCif(CustomerIdentification id) {
        String vat = id.vatNumber().value();
        return SPAIN_CODE.equals(id.countryCode().code())
                ? vat
                : id.countryCode().code() + vat;
    }

    /** Map the {@link BillingType} enum to its 2-char Wingest {@code tipfac} code. */
    private static String mapBillingType(BillingType billingType) {
        return switch (billingType) {
            case DAILY     -> "DI";
            case WEEKLY    -> "SE";
            case MONTHLY   -> "ME";
            case DEPOSIT30 -> "D30";
        };
    }

    /**
     * Project the fixed payment-days list onto the two Wingest columns
     * ({@code diapag1}, {@code diapag2}). The size cap of 2 is enforced
     * upstream in the adapter ({@code WingestCustomerGateway}); this
     * helper only trusts the input range and falls through to an
     * {@code IllegalStateException} if a future caller bypasses the guard.
     *
     * @param w           the payment-method embeddable to populate
     * @param paymentDays the domain VO ({@code null} = no days)
     */
    private static void mapPaymentDays(CustomerEntityPaymentMethod w, PaymentDays paymentDays) {
        if (paymentDays == null) {
            w.setDiapag1(0);
            w.setDiapag2(0);
            return;
        }
        List<PaymentDay> days = paymentDays.values();
        switch (days.size()) {
            case 0 -> { w.setDiapag1(0); w.setDiapag2(0); }
            case 1 -> { w.setDiapag1(days.get(0).value()); w.setDiapag2(0); }
            case 2 -> { w.setDiapag1(days.get(0).value()); w.setDiapag2(days.get(1).value()); }
            default -> throw new IllegalStateException(
                    "paymentDays.size() > 2 — caught upstream by WingestCustomerGateway guard");
        }
    }

    /**
     * Map a free-form agent name to its known Wingest {@code codrep} integer.
     * Comparison is case-insensitive ({@link Locale#ROOT}). Unknown values
     * fall back to the default {@value #DEFAULT_CODREP}.
     */
    private static int mapAgent(AgentName agent) {
        if (agent == null) {
            return DEFAULT_CODREP;
        }
        String normalized = agent.value().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "digalco" -> 102;
            case "zoca"    -> 111;
            case "digamac" -> 107;
            case "prost"   -> 103;
            default        -> DEFAULT_CODREP;
        };
    }

    /**
     * Resolve the {@code tippor} column: the two shipping-service special
     * strings win; everything else falls back to the transport type's
     * "Portes Pagados / Debidos" boilerplate.
     */
    private static String resolveTippor(TransportType transportType, ShippingServiceName shippingService) {
        String s = shippingService != null ? shippingService.value() : null;
        if (TIPPOR_RECOGERAN.equals(s)) {
            return TIPPOR_RECOGERAN;
        }
        if (TIPPOR_RECOGEN_AGENCIA.equals(s)) {
            return TIPPOR_RECOGEN_AGENCIA;
        }
        return transportType == TransportType.DUE ? TIPPOR_PORTES_DEBIDOS : TIPPOR_PORTES_PAGADOS;
    }

    /**
     * Compose the {@code percon} column from the contact-person first
     * and last names. Because {@link
     * com.digalco.erp.shared.domain.valueobjects.ContactPersonFirstName}
     * is non-null + non-blank whenever the VO exists, {@code first} is
     * always non-empty. {@link
     * com.digalco.erp.shared.domain.valueobjects.ContactPersonLastName}
     * allows blank (a contact may have no last name); when it is blank,
     * the helper returns {@code first} verbatim — no trailing space.
     *
     * @param first the contact-person first name (non-null, non-blank)
     * @param last  the contact-person last name (non-null, possibly blank)
     * @return {@code "first last"} when {@code last} is non-blank;
     *         {@code first} otherwise
     */
    private static String concatContactName(String first, String last) {
        if (last == null || last.isBlank()) {
            return first;
        }
        return first + " " + last;
    }

    /**
     * Compose the {@code cal1} column from the five street fields of
     * {@link CustomerAddress}. Composition rules (per Phase 4 spec):
     *
     * <ul>
     *   <li>{@code type} + space + {@code name} when both present.</li>
     *   <li>{@code ", "} separator prefix on each subsequent non-empty
     *       segment — the comma lives BEFORE the value, only when that
     *       value is non-null and non-blank (per Q1).</li>
     *   <li>{@code floor} + space + {@code apartment} when both present
     *       (no comma between them — see example
     *       {@code "PZ ..., 4º E"}).</li>
     *   <li>Truncated to the column's {@code varchar(100)} limit (Q2).</li>
     * </ul>
     *
     * <p>Segments with {@code null} or blank content are skipped along
     * with their separator — no orphan punctuation survives.
     *
     * @param type       street type, e.g. {@code "PZ"} (nullable, blank-allowed)
     * @param name       street name (mandatory non-blank at VO level)
     * @param number     door number as text (nullable, blank-allowed)
     * @param floor      floor / planta (nullable, blank-allowed)
     * @param apartment  apartment / letra (nullable, blank-allowed)
     * @return the concatenated street line, max 100 chars
     */
    private static String concatStreet(String type,
                                       String name,
                                       String number,
                                       String floor,
                                       String apartment) {
        StringBuilder sb = new StringBuilder();
        if (isPresent(type)) {
            sb.append(type);
        }
        if (isPresent(name)) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(name);
        }
        if (isPresent(number)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(number);
        }
        if (isPresent(floor)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(floor);
            if (isPresent(apartment)) {
                sb.append(' ').append(apartment);
            }
        } else if (isPresent(apartment)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(apartment);
        }
        String result = sb.toString();
        if (result.length() > 100) {
            return result.substring(0, 100);
        }
        return result;
    }

    /**
     * Compose the four-line {@code usuprop} (varchar(MAX)) composite
     * from the customer identification's legal name and the address
     * fields. Line separator: {@code "\n"} (Unix, Q6).
     *
     * <ul>
     *   <li>Line 1 — {@code identification.legalName().value()} verbatim
     *       (Q3: Datom supplies the formatted name; the mapper does no
     *       reformatting).</li>
     *   <li>Line 2 — {@code cal1} already populated on the embeddable
     *       by {@link #concatStreet}.</li>
     *   <li>Line 3 — {@code postalCode + " " + address.city()} (Q4: the
     *       city typed by Datom, not the postal-lookup city).</li>
     *   <li>Line 4 — {@code postalProjection.province()} +
     *       {@code " ("} + {@code postalProjection.country()} +
     *       {@code ")"} — Q5 (space before the opening paren).</li>
     * </ul>
     *
     * <p>When {@code postalProjection} is {@code null} (the customer
     * carries no billing address and the adapter skipped the postal
     * lookup per Q1), lines 3 and 4 are emitted as empty strings; the
     * composite still serializes as a 4-line string with two trailing
     * blanks.
     */
    private static String buildUsuprop(String legalName,
                                       String cal1,
                                       String addressLine3,
                                       String addressLine4) {
        return String.join("\n",
                nz(legalName),
                nz(cal1),
                nz(addressLine3),
                nz(addressLine4));
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
    /**
     * Classify the customer into a Wingest {@code tipcli} code. The rule
     * tree mirrors the user's spec verbatim:
     *
     * <pre>
     *   customerType == "Distribución" + (vatRegime in {R1, R2} &amp;&amp; taxInvestment) → "DIS2"
     *   customerType == "Distribución"                                                  → "DIS"
     *   customerType != "Distribución" + vatRegime == "R2"                              → "EMPP"
     *   activity.hasActivity("COL")                                                    → "COL"
     *   activity.hasActivity("ORG")                                                    → "ORG"
     *   activity.hasActivity("EMPP")                                                   → "EMPP"
     *   activity.hasActivity("Particulares")                                           → "PAR"
     *   else                                                                           → "PAR"
     * </pre>
     *
     * The activity checks are evaluated in priority order against a
     * {@link Activity} VO that can hold one or more entries — the first
     * match wins. Precedence is <strong>COL &gt; ORG &gt; EMPP &gt;
     * Particulares</strong>: when Datom supplies several activities on
     * the same customer (e.g. {@code {COL, EMPP}}) the strongest signal
     * wins, regardless of insertion order.
     */
    static String resolveTipcli(CustomerTypeName customerType, CustomerIdentification id) {
        String typeValue = customerType != null ? customerType.value() : null;
        String regime = id.vatRegime() != null ? id.vatRegime().code() : null;

        if ("Distribución".equalsIgnoreCase(typeValue)) {
            boolean hasInvestmentRegime = "R1".equals(regime) || "R2".equals(regime);
            if (hasInvestmentRegime && id.taxInvestment()) {
                return "DIS2";
            }
            return "DIS";
        }

        if ("R2".equals(regime)) {
            return "EMPP";
        }

        Activity activity = id.activity();
        if (activity.hasActivity("COL"))         return "COL";
        if (activity.hasActivity("ORG"))         return "ORG";
        if (activity.hasActivity("EMPP"))        return "EMPP";
        if (activity.hasActivity("Particulares")) return "PAR";
        return "PAR";
    }
}
