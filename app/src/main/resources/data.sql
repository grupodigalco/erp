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
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-15008',  N'CORUÑA, A',            N'CORUÑA, A',               N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-38400',  N'PUERTO DE LA CRUZ',    N'SANTA CRUZ DE TENERIFE',  N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('E-41567',  N'CEÑUELAS, LAS',        N'SEVILLA',                 N'ESPAÑA',                 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('LA00000',  N'SISATTANAK',           N'DIST. VIENTIANE',         N'LAOS',                   'LA');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('M15 8HF',  N'MILTON KEYNES',        N'Buckinghamshire',         N'REINO UNIDO',            'GB');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('SL1 5AN',  N'SLOUGH',               N'Berkshire',               N'Reino Unido',            'GB');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('TA21 9PZ', N'WELLINGTON',           N'Somerset',                N'REINO UNIDO',            'GB');
-- forpag — payment-method codes for the LocatePaymentMethodUseCase lookup.
-- Both tilde and no-tilde variants seeded because the lookup is
-- case-insensitive yet accent-sensitive on H2/MSSQLServer.
--
-- Single-char codes (E, G) are stored without the trailing space that
-- appears in the source fixed-width dump — FORPAG is varchar(2) and the
-- lookup does not trim, so a padded code would never match.
--
-- RECIMP defaults to 0: Wingest only sets it 1 for a handful of
-- legacy receipt-style methods and the production data does not assert
-- which of these do print. Flip the relevant rows when the business rule
-- is clear. (SQL Server BIT uses 0/1, NOT TRUE/FALSE — H2 accepted FALSE
-- via legacy parser but MSSQL rejects it.)
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CC', 1, N'Criterio de Caja                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CF', 0, N'Confirming                              ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CO', 0, N'Contado Contra Entrega                  ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'CR', 0, N'Contrareembolso                         ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'E ', 0, N'NO USAR - Contado - NO USAR             ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G ', 1, N'NO USAR - Recibo a día 30               ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G0', 1, N'Recibo a la Vista                       ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G1', 1, N'Recibo a 120 días                       ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G2', 1, N'Recibo a 15 días                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G3', 1, N'Recibo a 30 días                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G4', 1, N'Recibo a 45 días                                                                                    ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G6', 1, N'Recibo a 60 días                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'G9', 1, N'Recibo a 90 días                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'LE', 1, N'Letra                                   ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P1', 0, N'Pagaré a 180 días                       ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'P2', 0, N'Pagaré a 120 días                       ');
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
VALUES(N'PA', 0, N'NO USAR - Pagaré                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'PP', 0, N'PayPal Europa');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'RB', 1, N'NO USAR - Recibo Domiciliado            ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'RC', 0, N'NO USAR - Contrareembolso               ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'T0', 0, N'Talón Contra Entrega                    ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'T3', 0, N'Talón a 30 días                         ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TC', 1, N'Tarjeta de Crédito - NO USAR                                                                        ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TF', 0, N'Transferencia - NO USAR                                                                             ');
INSERT INTO forpag
(FORPAG, RECIMP, DES)
VALUES(N'TS', 1, N'Transferencia Segura - NO USAR                                                                      ');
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
VALUES(N'X0', 0, N'Transferencia Previa                    ');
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
VALUES(N'X6', 0, N'Transferencia a 60 días                 ');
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
