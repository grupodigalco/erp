-- Canonical seed of the Wingest `articulo` table (COPEUR02.dbo.articulo).
--
-- The rows below are the real articles of the external ERP: the two canonical
-- ones already used by the sales-note and product integration tests
-- (000100440 and HP00124) plus the twelve articles of the real catalogue the
-- bridge sells (the base equipment HP00156, the workshop extension AMP00014,
-- the warranty extension AMP00025 and the rest of the catalogue). The
-- sales-note integration tests persist a hierarchical delivery note whose
-- lines point to these codes, so they must really exist in the database.
--
-- The values are the real ones, but normalised: no database qualifier on
-- purpose (the integration tests run against the dedicated per-module
-- database of the Testcontainers container - erp_bridge_it_sales - ADR-019 /
-- ADR-020, so `dbo.articulo` resolves inside the module database) and no
-- fixed-width padding (the Wingest dump is char(N); SQL Server ignores the
-- trailing spaces while H2 keeps them, so a padded row would store a
-- different code on each engine). The padded EANCONTEN of AMP00025 (thirteen
-- blanks) becomes the empty string.
--
-- The boolean columns (OBSOLETO, SER, MATPRIM) are written as 0/1, the only
-- form SQL Server accepts for a BIT column.
--
-- The DELETE comes first because the seed script runs on its own JDBC
-- connection, OUTSIDE the test transaction: its rows are not rolled back
-- between test methods, so a plain INSERT would fail with a duplicate key on
-- the second test. The DELETE is scoped to the codes seeded by this script
-- only, so it never touches rows written by other tests.
--
-- The script is split on ';' and stripped of whole-line '--' comments by the
-- mini splitter of MssqlSeedScripts, so no literal may contain a ';' and no
-- line inside a literal may start with '--'.

DELETE FROM dbo.articulo WHERE CODART IN (N'000100440', N'HP00124', N'AMP00014', N'AMP00025', N'CABVGA18M', N'CLB-COR', N'DELL01665', N'HP00156', N'HP01624', N'HP01702', N'HP03024', N'RATUSB', N'TECUSB', N'VAL00011');

INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'000100440', N'Comodin', N'', N'', 1, 0, N'85234910', 1, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'HP00124', N'Ordenador HP 8300 Elite USDT Reacondicionado', N'Ordenador HP 8300 Elite USDT Reacondicionado', N'Equipo reacondicionado - garantia 12 meses', 365, 0, N'84713000', 0, 1, N'89150', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'AMP00014', N'Cambio a Disco SSD 480 Gb. Reacondicionado', N'', N'SSD480SATA25', 365, 0, N'84717050', 0, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'AMP00025', N'Extensión Garantía a 2 años', N'', N'', 365, 0, N'', 1, 1, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'CABVGA18M', N'Cable VGA 1,8 mts Reacondicionado', N'', N'', 365, 1, N'85444290', 1, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'CLB-COR', N'Cable Alimentación CLB-COR Reacondicionado', N'', N'', 365, 1, N'85444290', 1, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'DELL01665', N'Monitor IPS 24" DELL P2422H Reacondicionado',
N'* Pantalla:
  IPS 24 '''' FullHD 16:9  · Resolución 1920x1200
- Puertos de vídeo:
  VGA
  HDMI
  Display Port',
N'H15 L 27/3/26', 730, 1, N'85285210', 1, 0, N'89141', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'HP00156', N'Ordenador HP 8000 Elite USDT Reacondicionado',
N'* Procesador:
  Intel Core 2 Duo E8500 3.16 GHz.
- Formato:
  USDT',
N'H15 19.12.23 Agus', 365, 1, N'84713000', 1, 0, N'89150', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'HP01624', N'Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado',
N'* Procesador:
  Intel Core i5 7200U 2.5 GHz.
- Memoria RAM:
  8 Gb. SO-DDR4 RAM',
N'H15 L 15/6/26', 365, 1, N'84713000', 1, 0, N'89170', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'HP01702', N'Impr. HP LaserJet P2035 Reacondicionado',
N'* General impresora:
  Resolución 600x600ppp',
N'H15 - 10.3.22', 7, 1, N'84433210', 1, 0, N'89130', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'HP03024', N'Tablet HP Elite X2 G4 Reacondicionado',
N'* Procesador:
  Intel Core i5 8365U 1.6 GHz.',
N'H15-R 23/05/25', 730, 1, N'84713000', 1, 0, N'89190', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'RATUSB', N'Ratón USB Reacondicionado', N'', N'', 365, 1, N'84716070', 1, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'TECUSB', N'Teclado USB Reacondicionado', N'Teclado USB', N'', 365, 1, N'84716060', 1, 0, N'00001', N'N');
INSERT INTO dbo.articulo (CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART) VALUES (N'VAL00011', N'Valorización de equipos', N'', N'', 0, 0, N'84733080', 0, 1, N'00001', N'N');
