-- Canonical seed of the Wingest `proveedo` table: the real provider 3366
-- (CHG-Meridian AG) with its master data — the payment method XI and the
-- population DE-64521 / GROB-GERAU / Hessen / ALEMANIA.
--
-- The script runs on its own JDBC connection, OUTSIDE the test transaction, so
-- its rows are not rolled back between test methods: every INSERT is preceded
-- by a DELETE scoped to the rows of this script.
--
-- Each statement is guarded with OBJECT_ID because every module has its own
-- database inside the shared SQL Server container (ADR-020) and each database
-- only holds the tables of the entities the module scans: the `purchase`
-- database has `proveedo` and `forpag` but no `poblacio`.
--
-- The script is split on ';' and stripped of whole-line '--' comments by the
-- mini splitter of MssqlSeedScripts, so no statement may contain a ';' and no
-- line inside a literal may start with '--'.
IF OBJECT_ID('dbo.forpag', 'U') IS NOT NULL IF NOT EXISTS (SELECT 1 FROM dbo.forpag WHERE FORPAG = N'XI') INSERT INTO dbo.forpag (FORPAG, RECIMP, DES) VALUES (N'XI', 0, N'Transferencia Internac. UE');
IF OBJECT_ID('dbo.poblacio', 'U') IS NOT NULL DELETE FROM dbo.poblacio WHERE CODPOS = N'DE-64521';
IF OBJECT_ID('dbo.poblacio', 'U') IS NOT NULL INSERT INTO dbo.poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES (N'DE-64521', N'GROB-GERAU', N'Hessen', N'ALEMANIA', N'DE');
IF OBJECT_ID('dbo.poblacio', 'U') IS NOT NULL DELETE FROM dbo.poblacio WHERE CODPOS = N'540252';
IF OBJECT_ID('dbo.poblacio', 'U') IS NOT NULL INSERT INTO dbo.poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES (N'540252', N'TARGU MURES', N'Mures', N'RUMANÍA', N'RO');
IF OBJECT_ID('dbo.proveedo', 'U') IS NOT NULL DELETE FROM dbo.proveedo WHERE CODPRO = 3366;
IF OBJECT_ID('dbo.proveedo', 'U') IS NOT NULL INSERT INTO dbo.proveedo
(CODPRO, NOM, CIF, TIPODNI, TIPIVACL2, TIPIVA, REGIVA, TANIRPF, TANGASFIN, IRPFBASTOT, GFINBASTOT, CODTER,
 TIPPOR, TANDESPRO, TANDESCOM, CODPUN, ESTISO, ENVPED, TRANS, ACTCOM, PUNVER, ACREEDOR,
 FORPAG, DIAPAG1, DIAPAG2, PRIPAG, ENTPAG, NUMPAG, CODDIV,
 TEL1, TEL2, EMAIL, PERCON,
 CALL1, CALL2, CODPOS, USUPROP,
 OBS, AVISO, PAGWEB, CODIDI, CUECON, CUECONSER, ACC, CODEAN, CONDENTR, HORARIOENT, DESOPE,
 BLOQUEAR, NOCONTAB, OBSOLETO, DUAREL, IPNR, SCRAP, PRORRATA, MINCOMPRA, CODPROFIS, TS, COMTS)
VALUES(3366, N'CHG-Meridian AG', N'DE146349520', 1, 2, N'M', N'', 0, 0, 1, 1, N'',
 N'Portes Pagados', 0, 0, 0, N'0', 0, 0, 0, 0, 0,
 N'XI', 0, 0, 0, 0, 0, N'   ',
 N'497515030', N'', N'christian.samorey@chg-meridian.com', N'Christian Samorey',
 N'Technologie- und Servicezentrum - Wasserweg 2', N'GROB-GERAU', 'DE-64521', N'CHG-Meridian AG
Technologie- und Servicezentrum - Wasserweg 2
DE-64521 GROB-GERAU
Hessen (ALEMANIA)',
 N'', N'', N'', N'', N'', N'', N'', N'', N'', N'', N'',
 0, 0, 0, 0, 0, 0, 0, 0, 0, GETDATE(), GETDATE());
