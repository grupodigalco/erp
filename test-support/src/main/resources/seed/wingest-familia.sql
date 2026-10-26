-- Canonical seed of the Wingest `familia` table (COPEUR02.dbo.familia).
--
-- The rows below are the real families of the external ERP, extracted from
-- COPEUR02.dbo.familia. They are the data the category resolution
-- (CategoryCodeResolver -> WingestCategoryGateway -> articulo.CODFAM) is
-- verified against in the integration tests.
--
-- The database is NOT qualified on purpose: the integration tests run
-- against the dedicated per-module database of the Testcontainers container
-- (erp_bridge_it_shared, erp_bridge_it_catalog - ADR-019 / ADR-020), not
-- against COPEUR02, so `dbo.familia` resolves inside the module database.
--
-- The DELETE comes first because every integration test re-seeds the table in
-- its @BeforeEach while the schema is recreated by Hibernate (ddl-auto=
-- create-drop) per test context: a plain INSERT would fail with a duplicate
-- key on the second test. The DELETE is scoped to the codes seeded by this
-- script only, so it never touches rows seeded by other tests (e.g. the
-- '00007' row written through the JPA mapping).

DELETE FROM dbo.familia WHERE CODFAM IN (N'00001', N'89130', N'89141', N'89150', N'89157', N'89170', N'89190');

INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'00001', N'FAMILIA PRINCIPAL', N'');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89130', N'Impresoras Láser', N'Impresora');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89141', N'Monitores TFT 15"', N'Monitor');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89150', N'Ordenadores Barebone', N'Ordenador');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89157', N'Ordenadores AIO', N'Ordenador AIO');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89170', N'Portátiles C2D', N'Portátil');
INSERT INTO dbo.familia (CODFAM, DES, DESADI) VALUES (N'89190', N'Tablets', N'Tablet');
