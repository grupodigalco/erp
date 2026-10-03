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
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.customer.domain.valueobjects.VatRegime;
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
import com.digalco.erp.shared.domain.valueobjects.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.DateTime;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.PersonType;
import com.digalco.erp.shared.domain.valueobjects.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.TransportType;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Pure static mapper from the domain {@link Customer} aggregate to the Wingest
 * JPA mirror {@link CustomerEntity}.
 *
 * <h2>Composition</h2>
 *
 * Six phase methods build up the entity, four component-embeddable groups
 * and one aggregate-scalar step:
 * <ul>
 *   <li>{@link #applyIdentification(CustomerEntity, CustomerIdentification)} —
 *       populates {@link CustomerEntity#getIdentification()}.</li>
 *   <li>{@link #applyCommercial(CustomerEntity, CustomerCommercial,
 *       CustomerIdentification, String)} — populates
 *       {@link CustomerEntity#getCommercial()}.</li>
 *   <li>{@link #applyPaymentMethod(CustomerEntity, Customer, String)} —
 *       populates {@link CustomerEntity#getPaymentMethod()}.</li>
 *   <li>{@link #applyContact(CustomerEntity, CustomerContact)} —
 *       populates {@link CustomerEntity#getContact()}.</li>
 *   <li>{@link #applyAddress(CustomerEntity, CustomerAddress,
 *       PostalCodeProjection, CustomerIdentification)} — populates
 *       {@link CustomerEntity#getAddress()}.</li>
 *   <li>{@link #applyOthersFields(CustomerEntity, Customer)} —
 *       populates the loose columns ({@code bloquear}, {@code obs},
 *       {@code libre1}, {@code fecalt}, {@code obsint}).
 *       {@code libre1} mirrors {@code identification.tradeName()} (the
 *       same value written to {@code nomcom}, duplicated for legacy
 *       compat); {@code obsint} JSON snapshot is sourced entirely from
 *       the domain (not from the {@code PostalCodeProjection}); see
 *       {@link #buildObsintJson}.</li>
 * </ul>
 * The top-level {@link #toEntity(Customer, String, PostalCodeProjection)}
 * chains them in the order the adapter invokes.
 *
 * <h2>Side-effect of the architecture decision on this mapper</h2>
 *
 * Per the user's chosen path (option B), the adapter injects the
 * {@code LocatePostalCodeUseCase} and {@code LocatePaymentMethodUseCase}
 * and resolves external codes BEFORE calling the mapper. That is why
 * {@link #toEntity(Customer, String, PostalCodeProjection)} accepts a
 * pre-resolved {@code forpagCode} AND {@code postalProjection}: the
 * mapper itself never touches a port. Both lookups are resolved
 * upstream so the mapper stays a stateless projection.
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
 * <h2>{@code obsint} JSON snapshot</h2>
 *
 * {@code applyOthersFields} writes a domain-sourced JSON snapshot into
 * the {@code obsint} varchar(MAX) column (see
 * {@link #buildObsintJson}). The 11 keys describe the customer as Datom
 * sees it — the country name comes from the domain {@code Country}
 * (Datom source), not from {@code PostalCodeProjection.country()} (the
 * Wingest source). The asymmetry is intentional and lives in ADR-011 §5.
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

    // ------------------------------------------------------------------------
    // DDL column-length caps for the unbounded string columns this mapper
    // populates from the domain. Every cap mirrors the @Column(length = N)
    // declaration on the corresponding field of CustomerEntity*. If a future
    // schema migration widens one of these columns, the matching constant
    // must be raised here too — the mapper is the only place where the
    // DDL ↔ domain bound lives in code.
    //
    // Fields are classified into two buckets per ADR-009:
    //   - ROUND-TRIP (cif) → exposed as a public cap; the adapter enforces it
    //     as a 422 validation failure. The mapper NEVER truncates a round-trip
    //     field because doing so would silently corrupt a fiscal identifier.
    //   - DERIVED (nom, nomcom, email, ...) → capped silently via
    //     {@link #truncate(String, int)}. The mapper is free to clamp
    //     derived fields because Datom is the source of truth and the
    //     ERP Externo only displays them.
    //
    // CIF_MAX is exposed (public) instead of truncated: truncating the
    // customer's fiscal identifier would silently alter a load-bearing
    // field, so the mapper never calls {@code truncate(cif, CIF_MAX)}.
    // The adapter (WingestCustomerGateway.save) is the layer that enforces
    // the cap as a hard validation failure — it calls
    // {@link #resolveCif(CustomerIdentification)} and surfaces a 422 when
    // the composed cif exceeds {@link #CIF_MAX}. The check lives in the
    // adapter (not here) because the mapper is a stateless projection;
    // the error contract is per-adapter (a future SQLpyme adapter may set
    // its own cap).
    //
    // See ADR-009 (docs/architecture/adr/ADR-009-politica-truncado-campos-sync-erp.md)
    // for the full policy: how to classify new fields, where the cap lives,
    // and why the check belongs in the adapter and not in the domain.
    // ------------------------------------------------------------------------
    public static final int CIF_MAX = 20;         // CustomerEntityIdentification.cif
    private static final int NOM_MAX = 120;        // CustomerEntityIdentification.nom
    private static final int NOMCOM_MAX = 50;       // CustomerEntityIdentification.nomcom
    private static final int EMAIL_MAX = 100;       // CustomerEntityContact.email
    private static final int PERCON_MAX = 50;       // CustomerEntityContact.percon
    private static final int CAL2_MAX = 100;        // CustomerEntityAddress.cal2
    private static final int POB_MAX = 50;          // CustomerEntityAddress.pob
    private static final int ESTADO_MAX = 25;       // CustomerEntityAddress.estado
    private static final int PAIS_MAX = 25;         // CustomerEntityAddress.pais
    private static final int LIBRE1_MAX = 50;       // CustomerEntityOthersFields.libre1 (duplicado compat)
    private static final int OBSINT_MAX = 1048576;  // CustomerEntityOthersFields.obsint (varchar(MAX))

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

        // --- Identification (mapped: codcli, nom, nomcom, residenceType, groupCode → codter) ---
        // Country is a placeholder per ADR-011: the entity never persists
        // Country; the production toEntity path uses the domain Country
        // from the use case. Bypass canonical constructor accepts null
        // name; CountryCode carries the alpha-2 only.
        CustomerIdentification identification = new CustomerIdentification(
                new Code(entity.getCodcli()),
                new Country(new CountryCode("ES"), null),
                resolveResidenceType(id.getTipivacl2()),
                new VatNumber(new CountryCode("ES"), "00000000X"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                null,  // vatRegime — unmasking from regiva is future work
                null,  // withholdings — unmasking from tanirpf is future work
                false, // taxInvestment — not stored on CustomerEntity today
                new LegalName(nz(id.getNom())),
                new TradeName(nz(id.getNomcom())),
                new Activity(Set.of("Empresa")),     // placeholder — see Javadoc
                resolveGroupCode(id.getCodter()));   // groupCode — codter is the Wingest mirror

        // --- Commercial (placeholder; only riecon is mapped) ---
        // TEMP T2 placeholder: currency is null on the bypass path; coddiv
        // round-trip is future work (the current scope intentionally omits
        // coddiv → Currency; see odd/tasks/customer-currency.md T7+).
        CustomerCommercial commercialVO = new CustomerCommercial(
                BillingType.MONTHLY,
                commercial.getRiecon() != null ? new CreditRisk(commercial.getRiecon()) : null,
                new CustomerTypeName(""),         // tipcli → name is future work
                new AgentName(""),                // codrep → name is future work
                TransportType.PAID,
                new ShippingServiceName(nz(commercial.getTippor())),
                null);                             // currency — see placeholder comment above

        // --- PaymentMethod (placeholder name; days + installment-schedule mapped) ---
        List<Integer> dayList = new ArrayList<>();
        if (pm.getDiapag1() != null && pm.getDiapag1() != 0) {
            dayList.add(pm.getDiapag1());
        }
        if (pm.getDiapag2() != null && pm.getDiapag2() != 0) {
            dayList.add(pm.getDiapag2());
        }
        // PRIPAG/NUMPAG live on CustomerEntityPaymentMethod. The DDL
        // default 0 means "no installment schedule"; collapse it to
        // null so the domain preserves the semantic absence (the same
        // convention the payment-days slots use for DIAPAG1/2 = 0).
        PaymentIntervalDays intervalDays = (pm.getPripag() != null && pm.getPripag() != 0)
                ? PaymentIntervalDays.create(pm.getPripag())
                : null;
        NumberOfPayments numberOfPayments = (pm.getNumpag() != null && pm.getNumpag() != 0)
                ? NumberOfPayments.create(pm.getNumpag())
                : null;
        CustomerPaymentMethod paymentMethodVO = new CustomerPaymentMethod(
                new PaymentMethodName(""),  // forpag → name reverse-lookup is future work
                dayList.isEmpty() ? null : PaymentDays.of(dayList),
                intervalDays,
                numberOfPayments);

        return new Customer(
                identification,
                commercialVO,
                paymentMethodVO,
                null,   // billingAddress — full reconstruction is future work
                null,   // contact — full reconstruction is future work
                // registrationDate ← derivation from fecalt. The Wingest
                // FECALT column is NOT NULL on the DDL, so the bypass
                // canonical constructor (`new RegistrationDate(dateTime)`)
                // always receives a non-null value here — we use bypass
                // (not `RegistrationDate.of(...)`) per ADR-007 to preserve
                // the read-path discipline (no re-validation of
                // already-stored data; legacy rows survive the read).
                new RegistrationDate(DateTime.of(others.getFecalt())),
                null,   // notes — obs is not read in this iteration
                !others.isBloquear());  // active is the inverse of bloquear
    }

    /**
     * Apply the eight {@link CustomerIdentification}-derived columns onto an
     * existing entity. Package-private seam used both by
     * {@link #toEntity(Customer, String)} and by any future wiring that wants
     * to apply only this slice (e.g. an UPDATE that touches only
     * Identification).
     *
     * <p>Nullable VOs ({@code vatRegime}, {@code withholdings}) are skipped
     * when {@code null} — the column keeps whatever value the caller passed
     * to the entity constructor / setter. {@code groupCode} is also nullable
     * but the corresponding column ({@code codter}) is NOT NULL, so the
     * mapper writes the empty default when {@code groupCode == null}.
     *
     * <p>{@code nom} (length=120) and {@code nomcom} (length=50) are
     * truncated to their DDL column length because the bridge does NOT
     * bound the corresponding domain VOs (Datom does not impose an upper
     * limit). See {@link #truncate(String, int)} for the rule.
     */
    static void applyIdentification(CustomerEntity entity, CustomerIdentification id) {
        entity.setCodcli(id.code().value());
        CustomerEntityIdentification w = entity.getIdentification();
        w.setNom(truncate(id.legalName().value(), NOM_MAX));
        w.setNomcom(truncate(id.tradeName().value(), NOMCOM_MAX));
        w.setCif(resolveCif(id));
        w.setTipodni(id.identificationType().ordinal());
        w.setTipivacl2(resolveTipivacl2(id.residenceType()));
        w.setTipivacli(resolveTipivacli(id.vatRegime()));
        w.setCodter(resolveCodter(id.groupCode()));
        w.setEsvies(id.identificationType() == IdentificationType.NIF_IVA);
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
     * Apply the five {@code CustomerPaymentMethod}-derived columns
     * (the Wingest {@code forpag} code, the two {@code diapag*}
     * day slots, and the two installment-schedule slots
     * {@code pripag} + {@code numpag}) onto the entity. Receives the
     * pre-resolved {@code forpagCode} from the adapter — the mapper
     * never queries Wingest directly.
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
     *
     * <p>Behavior of the installment-schedule slots:
     * <ul>
     *   <li>{@code intervalDays} is {@code null} → {@code pripag = 0}
     *       (no installment schedule; DDL default).</li>
     *   <li>{@code intervalDays} non-null → {@code pripag = value}.</li>
     *   <li>{@code numberOfPayments} is {@code null} → {@code numpag = 0}.</li>
     *   <li>{@code numberOfPayments} non-null → {@code numpag = value}.</li>
     * </ul>
     */
    static void applyPaymentMethod(CustomerEntity entity,
                                    Customer customer,
                                    String forpagCode) {
        CustomerEntityPaymentMethod w = entity.getPaymentMethod();
        w.setForpag(forpagCode);
        mapPaymentDays(w, customer.paymentMethod().paymentDays());
        mapInstallmentSchedule(w, customer.paymentMethod().intervalDays(),
                customer.paymentMethod().numberOfPayments());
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
     *   <li>{@code tel1} = {@link com.digalco.erp.shared.domain.valueobjects.PhoneNumber#localNumber()}
     *       (only the local subscriber number, no international prefix).
     *       The country and prefix are intentionally dropped: the country
     *       lives in {@code codpais}/{@code pais} via the Address phase,
     *       and omitting the prefix prevents size overflow when downstream
     *       transportistas concatenate the billing address with the phone
     *       in a single fixed-width field. Wingest's {@code TEL1} is
     *       {@code varchar(20)}; the local number always fits.</li>
     *   <li>{@code email} = {@code contact.email().value()} (truncated to
     *       {@code varchar(100)} — see {@link #truncate(String, int)}).</li>
     *   <li>{@code percon} = {@code "<first> <last>"} when {@code last}
     *       is non-blank, otherwise {@code first} (handles contacts with
     *       no last name without leaving a trailing space). Truncated to
     *       {@code varchar(50)}.</li>
     * </ul>
     */
    static void applyContact(CustomerEntity entity, CustomerContact contact) {
        if (contact == null) {
            return;
        }
        CustomerEntityContact w = entity.getContact();
        w.setTel1(contact.phone().localNumber());
        w.setEmail(truncate(contact.email().value(), EMAIL_MAX));
        w.setPercon(truncate(
                concatContactName(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName().value()),
                PERCON_MAX));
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
     *       → {@code cal1} (truncated to 100 chars by the helper itself)</li>
     *   <li>{@code city} → {@code cal2} (truncated to 100 chars)</li>
     *   <li>{@code postalCode} → {@code codpos}</li>
     *   <li>{@code projection.city()} → {@code pob} (truncated to 50 chars)</li>
     *   <li>{@code projection.province()} → {@code estado}
     *       (truncated to 25 chars)</li>
     *   <li>{@code projection.country()} → {@code pais}
     *       (truncated to 25 chars)</li>
     *   <li>{@code buildUsuprop(...)} → {@code usuprop} (4-line composite,
     *       {@code \n}-separated)</li>
     * </ul>
     *
     * <p>All four address-side string columns sourced from unbounded
     * inputs (the domain {@link com.digalco.erp.shared.domain.valueobjects.City}
     * VO and the {@link PostalCodeProjection} record) are truncated to
     * their DDL column length — see {@link #truncate(String, int)}.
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
        w.setCal2(truncate(address.city().value(), CAL2_MAX));
        w.setCodpos(address.postalCode().value());
        if (projection != null) {
            w.setPob(truncate(projection.city(), POB_MAX));
            // codpais is a vestigial column in Wingest's clientes table — it
            // is not populated by the bridge (stays at the DDL default 0).
            // The country for the customer's address lives in the poblacio
            // reference table, not in the customer row. See ADR-007.
            w.setEstado(truncate(projection.province(), ESTADO_MAX));
            w.setPais(truncate(projection.country(), PAIS_MAX));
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
     * Apply the four aggregate-scalar columns:
     * <ul>
     *   <li>{@code customer.active()} → {@code entity.bloquear} —
     *       primitive boolean, direct.</li>
     *   <li>{@code customer.notes()} → {@code entity.obs} — nullable in
     *       the domain, defaults to {@code ""} (column is NOT NULL).</li>
     *   <li>{@code customer.identification().tradeName().value()} →
     *       {@code entity.libre1} — duplicado verbatim del nombre comercial
     *       que ya se vuelca en {@code nomcom}. Truncado a {@link #LIBRE1_MAX}
     *       (varchar(50)). Compat legacy con informes / plantillas Wingest
     *       que leen {@code LIBRE1}. DERIVED per ADR-009 → truncate silencioso.
     *       La dirección inversa (toDomain ← libre1) NO se mapea: el
     *       reconstruir del nombre comercial se hace desde {@code nomcom},
     *       más autoritario por convención Wingest.</li>
     *   <li>{@code customer.registrationDate().dateTime().value()} →
     *       {@code entity.fecalt} — skipped when the VO is {@code null};
     *       the entity constructor's {@code LocalDateTime.now()} default
     *       stays as a sensible "creation timestamp" fallback.</li>
     *   <li>Serialized domain snapshot → {@code entity.obsint} — a
     *       JSON object with 11 keys describing the customer's contact
     *       and fiscal identity (see {@link #buildObsintJson}). Written
     *       only when the customer carries a billing address; otherwise
     *       {@code obsint} stays at its constructor default ({@code ""}).
     *       Truncated to {@link #OBSINT_MAX} chars per ADR-009
     *       (derived field — the JSON is informational only; Datom is
     *       the source of truth).</li>
     * </ul>
     *
     * <p>{@code tipivacli} (previously a fourth scalar here) moved to
     * {@link CustomerEntityIdentification} alongside the other
     * {@code CustomerIdentification}-derived columns and is now written by
     * {@link #applyIdentification(CustomerEntity, CustomerIdentification)}.
     *
     * <p>Unlike the four component-embeddable {@code apply*} steps, the
     * four scalar columns stay physically on {@link CustomerEntity} (in
     * regions 3, 21, 18 and 21 respectively). They are not enough of a
     * cohesive group to warrant a fifth embeddable — the existing region
     * organization already gives them adequate locality.
     *
     * <p><strong>Why {@code obsint} is built from the domain (not the
     * entity):</strong> per ADR-011 §5, two name sources coexist by
     * design — {@code Country.name} (Datom-supplied, on the wire) and
     * {@code CustomerEntityAddress.pais} (Wingest-supplied, on the
     * entity). The JSON in {@code obsint} snapshots the customer-facing
     * identity as Datom sees it, so every field is sourced from the
     * domain: {@code address.province().value()} for state,
     * {@code address.country().name()} for country,
     * {@code address.country().code().value()} for the alpha-2 ISO.
     * The adapter still uses the {@link PostalCodeProjection} to feed
     * the entity columns (via {@link #applyAddress}), but that
     * projection is intentionally NOT threaded into this step — the
     * obsint JSON is a Customer-side snapshot by design.
     */
    static void applyOthersFields(CustomerEntity entity, Customer customer) {
        CustomerEntityOthersFields w = entity.getOthersFields();
        // ts is stamped at every apply (last modification semantics,
        // per the customer-registrationdate-required-and-ts-stamping
        // change). The entity constructor's `ts = now()` is a NOT NULL
        // safety net only — applyOthersFields overwrites it with the
        // wall clock at the moment of the call.
        w.setTs(LocalDateTime.now());
        w.setBloquear(customer.active());
        w.setObs(customer.notes() != null ? customer.notes() : "");
        w.setLibre1(truncate(
                customer.identification().tradeName().value(),
                LIBRE1_MAX));
        // coddiv ← commercial.currency() — see resolveCoddiv. The mapper is
        // the sole owner of the ISO 4217 → Wingest CODDIV translation
        // (Clean Architecture / ADR-002 §5); the VO is ERP-agnostic.
        // Null safety: the DTO mapper supplies a non-null currency (defaulting
        // to EUR when Datom omits the field), but the bypass path on
        // CustomerCommercial may carry null (per ADR-007). Default to the
        // Wingest empty-sentinel (= EUR) in that case so the column always
        // stays at a valid 3-char value.
        w.setCoddiv(resolveCoddiv(customer.commercial().currency()));
        if (customer.registrationDate() != null) {
            w.setFecalt(customer.registrationDate().dateTime().value());
        }
        if (customer.billingAddress() != null) {
            w.setObsint(truncate(
                    buildObsintJson(customer.billingAddress(),
                            customer.contact(),
                            customer.identification()),
                    OBSINT_MAX));
        }
    }

    /**
     * Project the domain {@link com.digalco.erp.customer.domain.valueobjects.Currency}
     * onto the Wingest {@code CODDIV char(3)} column. The mapping is fixed
     * by the Wingest DDL convention — EUR is implicit (the DDL {@code ''}
     * default, which SQL Server renders as three spaces in a {@code char(3)}
     * column), while USD and GBP have explicit codes:
     *
     * <ul>
     *   <li>{@code EUR} → {@code "   "} (three spaces, the DDL empty-sentinel
     *       for the base currency).</li>
     *   <li>{@code USD} → {@code "002"}.</li>
     *   <li>{@code GBP} → {@code "003"}.</li>
     * </ul>
     *
     * <p>This helper lives on the entity mapper (not on the VO) per
     * ADR-002 §5: the VO is ERP-agnostic; the ISO 4217 → Wingest code
     * translation belongs to infrastructure. {@code null} falls back to
     * the EUR empty-sentinel, matching the DDL default and covering the
     * ADR-007 bypass path on {@code CustomerCommercial}.</p>
     *
     * <p>Package-private (visible to the entity-mapper test) — the
     * adapter never calls this directly because {@code applyOthersFields}
     * is the only writer.</p>
     */
    static String resolveCoddiv(com.digalco.erp.customer.domain.valueobjects.Currency currency) {
        if (currency == null) {
            return "   ";
        }
        return switch (currency) {
            case EUR -> "   ";
            case USD -> "002";
            case GBP -> "003";
        };
    }

    /**
     * Compose the {@code cif} column from the fiscal {@code vatNumber} and the
     * issuing {@code countryCode}. Spanish VAT is stored verbatim; every other
     * country is prefixed with the alpha-2 code (see class Javadoc).
     *
     * <p>Exposed (public static) so the adapter can call it BEFORE the
     * mapper runs and enforce {@link #CIF_MAX} as a 422 validation failure.
     * The mapper itself never truncates the cif; an overflow there is a
     * hard validation failure, not a soft clamp.</p>
     */
    public static String resolveCif(CustomerIdentification id) {
        String vat = id.vatNumber().value();
        String code = id.country().code().value();
        return SPAIN_CODE.equals(code)
                ? vat
                : code + vat;
    }

    /**
     * Project the domain {@link ResidenceType} onto the Wingest
     * {@code tipivacl2} column (1..4). The mapping lives here on
     * purpose: the domain enum has no business knowing the Wingest codeset.
     * {@code null} falls back to {@link ResidenceType#SPAIN} (1) — the
     * mapper never leaves {@code tipivacl2} uninitialised.
     */
    static int resolveTipivacl2(ResidenceType residenceType) {
        if (residenceType == null) {
            return 1;
        }
        return switch (residenceType) {
            case SPAIN          -> 1;
            case EU             -> 2;
            case NON_EU         -> 3;
            case CANARY_ISLANDS -> 4;
        };
    }

    /**
     * Inverse of {@link #resolveTipivacl2}: rebuild the {@link ResidenceType}
     * from the {@code tipivacl2} column. Unknown codes (e.g. the historical
     * {@code 0} written by the un-mapped JPA default) fall back to
     * {@link ResidenceType#SPAIN}.
     */
    static ResidenceType resolveResidenceType(Integer tipivacl2) {
        if (tipivacl2 == null) {
            return ResidenceType.SPAIN;
        }
        return switch (tipivacl2) {
            case 1 -> ResidenceType.SPAIN;
            case 2 -> ResidenceType.EU;
            case 3 -> ResidenceType.NON_EU;
            case 4 -> ResidenceType.CANARY_ISLANDS;
            default -> ResidenceType.SPAIN;
        };
    }

    /**
     * Project the customer's VAT regime onto the Wingest {@code tipivacli}
     * char(1) column. The mapping is fixed by the user's spec — no fallbacks
     * other than {@code "M"} for null / unclassified codes.
     *
     * <ul>
     *   <li>{@code "D"} — intracomunitario, recargo de equivalencia,
     *       inversión del sujeto pasivo: {@code C6, R2, S6, V5}.</li>
     *   <li>{@code "E"} — exento / exportación / asimilados:
     *       {@code R3, R4, R5, R6, R8, R9, S2, S7, S8, S9, SB, SC, SD, V2}.</li>
     *   <li>{@code "M"} (default) — every other code (including {@code null}
     *       and codes outside the two lists).</li>
     * </ul>
     */
    static String resolveTipivacli(VatRegime vatRegime) {
        if (vatRegime == null) {
            return "M";
        }
        return switch (vatRegime.code()) {
            case "C6", "R2", "S6", "V5" -> "D";
            case "R3", "R4", "R5", "R6", "R8", "R9",
                 "S2", "S7", "S8", "S9",
                 "SB", "SC", "SD",
                 "V2" -> "E";
            default -> "M";
        };
    }

    /**
     * Project the customer's group-membership code onto the Wingest
     * {@code codter} varchar(12) column. The column is always present in
     * the DDL (NOT NULL) so the bridge must write a value:
     * <ul>
     *   <li>{@code null} groupCode → {@code ""} (standalone cliente,
     *       does not belong to any group);</li>
     *   <li>positive {@code int} → {@code String.valueOf(int)}. A Java
     *       {@code int} maxes out at {@code Integer.MAX_VALUE} = 10 chars,
     *       so it always fits {@code varchar(12)} without truncation.</li>
     * </ul>
     */
    static String resolveCodter(com.digalco.erp.customer.domain.valueobjects.GroupCode groupCode) {
        if (groupCode == null) {
            return "";
        }
        return String.valueOf(groupCode.value());
    }

    /**
     * Inverse of {@link #resolveCodter}: rebuild a {@code GroupCode} from the
     * {@code codter} column. The DDL default is {@code ""} (no group).
     * Any non-empty all-digit string within {@code int} range becomes the
     * wrapped value; everything else (including {@code null}) falls back to
     * {@code null} (standalone cliente).
     */
    static com.digalco.erp.customer.domain.valueobjects.GroupCode resolveGroupCode(String codter) {
        if (codter == null || codter.isEmpty()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(codter);
            if (parsed <= 0) {
                return null;
            }
            return new com.digalco.erp.customer.domain.valueobjects.GroupCode(parsed);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Map the {@link BillingType} enum to its 2-char Wingest {@code tipfac} code. */
    private static String mapBillingType(BillingType billingType) {
        return switch (billingType) {
            case DAILY     -> "DI";
            case WEEKLY    -> "SE";
            case MONTHLY   -> "ME";
            case DEPOSIT30 -> "D3";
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
     * Project the installment-schedule pair
     * ({@link PaymentIntervalDays}, {@link NumberOfPayments}) onto the
     * two Wingest columns ({@code pripag}, {@code numpag}). The
     * validated VOs have already enforced the {@code [1, 999]} range,
     * so the helper only handles the {@code null} → {@code 0}
     * collapse and the verbatim unwrap otherwise.
     *
     * @param w                the payment-method embeddable to populate
     * @param intervalDays     day gap between installments
     *                          ({@code null} → {@code pripag = 0})
     * @param numberOfPayments total number of installments
     *                          ({@code null} → {@code numpag = 0})
     */
    private static void mapInstallmentSchedule(CustomerEntityPaymentMethod w,
                                                PaymentIntervalDays intervalDays,
                                                NumberOfPayments numberOfPayments) {
        w.setPripag(intervalDays == null ? 0 : intervalDays.value());
        w.setNumpag(numberOfPayments == null ? 0 : numberOfPayments.value());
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

    /**
     * Build the JSON payload written to {@code CustomerEntity.obsint}
     * (varchar(MAX), column {@code OBSINT}). Shape mirrors the legacy
     * Wingest bridge from the previous project, where the operator-facing
     * client record carried an embedded JSON snapshot of the customer
     * identity for the invoice JasperReports template.
     *
     * <p><strong>100% Customer-sourced:</strong> every field of the JSON
     * is read from the domain aggregate, NOT from
     * {@code PostalCodeProjection} and NOT from the entity. The province
     * travels on the wire (per the user's call-site requirement:
     * Datom is the source of truth — the bridge does not couple the
     * domain to the Wingest ERP's postal-code lookup). The 11 keys are
     * emitted in the legacy order (which matters for round-trip with
     * the operator's print layouts); {@link ObjectNode} preserves
     * insertion order so the JSON writer outputs the keys in exactly
     * this sequence:
     *
     * <ol>
     *   <li>{@code fullname} — contact person's {@code "<first> <last>"}
     *       (or just {@code first} when last is blank). Empty when
     *       {@code contact == null}.</li>
     *   <li>{@code company} — {@code identification.legalName().value()}
     *       (the razón social).</li>
     *   <li>{@code nif} — {@code identification.vatNumber().value()} raw
     *       (no country prefix; the prefixed form lives in {@code cif}).</li>
     *   <li>{@code address} — same composition rule as {@code cal1}
     *       ({@link #concatStreet}), so the JSON's address line matches
     *       the entity's {@code CAL1} column.</li>
     *   <li>{@code city} — {@code address.city().value()}.</li>
     *   <li>{@code postcode} — {@code address.postalCode().value()}.</li>
     *   <li>{@code state} — {@code address.province().value()} (the
     *       province travels on the wire from Datom; the bridge does
     *       NOT derive it from the postal-code projection).</li>
     *   <li>{@code country} — {@code address.country().name()} (the
     *       Datom-supplied country name). Per the user's call-site
     *       requirement and ADR-011 §5: this field uses the domain
     *       source, NOT {@code projection.country()} (Wingest source).</li>
     *   <li>{@code iso} — {@code address.country().code().value()}
     *       (alpha-2 ISO code).</li>
     *   <li>{@code email} — {@code contact.email().value()}. Empty when
     *       {@code contact == null}.</li>
     *   <li>{@code phone} — {@code contact.phone().localNumber()} (the
     *       subscriber digits only — no international prefix). Empty
     *       when {@code contact == null}.</li>
     * </ol>
     *
     * <p>Values that resolve to {@code null} are written as the empty
     * string so the JSON shape stays uniform (no key is dropped because
     * of a missing VO field). The {@code null}-contact branch keeps
     * {@code fullname}/{@code email}/{@code phone} as {@code ""}; the
     * rest of the fields keep coming from {@code address} and
     * {@code identification} (Customer-side data).</p>
     */
    private static String buildObsintJson(CustomerAddress address,
                                       CustomerContact contact,
                                       CustomerIdentification identification) {
        ObjectNode root = JsonMapper.builder().build().createObjectNode();
        // 1. fullname (contact person)
        root.put("fullname", contact == null
                ? ""
                : concatContactName(
                        contact.contactPersonFirstName().value(),
                        contact.contactPersonLastName().value()));
        // 2. company (razón social)
        root.put("company", identification.legalName().value());
        // 3. nif (raw value, no country prefix)
        root.put("nif", identification.vatNumber().value());
        // 4. address (same composition as cal1)
        root.put("address", concatStreet(
                address.streetType()    == null ? null : address.streetType().value(),
                address.streetName()    == null ? null : address.streetName().value(),
                address.streetNumber()  == null ? null : address.streetNumber().value(),
                address.floor()         == null ? null : address.floor().value(),
                address.apartment()     == null ? null : address.apartment().value()));
        // 5. city
        root.put("city", address.city().value());
        // 6. postcode
        root.put("postcode", address.postalCode().value());
        // 7. state — Customer's province, NOT the projection's province.
        //    Datom is the source of truth for the wire; Wingest may or
        //    may not persist it as a column.
        root.put("state", address.province().value());
        // 8. country — from the domain (Datom source), NOT the entity.
        root.put("country", address.country().name());
        // 9. iso — alpha-2 from the domain
        root.put("iso", address.country().code().value());
        // 10. email
        root.put("email", contact == null ? "" : contact.email().value());
        // 11. phone — localNumber, sin prefijo
        root.put("phone", contact == null ? "" : contact.phone().localNumber());

        return root.toString();
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /**
     * Clamp a domain string to the entity column's DDL length. Returns
     * {@code value} unchanged when {@code value.length() <= maxLength}; in
     * particular {@code null} passes through (the column is set on the
     * entity verbatim — the mapper does not synthesise empty strings).
     *
     * <p>This helper exists because <strong>the domain does not bound the
     * length</strong> of any string VO: Datom does not impose an upper
     * limit on the legal name, the trade name, the email, the city or the
     * postal-lookup projection. The external ERP (Wingest) imposes
     * {@code varchar(N)} caps on every persisted column, so the mapper
     * is the natural seam for the clamp. The pattern mirrors the
     * existing {@link #concatStreet} handling for {@code cal1}
     * ({@code substring(0, 100)}).
     *
     * <p><strong>Known trade-off (intentional):</strong> the cut is at a
     * UTF-16 code-unit boundary. A surrogate pair that straddles the
     * cut point would be split into an unpaired surrogate on the
     * truncated side. Spanish text is BMP-only so the risk is purely
     * theoretical for the current customer profile; a future migration
     * that introduces emojis or supplementary-plane glyphs in the
     * customer master data must revisit this rule.
     *
     * @param value     the source string (may be {@code null})
     * @param maxLength the DDL column length in chars
     * @return the source unchanged when within limit, otherwise the
     *         first {@code maxLength} chars
     */
    static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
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
