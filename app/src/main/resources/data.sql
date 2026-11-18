-- Minimal seed for the postal-code lookup in the `test` profile. Lets the
-- `LocatePostalCodeUseCase` resolve the (country, postal-code) pairs the
-- smoke tests use against the in-memory H2 (MODE=MSSQLServer) stand-in for
-- the real Wingest `poblacio` table.
--
-- Loaded only when `spring.sql.init.mode=always` (set in
-- app/src/main/resources/application-test.yml); production profiles don't
-- have this property so the seed is not applied.
--
-- Column names match the JPA `@Table(name="poblacio")` / `@Column(name=...)`
-- mapping in PostalCodesEntity; H2 in MODE=MSSQLServer folds unquoted
-- identifiers to upper-case so the casing here matches.

-- TABLA DIVISA
IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'   ')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'   ', N'Euro                          ', '2002-04-22 00:00:00.000', 1.00000000, '2001-12-24 12:17:34.000', 2, 2, 978, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'000')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'000', N'Peseta                        ', '2002-02-14 00:00:00.000', 0.00601010, '2001-12-24 12:17:34.000', 0, 0, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'001')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'001', N'Franco Francés                ', '2002-02-14 00:00:00.000', 0.15241660, '2001-12-24 12:17:34.000', 0, 0, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'002')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'002', N'Dolar USA                     ', '2022-09-22 00:00:00.000', 1.04042559, '2001-12-24 12:17:34.000', 2, 2, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'003')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'003', N'Libra Esterlina                ', '2021-12-17 00:00:00.000', 1.20153281, '2001-12-24 12:17:34.000', 2, 2, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'004')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'004', N'Euro - NO USAR                 ', '2002-01-28 00:00:00.000', 1.00000000, '2001-12-24 12:17:34.000', 2, 2, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'005')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'005', N'Rupia India                    ', '2009-05-11 00:00:00.000', 0.04333333, '1900-01-01 00:00:00.000', 2, 3, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'EUR')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'EUR', N'Euro - NO USAR                 ', '2002-01-28 00:00:00.000', 166.38600000, '1900-01-01 00:00:00.000', 2, 2, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'FRS')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'FRS', N'Franco Suizo                   ', '2004-03-17 00:00:00.000', 0.63794000, '1900-01-01 00:00:00.000', 0, 0, 0, N'   ');

IF NOT EXISTS (SELECT 1 FROM divisa WHERE CODDIV = N'PTS')
INSERT INTO divisa (CODDIV, DES, FECACT, ULTVAL, TS, REDCAB, REDLIN, CODDIVCONC, CODISO3)
VALUES(N'PTS', N'                              ', '1900-01-01 00:00:00.000', 0.00601012, '2001-12-24 12:17:34.000', 2, 2, 230, N'   ');

-- TABLA SERFAC
IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 26 AND CODSER = 1)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 26, 1, N'PRINCIPAL                                         ', 8608, 2204, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 26 AND CODSER = 2)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 26, 2, N'RECTIFICATIVAS                                     ', 436, 147, 0, 0, 0, 1, 0, N'          ', N'          ', 0, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 26 AND CODSER = 3)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 26, 3, N'INVERSIÓN DE SUJETO PASIVO                         ', 1268, 39, 0, 0, 0, 0, 0, N'          ', N'          ', 1, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 26 AND CODSER = 4)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 26, 4, N'AUTOFACTURA POR COMPRA INTRACOMUNITARIA            ', 422, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 0, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 26 AND CODSER = 5)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 26, 5, N'AUTOFACTURA POR COMPRA EN INVERSIÓN SUJETO PASIVO  ', 39, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 0, 0);

-- TABLA SERFAC (EJERCICIO 27)
IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 27 AND CODSER = 1)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 27, 1, N'PRINCIPAL                                         ', 0, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 27 AND CODSER = 2)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 27, 2, N'RECTIFICATIVAS                                     ', 0, 0, 0, 0, 0, 1, 0, N'          ', N'          ', 0, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 27 AND CODSER = 3)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 27, 3, N'INVERSIÓN DE SUJETO PASIVO                         ', 0, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 1, 1, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 27 AND CODSER = 4)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 27, 4, N'AUTOFACTURA POR COMPRA INTRACOMUNITARIA            ', 0, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 0, 0);

IF NOT EXISTS (SELECT 1 FROM serfac WHERE CAN = N'B ' AND EJE = 27 AND CODSER = 5)
INSERT INTO serfac (CAN, EJE, CODSER, DES, NUMFAC, NUMFACPRO, nocont, facter, demfac, esrectific, ivaincv, prefijo, sufijo, essujpas, validarfac, essimpli)
VALUES(N'B ', 27, 5, N'AUTOFACTURA POR COMPRA EN INVERSIÓN SUJETO PASIVO  ', 0, 0, 0, 0, 0, 0, 0, N'          ', N'          ', 0, 0, 0);

INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('15010', N'A Coruña',  N'A Coruña',  N'España', 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('28013', N'Madrid',     N'Madrid',    N'España', 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('00100', N'Roma',       N'Roma',      N'Italia',  'IT');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('4000-001', N'Porto',    N'Porto',     N'Portugal','PT');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('--',       N'MUNICIPIO DO CACUACO', N'Luanda',                  N'ANGOLA',                 'AO');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('00001',    N'SHARJAH',              N'SHARJAH',                 N'EMIRATOS ÁRABES UNIDOS', 'AE');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('06210',    N'MANDELIEU',            N'Mandalieu',               N'FRANCIA',                'FR');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('07340',    N'ALARO',                N'Baleares',                N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('1083',     N'BRUSELAS',             N'',                       N'BÉLGICA',                'BE');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('1215',     N'GENEVE',               N'Geneve',                  N'SUIZA',                  'CH');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('15690',    N'MORAS (ARTEIXO)',      N'A Coruña',                N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('1750-012', N'LISBOA',               N'Lisboa',                  N'PORTUGAL',               'PT');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('27880',    N'BURELA',               N'Lugo',                    N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('28025',    N'MADRID',               N'Madrid',                  N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('28046',    N'MADRID',               N'Madrid',                  N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('39120',    N'LIENCRES',             N'Cantabria',               N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('41560',    N'ESTEPA',               N'Sevilla',                 N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('617 00',   N'BRNO',                 N'BRNO',                    N'REPÚBLICA CHECA',        'CZ');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('69100',    N'VILLEURBANNE',         N'Villeurbanne',            N'FRANCIA',                'FR');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('CR-10000', N'ZAGREB',               N'Zabreb',                  N'COSTA RICA',             'CR');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('DB-EAU',   N'DUBAI',                N'Emirato de Dubai',        N'EMIRATOS ÁRABES UNIDOS', 'AE');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('DE-64521', N'GROB-GERAU', N'Hessen', N'ALEMANIA', 'DE');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-15008',  N'CORUÑA, A',            N'CORUÑA, A',               N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-38400',  N'PUERTO DE LA CRUZ',    N'SANTA CRUZ DE TENERIFE',  N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-41567',  N'CEÑUELAS, LAS',        N'SEVILLA',                 N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('LA00000',  N'SISATTANAK',           N'DIST. VIENTIANE',         N'LAOS',                   'LA');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('M15 8HF',  N'MILTON KEYNES',        N'Buckinghamshire',         N'REINO UNIDO',            'GB');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('SL1 5AN',  N'SLOUGH',               N'Berkshire',               N'Reino Unido',            'GB');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('TA21 9PZ', N'WELLINGTON',           N'Somerset',                N'REINO UNIDO',            'GB');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('540252',   N'TARGU MURES',          N'Mures',                   N'RUMANÍA', 'RO');
-- forpag — payment-method codes for the LocatePaymentMethodUseCase lookup.
-- The code XI ("Transferencia Internac. UE") below is the payment method of the
-- provider 3366 seeded further down: it is registered here, so do not add it
-- twice.
-- Both tilde and no-tilde variants seeded because the lookup is
-- case-insensitive yet accent-sensitive on H2/MSSQLServer.
--
-- Neither the codes nor the descriptions carry the padding of the source
-- fixed-width dump: the lookup compares the trimmed values on both sides,
-- so a padded value would never match on an engine that keeps the padding
-- (H2), while SQL Server ignores it. The single-char codes (E, G) are
-- therefore stored without their trailing space too.
--
-- RECIMP defaults to 0: Wingest only sets it 1 for a handful of
-- legacy receipt-style methods and the production data does not assert
-- which of these do print. Flip the relevant rows when the business rule
-- is clear. (SQL Server BIT uses 0/1, NOT TRUE/FALSE — H2 accepted FALSE
-- via legacy parser but MSSQL rejects it.)
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CC', 1, N'Criterio de Caja');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CF', 0, N'Confirming');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CO', 0, N'Contado Contra Entrega');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CR', 0, N'Contrareembolso');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'E', 0, N'NO USAR - Contado - NO USAR');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G', 1, N'NO USAR - Recibo a día 30');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G0', 1, N'Recibo a la Vista');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G1', 1, N'Recibo a 120 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G2', 1, N'Recibo a 15 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G3', 1, N'Recibo a 30 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G4', 1, N'Recibo a 45 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G6', 1, N'Recibo a 60 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G9', 1, N'Recibo a 90 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'LE', 1, N'Letra');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P1', 0, N'Pagaré a 180 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P2', 0, N'Pagaré a 120 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P3', 0, N'Pagaré a 30 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P6', 0, N'Pagaré a 60 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P9', 0, N'Pagaré a 90 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'PA', 0, N'NO USAR - Pagaré');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'PP', 0, N'PayPal Europa');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'RB', 1, N'NO USAR - Recibo Domiciliado');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'RC', 0, N'NO USAR - Contrareembolso');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'T0', 0, N'Talón Contra Entrega');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'T3', 0, N'Talón a 30 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TC', 1, N'Tarjeta de Crédito - NO USAR');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TF', 0, N'Transferencia - NO USAR');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TS', 1, N'Transferencia Segura - NO USAR');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'VA', 0, N'Tarjeta Nacional');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'VB', 0, N'Tarjeta Nacional Tienda');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'VE', 0, N'Tarjeta Europea');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'VI', 0, N'Tarjeta No Europea');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'X0', 0, N'Transferencia Previa');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'X1', 0, N'Transferencia Contra Entrega');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'X2', 0, N'Transferencia 15 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'X3', 0, N'Transferencia 30 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'X6', 0, N'Transferencia a 60 días');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'XA', 0, N'Transferencia Internac. No EU');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'XB', 0, N'Transferencia Internac. No EU Contra Entrega');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'XC', 0, N'Transferencia Internac. UE Contra Entrega');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'XI', 0, N'Transferencia Internac. UE');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'ZF', 0, N'Factoring UE');

-- familia — product family codes for the CategoryCodeResolver lookup.
-- The same rows live in the canonical test seed
-- (test-support/src/main/resources/seed/wingest-familia.sql); the set is
-- small and fixed, and the duplication is deliberate: there is no common
-- classpath between app/ (production runtime) and test-support/ (test
-- fixtures only).
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'00001', N'FAMILIA PRINCIPAL', N'');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89130', N'Impresoras Láser', N'Impresora');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89141', N'Monitores TFT 15"', N'Monitor');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89150', N'Ordenadores Barebone', N'Ordenador');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89157', N'Ordenadores AIO', N'Ordenador AIO');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89170', N'Portátiles C2D', N'Portátil');
INSERT INTO familia (CODFAM, DES, DESADI) VALUES (N'89190', N'Tablets', N'Tablet');


-- clientes — the canonical test customer of the bridge: a real Wingest record
-- (205 / 32659953E / GRUPO DIGALCO).
--
-- No database qualifier: the seed runs against any DataSource (the local H2 in
-- MODE=MSSQLServer and the SQL Server of the Testcontainers suite). The column
-- list is exactly the 59 columns mapped by CustomerEntity.
--
-- The values are the real ones, but trimmed: the Wingest dump is fixed width
-- (char) and its padding is not portable — SQL Server ignores the trailing
-- spaces while H2 keeps them, so the same row would store a different NIF
-- and phone on each engine. Empty padded columns become empty strings and the
-- Wingest sentinels keep their padding (CODDIV is the EUR sentinel, three
-- spaces).
--
-- Referential integrity: FORPAG 'G0' is already registered in the forpag
-- catalogue seeded above ("Recibo a la Vista"), so the row references an
-- existing master. SERFAC 1 needs no master row: the bridge has no billing
-- series table (BillingSeries is a domain enum).
INSERT INTO clientes
(codcli, cal1, cal2, codpais, codpos, estado, pais, pob, usuprop, codrep, conrie, riecon, tipcli, tipfac, tippor, email, percon, tel1, cif, codter, esvies, nom, nomcom, regiva, tanirpf, tipivacl2, tipivacli, tipodni, bloquear, calban, codban, codidi, codposban, compte, comts, diascob, dudoso, fecalt, iban, libre1, mandatofecfir, mandatonum, nomban, numpolcre, obs, obsint, serfac, swift, tarcli, ts, coddiv, diapag1, diapag2, entpag, forpag, nopagfin1, nopagini1, numpag, pripag)
VALUES(205, N'PZ ALCALDE JOSÉ NAYA, 7 - 4º E', N'ARTEIXO', 0, N'15690', N'', N'', N'', N'MARTÍNEZ LÓPEZ, TOMÁS
PZ ALCALDE JOSÉ NAYA, 7 - 4º E(ARTEIXO)
15690 PONTE DO BA
CORUÑA, A(ESPAÑA)', 102, 0, 0.000000, N'DIS', N'DI', N'Portes Pagados', N'tomycedeira@gmail.com;tomycar2009@gmail.com', N'MARTÍNEZ, TOMY', N'604038234', N'32659953E', N'', 0, N'MARTÍNEZ LÓPEZ, TOMÁS', N'GRUPO DIGALCO', N'R1', 0.00, 1, N'M', 1, 0, N'', N'0030177246', N'001', N'', N'0007488271', '2026-11-02 11:55:49.997', 0, 0, '1900-01-01 00:00:00.000', N'ES7400301772460007488271', N'', '2018-01-15 00:00:00.000', N'205', N'', N'205', N'Nota', N'{"country":"ESPAÑA","address":"PZ ALCALDE JOSÉ NAYA, 7 - 4º E","iso":"ES","city":"PONTE DO BA","phone":"604038234","postcode":"15690","company":"MARTÍNEZ LÓPEZ, TOMÁS","nif":"32659953E","fullname":"MARTÍNEZ, TOMY","state":"CORUÑA, A","email":"tomycedeira@gmail.com;tomycar2009@gmail.com"}', 1, N'ESPCESMMXXX', 1, '2026-11-02 11:55:49.997', N'   ', 0, 0, 1, N'G0', N'     ', N'     ', 1, 0);

-- proveedo — the canonical provider of the bridge: the real Wingest record
-- 3366 (CHG-Meridian AG, GROB-GERAU / Hessen, Germany).
--
-- No database qualifier: the seed runs against any DataSource (the local H2 in
-- MODE=MSSQLServer and the SQL Server of the Testcontainers suite). The column
-- list is exactly the 59 columns mapped by ProviderEntity and its six
-- embeddables, and every one of them is NOT NULL in the mapping.
--
-- Referential integrity: the payment method FORPAG 'XI' is already registered
-- in the forpag catalogue seeded above ("Transferencia Internac. UE"), and the
-- population DE-64521 / GROB-GERAU is seeded in the poblacio block above.
--
-- The physical values follow the conventions of the bridge itself:
-- - CIF carries the country prefix for a non-Spanish provider
--   (ProviderCifColumnTranslator): DE + 146349520.
-- - TIPIVACL2 = 2 (EU residence), TIPIVA = 'M' (the default VAT type of a
--   provider without a VAT regime) and REGIVA = '' (the absent regime).
-- - ESTISO = '0' (IsoStatus.NONE) and ACREEDOR = 0 (PROVIDER).
-- - TIPPOR = 'Portes Pagados' (the label the write path applies when the
--   shipping service is absent) and CALL2 = 'GROB-GERAU' (the city the write
--   path projects into CALL2, matching poblacio.pob of DE-64521).
-- - IRPFBASTOT = GFINBASTOT = 1 (the project rule the bridge always writes).
-- - CODDIV = '   ' (the EUR sentinel of Wingest).
-- - USUPROP follows the format of ProviderUsupropFormatter.
-- - TS / COMTS are the audit timestamps.
INSERT INTO proveedo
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
 0, 0, 0, 0, 0, 0, 0, 0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- articulo — the canonical articles of the bridge: the two real Wingest
-- records used by the sales-note and product integration tests.
--
-- No database qualifier and no fixed-width padding: the seed runs against
-- the local H2 (MODE=MSSQLServer) and against the SQL Server of the
-- Testcontainers suite, and a padded char(N) value would store a different
-- code on each engine.
--
-- The boolean columns (OBSOLETO, SER, MATPRIM) are written as 0/1: that is
-- the only form SQL Server accepts for a BIT column and H2 accepts it too.
--
-- Referential integrity: CODFAM '00001' and '89150' are already registered
-- in the familia catalogue seeded above.
--
-- COMENTAR / COMENTAR2 of HP00124 hold RECONSTRUCTED texts: the literal
-- lines of the original Wingest dump were not supplied with the request.
-- Replace them with the dump values when they are available.
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'000100440', N'Comodin', N'', N'', 1, 0, N'85234910', 1, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'HP00124', N'Ordenador HP 8300 Elite USDT Reacondicionado',
       N'Ordenador HP 8300 Elite USDT Reacondicionado',
       N'Equipo reacondicionado - garantia 12 meses',
       365, 0, N'84713000', 0, 1, N'89150', N'N');

-- articulo (real catalogue) — the twelve real Wingest articles the bridge
-- sells: the base equipment, the workshop extension (disk change) and the
-- warranty extension of a delivery note, plus the other articles of the
-- same catalogue.
--
-- Normalised exactly like the two rows above: no database qualifier (the
-- seed runs against the local H2 in MODE=MSSQLServer, where the COPEUR02
-- catalogue does not exist) and no fixed-width padding (the Wingest dump is
-- char(N); SQL Server ignores the trailing spaces while H2 keeps them, so a
-- padded row would store a different code on each engine). The padded
-- EANCONTEN of AMP00025 (thirteen blanks) becomes the empty string.
--
-- The boolean columns (OBSOLETO, SER, MATPRIM) are written as 0/1, the only
-- form SQL Server accepts for a BIT column.
--
-- Referential integrity: every CODFAM below is already registered in the
-- familia catalogue seeded above.
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'AMP00014', N'Cambio a Disco SSD 480 Gb. Reacondicionado', N'', N'SSD480SATA25', 365, 0, N'84717050', 0, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'AMP00025', N'Extensión Garantía a 2 años', N'', N'', 365, 0, N'', 1, 1, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'CABVGA18M', N'Cable VGA 1,8 mts Reacondicionado', N'', N'', 365, 1, N'85444290', 1, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'CLB-COR', N'Cable Alimentación CLB-COR Reacondicionado', N'', N'', 365, 1, N'85444290', 1, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'DELL01665', N'Monitor IPS 24" DELL P2422H Reacondicionado',
       N'* Pantalla:
  IPS 24 '''' FullHD 16:9  · Resolución 1920x1200
- Puertos de vídeo:
  VGA
  HDMI
  Display Port',
       N'H15 L 27/3/26', 730, 1, N'85285210', 1, 0, N'89141', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'HP00156', N'Ordenador HP 8000 Elite USDT Reacondicionado',
       N'* Procesador:
  Intel Core 2 Duo E8500 3.16 GHz.
- Formato:
  USDT',
       N'H15 19.12.23 Agus', 365, 1, N'84713000', 1, 0, N'89150', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'HP01624', N'Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado',
       N'* Procesador:
  Intel Core i5 7200U 2.5 GHz.
- Memoria RAM:
  8 Gb. SO-DDR4 RAM',
       N'H15 L 15/6/26', 365, 1, N'84713000', 1, 0, N'89170', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'HP01702', N'Impr. HP LaserJet P2035 Reacondicionado',
       N'* General impresora:
  Resolución 600x600ppp',
       N'H15 - 10.3.22', 7, 1, N'84433210', 1, 0, N'89130', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'HP03024', N'Tablet HP Elite X2 G4 Reacondicionado',
       N'* Procesador:
  Intel Core i5 8365U 1.6 GHz.',
       N'H15-R 23/05/25', 730, 1, N'84713000', 1, 0, N'89190', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'RATUSB', N'Ratón USB Reacondicionado', N'', N'', 365, 1, N'84716070', 1, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'TECUSB', N'Teclado USB Reacondicionado', N'Teclado USB', N'', 365, 1, N'84716060', 1, 0, N'00001', N'N');
INSERT INTO articulo
(CODART, DES, COMENTAR, COMENTAR2, DIASGAR, OBSOLETO, EANCONTEN, SER, MATPRIM, CODFAM, TIPIVAART)
VALUES(N'VAL00011', N'Valorización de equipos', N'', N'', 0, 0, N'84733080', 0, 1, N'00001', N'N');

