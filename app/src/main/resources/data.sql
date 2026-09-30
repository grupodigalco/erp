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

INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('15010', 'A Coruña',  'A Coruña',  'España', 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('28013', 'Madrid',     'Madrid',    'España', 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('00100', 'Roma',       'Roma',      'Italia', 'IT');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('4000-001', 'Porto',    'Porto',     'Portugal','PT');

-- forpag — payment-method codes for the LocatePaymentMethodUseCase lookup.
-- Both tilde and no-tilde variants seeded because the lookup is
-- case-insensitive yet accent-sensitive on H2/MSSQLServer.
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('00', FALSE, 'Recibo 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('01', FALSE, 'Recibo 30 dias');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('02', FALSE, 'Contado');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('03', FALSE, 'Recibo 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('04', FALSE, 'Recibo 60 dias');
