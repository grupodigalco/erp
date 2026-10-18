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
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('28013', 'Madrid',     'Madrid',    N'España', 'ES');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('00100', 'Roma',       'Roma',      'Italia',  'IT');
INSERT INTO poblacio (CODPOS, POB, PROV, PAIS, CODPAIS) VALUES ('4000-001', 'Porto',    'Porto',     'Portugal','PT');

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
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('00', 0, N'Recibo 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('01', 0, 'Recibo 30 dias');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('02', 0, 'Contado');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('03', 0, N'Recibo 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('04', 0, 'Recibo 60 dias');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CC', 0, 'Criterio de Caja');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CF', 0, 'Confirming');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CO', 0, 'Contado Contra Entrega');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('CR', 0, 'Contrareembolso');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('E',  0, N'NO USAR - Contado - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G',  0, N'NO USAR - Recibo a día 30');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G0', 0, 'Recibo a la Vista');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G1', 0, N'Recibo a 120 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G2', 0, N'Recibo a 15 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G3', 0, N'Recibo a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G4', 0, N'Recibo a 45 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G6', 0, N'Recibo a 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('G9', 0, N'Recibo a 90 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('LE', 0, 'Letra');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P1', 0, N'Pagaré a 180 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P2', 0, N'Pagaré a 120 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P3', 0, N'Pagaré a 30 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P6', 0, N'Pagaré a 60 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('P9', 0, N'Pagaré a 90 días Fecha Factura');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('PA', 0, N'NO USAR - Pagaré');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('PP', 0, 'PayPal Europe');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('RB', 0, 'NO USAR - Recibo Domiciliado');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('RC', 0, 'NO USAR - Contrareembolso');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('T0', 0, N'Talón Contra Entrega');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('T3', 0, N'Talón a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TC', 0, N'Tarjeta de Crédito - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TF', 0, 'Transferencia - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('TS', 0, 'Transferencia Segura - NO USAR');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VA', 0, 'Visa Nacional Web');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VB', 0, 'Visa Nacional Tienda');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VE', 0, 'Visa Europea');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('VI', 0, 'Visa No Europea');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X0', 0, 'Transferencia Previa');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X1', 0, N'Transferencia Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X2', 0, 'Transferencia a 15 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X3', 0, N'Transferencia a 30 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('X6', 0, N'Transferencia a 60 días');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XA', 0, 'Trans. Internac. No UE');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XB', 0, N'Trans. Internac. No UE Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XC', 0, N'Trans. Internac. UE Contra Recibo de Mercancía');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('XI', 0, 'Trans. Internac. UE');
INSERT INTO forpag (FORPAG, RECIMP, DES) VALUES ('ZF', 0, 'Factoring UE');