package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.boot.MetadataSources;
import org.hibernate.service.ServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SalesNoteLineEntityMappingTest {

    private ServiceRegistry registry;
    private SessionFactory sessionFactory;

    @BeforeEach
    void setUp() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.JAKARTA_JDBC_DRIVER, "org.h2.Driver")
                .applySetting(AvailableSettings.JAKARTA_JDBC_URL, "jdbc:h2:mem:albfacli;DB_CLOSE_DELAY=-1")
                .applySetting(AvailableSettings.JAKARTA_JDBC_USER, "sa")
                .applySetting(AvailableSettings.JAKARTA_JDBC_PASSWORD, "")
                .applySetting(AvailableSettings.DIALECT, "org.hibernate.dialect.H2Dialect")
                .applySetting(AvailableSettings.HBM2DDL_AUTO, "create-drop")
                .applySetting(AvailableSettings.SHOW_SQL, "false")
                .build();

        sessionFactory = new MetadataSources(registry)
                .addAnnotatedClass(SalesNoteEntity.class)
                .addAnnotatedClass(SalesNoteLineEntity.class)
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
    void line_resolves_its_header_through_the_natural_composite_key() {
        SalesNoteEntity header = new SalesNoteEntity();
        SalesNoteEntityId headerId = new SalesNoteEntityId();
        headerId.setCan("B");
        headerId.setEjealb(2026);
        headerId.setNumalb(42);
        header.setId(headerId);

        SalesNoteLineEntity line = new SalesNoteLineEntity();
        line.getIdentification().setCan("B");
        line.getIdentification().setEjealb(2026);
        line.getIdentification().setNumalb(42);
        line.getIdentification().setNumlin(1);
        line.getItem().setCodart("000100440");

        try (Session session = sessionFactory.openSession()) {
            session.getTransaction().begin();
            session.persist(header);
            session.persist(line);
            session.getTransaction().commit();
        }

        try (Session session = sessionFactory.openSession()) {
            SalesNoteLineEntity reloaded = session.find(SalesNoteLineEntity.class, line.getIdrecno());

            assertThat(reloaded).isNotNull();
            assertThat(reloaded.getNote()).isNotNull();
            assertThat(reloaded.getNote().getId().getCan()).isEqualTo("B");
            assertThat(reloaded.getNote().getId().getEjealb()).isEqualTo(2026);
            assertThat(reloaded.getNote().getId().getNumalb()).isEqualTo(42);
        }
    }
}
