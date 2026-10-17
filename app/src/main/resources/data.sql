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
--
-- Single-char codes (E, G) are stored without the trailing space that
-- appears in the source fixed-width dump — FORPAG is varchar(2) and the
-- lookup does not trim, so a padded code would never match.
--
-- RECIMP defaults to FALSE: Wingest only sets it TRUE for a handful of
-- legacy receipt-style methods and the production data does not assert
-- which of these do print. Flip the relevant rows when the business rule
-- is clear.
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('00', FALSE, 'Recibo 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('01', FALSE, 'Recibo 30 dias');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('02', FALSE, 'Contado');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('03', FALSE, 'Recibo 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('04', FALSE, 'Recibo 60 dias');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CC', FALSE, 'Criterio de Caja');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CF', FALSE, 'Confirming');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CO', FALSE, 'Contado Contra Entrega');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CR', FALSE, 'Contrareembolso');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('E',  FALSE, 'NO USAR - Contado - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G',  FALSE, 'NO USAR - Recibo a día 30');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G0', FALSE, 'Recibo a la Vista');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G1', FALSE, 'Recibo a 120 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G2', FALSE, 'Recibo a 15 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G3', FALSE, 'Recibo a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G4', FALSE, 'Recibo a 45 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G6', FALSE, 'Recibo a 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G9', FALSE, 'Recibo a 90 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('LE', FALSE, 'Letra');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P1', FALSE, 'Pagaré a 180 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P2', FALSE, 'Pagaré a 120 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P3', FALSE, 'Pagaré a 30 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P6', FALSE, 'Pagaré a 60 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P9', FALSE, 'Pagaré a 90 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('PA', FALSE, 'NO USAR - Pagaré');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('PP', FALSE, 'PayPal Europe');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('RB', FALSE, 'NO USAR - Recibo Domiciliado');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('RC', FALSE, 'NO USAR - Contrareembolso');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('T0', FALSE, 'Talón Contra Entrega');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('T3', FALSE, 'Talón a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TC', FALSE, 'Tarjeta de Crédito - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TF', FALSE, 'Transferencia - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TS', FALSE, 'Transferencia Segura - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VA', FALSE, 'Visa Nacional Web');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VB', FALSE, 'Visa Nacional Tienda');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VE', FALSE, 'Visa Europea');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VI', FALSE, 'Visa No Europea');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X0', FALSE, 'Transferencia Previa');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X1', FALSE, 'Transferencia Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X2', FALSE, 'Transferencia a 15 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X3', FALSE, 'Transferencia a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X6', FALSE, 'Transferencia a 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XA', FALSE, 'Trans. Internac. No UE');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XB', FALSE, 'Trans. Internac. No UE Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XC', FALSE, 'Trans. Internac. UE Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XI', FALSE, 'Trans. Internac. UE');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('ZF', FALSE, 'Factoring UE');
