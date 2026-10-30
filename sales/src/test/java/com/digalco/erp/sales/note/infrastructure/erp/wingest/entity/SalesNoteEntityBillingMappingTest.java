package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.boot.MetadataSources;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.service.ServiceRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SalesNoteEntityBillingMappingTest {

    private ServiceRegistry registry;
    private SessionFactory sessionFactory;

    @BeforeEach
    void setUp() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.JAKARTA_JDBC_DRIVER, "org.h2.Driver")
                .applySetting(AvailableSettings.JAKARTA_JDBC_URL, "jdbc:h2:mem:albfacca_billing;DB_CLOSE_DELAY=-1")
                .applySetting(AvailableSettings.JAKARTA_JDBC_USER, "sa")
                .applySetting(AvailableSettings.JAKARTA_JDBC_PASSWORD, "")
                .applySetting(AvailableSettings.DIALECT, "org.hibernate.dialect.H2Dialect")
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "create-drop")
                .applySetting(AvailableSettings.SHOW_SQL, "false")
                .build();

        sessionFactory = new MetadataSources(registry)
                .addAnnotatedClass(SalesNoteEntity.class)
                .buildMetadata()
                .buildSessionFactory();
    }

    @AfterEach
    void tearDown() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
        if (registry != null) {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    @DisplayName("A note starts with no invoice: ejefac and numfac default to zero")
    void a_note_starts_without_an_invoice() {
        SalesNoteEntity note = new SalesNoteEntity();

        assertThat(note.getBilling().getEjefac()).isZero();
        assertThat(note.getBilling().getNumfac()).isZero();
    }

    @Test
    @DisplayName("The billing columns are persisted and read back")
    void the_billing_columns_round_trip() {
        SalesNoteEntity note = new SalesNoteEntity();
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan("B");
        id.setEjealb(2026);
        id.setNumalb(42);
        note.setId(id);
        note.getBilling().setEjefac(2026);
        note.getBilling().setNumfac(987);

        try (Session session = sessionFactory.openSession()) {
            session.getTransaction().begin();
            session.persist(note);
            session.getTransaction().commit();
        }

        try (Session session = sessionFactory.openSession()) {
            SalesNoteEntity reloaded = session.find(SalesNoteEntity.class, note.getId());

            assertThat(reloaded).isNotNull();
            assertThat(reloaded.getBilling().getEjefac()).isEqualTo(2026);
            assertThat(reloaded.getBilling().getNumfac()).isEqualTo(987);
        }
    }
}
