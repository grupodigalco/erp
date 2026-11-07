# ERP

## Purpose

ERP is a service that acts as a one-way bridge between the internal ERP (Datom) and the external ERP.

**Datom** is the ERP that manages all operational business information: customers, providers, products, sales and purchase delivery notes, on-account deliveries. It is the source-of-truth system.

**External ERP** is the system in charge of invoicing, receipt generation, and accounting. It does not manage stock or statistics.

Synchronization always flows from Datom to the external ERP. Datom initiates all calls: it sends data to synchronize, requests information (e.g.: invoice listings, PDFs) and queries states. The ERP does not call Datom nor write to Datom; it limits itself to processing Datom's requests and returning responses (data or errors).

In order to invoice in the external ERP, it is necessary to have previously synchronized: customers, providers, and products.

Each delivery note sent from Datom remains in "pending to invoice" state until synchronization is confirmed. The state of the delivery notes (invoiced/not invoiced) is controlled from Datom. Before invoicing, Datom verifies that the delivery notes in both systems match.

**Entities to synchronize:**
- Products: Products
- Sales: Customers, Sales Delivery Notes
- Purchases: Providers, Purchase Delivery Notes
- On-Account Deliveries: Sales On-Account Deliveries, Purchase On-Account Deliveries

**Synchronization Order**

Synchronization must respect a logical order: independent entities (Customers, Providers, Products) are synchronized first, and then dependent entities (Delivery Notes, On-Account Deliveries). If a Delivery Note references a Product or Customer that does not yet exist in the External ERP, synchronization will fail and the error will be detected in the mass validation.

**Auxiliary Tables (Payment Methods, VAT Regimes, Postal Codes)**

Auxiliary tables are not synchronized with the external ERP. They are managed through a technical mapping when saving Customer, Provider, Delivery Note, or other entity in the external ERP. For example, a payment method "30-day Receipt" in Datom will be mapped to the corresponding identifier in the external ERP.

Postal codes are an additional auxiliary table: they are read-only reference data owned by the external ERP and queried by the bridge when materializing the address fields of Customer (RF-4), Provider (RF-5), Sales Delivery Note (RF-7) and Purchase Delivery Note (RF-8). They follow the reference-data projection pattern documented in [ADR-005](../architecture/adr/ADR-005-cross-erp-lookup-adapter-convention.md) — the bridge never creates, modifies or validates business rules on the `poblacio` rows, only projects them. The next cross-module auxiliary lookup (Formas de pago) should reuse the same pattern when a second consumer appears.

**Communication with the External ERP**

ERP communicates with the External ERP via REST API calls with authentication. Datom and ERP are in the same domain, so communication between them does not require additional authentication.

**Synchronization Control**

It is critical to maintain the synchronization state of each document. Before invoicing, Datom verifies that the data matches that of the external ERP. If there are discrepancies (e.g.: different amount), it must be notified before proceeding.

The synchronization state is managed in Datom:
- **"Pending"** / Reason: "Pending to synchronize" → initial state, no synchronization attempt has been made
- **"Pending Validation"** / Reason: validation error detail — synchronization was attempted but failed due to data (e.g.: payment method not found)
- **"Error"** / Reason: technical error detail — serious failure (timeout, External ERP down)
- **"Synchronized"** / Reason: date and time — successful synchronization

Datom never receives events from the external ERP. If the external ERP modifies a document, Datom does not know. For this reason it is essential to verify data matching before invoicing.

## Actors

### Datom

Source-of-truth system. Sole consumer of the ERP service. Initiates all synchronizations and queries. Datom can:

- Synchronize entities (customers, providers, delivery notes, on-account deliveries)
- Query invoices in the external ERP
- Request invoice PDFs
- Manage on-account deliveries

### System

Technical actor representing the automated logic of the ERP service. The System is responsible for:

- Validating that a delivery note is not already invoiced before synchronizing
- Validating that the data to synchronize is consistent
- Detecting and notifying discrepancies between Datom and external ERP
- Managing synchronization control
- Sending notifications of synchronization errors

## Glossary

- **ERP**: Bridge service between Datom and the external ERP
- **Datom**: Source-of-truth system, manages operational information
- **External ERP**: Invoicing, receipts, and accounting system
- **Customer**: Entity to synchronize with the external ERP
- **Provider**: Entity to synchronize with the external ERP
- **Product**: Entity to synchronize with the external ERP
- **Sales Delivery Note**: Sales document to synchronize
- **Purchase Delivery Note**: Purchase document to synchronize
- **Sales On-Account Delivery**: Advance collection from a customer on account of a future sale
- **Purchase On-Account Delivery**: Advance payment to a provider on account of a future purchase
- **Synchronization State**: State indicating whether an entity is synchronized
- **Invoice**: Fiscal document generated in the external ERP

## Doubt Points or Ambiguities

### 1. Synchronization Error Management

**Description:** It has not been defined what happens when synchronization with the External ERP fails due to a technical error (timeout, ERP not responding). Nor has it been defined whether the ERP should automatically retry failed synchronizations.

**Impact:** This decision affects:
- The system's resilience to temporary External ERP outages
- The volume of records in "Error" or "Pending Validation" state
- The load on the External ERP when it recovers after an outage

**Defined error states:**
- "Pending Validation": data error (e.g.: payment method not found)
- "Error": technical error (e.g.: timeout, ERP down)

**Options to consider:**
- Automatic retries with exponential backoff for technical errors
- No automatic retries; Datom decides when to retry (RF-11 Mass Synchronization)
- Hybrid system: automatic retries only for technical errors, not for validation errors

### 2. Invoice Search Criteria

**Description:** It has not been defined which search criteria are allowed when querying invoices (invoice number, date, customer, etc.) nor whether there is pagination or a result limit.

**Impact:** This decision affects:
- The precision of the results returned to the operator
- The service performance when querying large volumes of invoices
- The operator's user experience in Datom

**Options to consider:**
- Search by invoice number (most common criterion)
- Search by date range
- Search by customer/provider
- Combination of criteria
- Pagination with a maximum number of results

### 3. Record Identification Between Systems

**Description:** It has not been defined how each record is identified in both systems to be able to bind them after synchronization.

**Impact:** This decision affects:
- The ability to locate a record in the External ERP after synchronizing it
- The correct updating and deletion of synchronized records
- Duplicate detection

**Options to consider:**
- Use of unique codes per entity (e.g.: Customer uses Code, Delivery Note uses Year+Number)
- Identifier generated by the External ERP after creation, stored in Datom
- Combination of both: Datom internal code + external identifier

### 4. Modification of Invoiced Delivery Notes

**Description:** It has not been defined which fields of an already-invoiced Delivery Note can be modified without needing to synchronize with the External ERP. It is known that changes that do NOT alter the total (e.g.: shipping address, notes, non-invoiceable transport costs to the provider) could be allowed.

**Impact:** This decision affects:
- The pre-synchronization validation logic for delivery notes
- The business rules in Datom to distinguish "cosmetic" changes from changes that affect the invoice
- The operator's experience (being able to fix administrative data without blocking)

**Options to consider:**
- Allow any change if the total does not vary
- Explicit whitelist of modifiable fields after invoicing (e.g.: shipping address, notes, internal transport costs)
- Do not allow any change after invoicing (force corrective invoice)

### 5. Atomicity in Deletion Between Datom and External ERP

**Description:** There is a consistency issue between local deletion in Datom and deletion of the record in the External ERP. If deletion fails in one of the two systems, data becomes inconsistent.

**Impact:** This decision affects:
- Data consistency between Datom and the External ERP
- The complexity of the deletion flow (pre-validation + deletion)
- The ability to recover from partial failures (e.g.: Datom crash between two operations)

**Options to consider:**
- Delete first in the External ERP via ERP, and only delete in Datom if the operation is successful (risk: inconsistency if Datom crashes between the two steps, resolvable with RF-11)
- Soft delete in both systems: mark as deleted, synchronize mark, background cleanup process
- Implement Saga / Outbox pattern for eventual consistency
- Accept temporary inconsistency and resolve it with RF-11 Mass Synchronization

### 6. Synchronization of On-Account Deliveries with Delivery Notes

**Description:** When a delivery note has associated on-account deliveries, both are synchronized in the same operation. This requires defining a processing order and how to handle partial errors (what happens if the on-account delivery is synchronized but the delivery note fails).

**Impact:** This decision affects:
- Datom's orchestration logic when synchronizing delivery notes with associated deliveries
- Handling of partial errors during compound synchronization
- Consistency between delivery note and on-account delivery in the External ERP

**Options to consider:**
- Joint atomic synchronization (both or none)
- Sequential synchronization with separate error handling
- Independent synchronization and subsequent validation

## Requirements

> **Note on the synchronization flow:** The ERP does not write directly to Datom. When a requirement states "update the state in Datom" or similar, the actual flow is: the ERP processes the operation and returns a response with the result (success or error, including reason); Datom receives that response and updates its own local synchronization state. This applies to all synchronization requirements (RF-4 to RF-10), deletion (RF-4c, RF-5c, RF-6c, RF-7c, RF-8c), and reconciliation/punteo (RF-9b, RF-10b).

### RF-1: Search Sales Invoices

**User Story:** As Datom, I want to search sales invoices in the External ERP using search criteria, in order to obtain externally generated invoicing information.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to search sales invoices using search criteria
2. WHEN Datom provides valid criteria, THE ERP SHALL filter the matching invoices
3. THE ERP SHALL return at least the Customer name, Customer code, invoice number, issue date, and total in Euros
4. WHEN there are no matching invoices, THE ERP SHALL return a message indicating there are no results

### RF-2: Search Purchase Invoices

**User Story:** As Datom, I want to search purchase invoices in the External ERP using search criteria, in order to obtain received invoicing information.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to search purchase invoices using search criteria
2. WHEN Datom provides valid criteria, THE ERP SHALL filter the matching invoices
3. THE ERP SHALL return at least the Provider name, Provider code, invoice number, issue date, and total in Euros
4. WHEN there are no matching invoices, THE ERP SHALL return a message indicating there are no results

### RF-3: Request Sales Invoices as PDF

**User Story:** As Datom, I want to request the PDF of one or several sales invoices from the External ERP, so that the operator can view them, print them, or send them by email.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to request the PDF of one or several sales invoices
2. WHEN Datom provides a list of invoice identifiers (Year+Number), THE ERP SHALL obtain the PDF corresponding to each
3. THE ERP SHALL return a single PDF containing all the requested invoices
4. IF any invoice does not exist in the External ERP, THE ERP SHALL notify the error indicating the identifiers not found

### RF-4: Customer Synchronization

**User Story:** As System, I need to synchronize Datom customers with the External ERP, so that they are available in the invoicing system.

#### Acceptance Criteria

1. WHEN Datom saves or updates a Customer, THE ERP SHALL synchronize it with the External ERP
2. THE ERP SHALL search the Customer in the External ERP by its Code; IF it exists, THE ERP SHALL update it; IF it does not exist, THE ERP SHALL create it
3. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the Customer state to "Synchronized" with this information
4. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the Customer state according to this information

### RF-4b: Validate Customer Deletion in External ERP

**User Story:** As System, I need to validate whether a customer can be deleted from the External ERP, before proceeding with the deletion.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to validate whether a Customer can be deleted in the External ERP
2. WHEN Datom requests the validation, THE ERP SHALL check whether the Customer has dependencies (Delivery Notes, Invoices, On-Account Deliveries, etc.) in the External ERP
3. IF the Customer has no dependencies, THE ERP SHALL return a positive response (OK)
4. IF the Customer has dependencies, THE ERP SHALL return an error with the reason
5. The validation of RF-4b is indicative and preliminary; THE ERP SHALL revalidate the state in RF-4c before deleting in order to prevent race conditions

### RF-4c: Delete Customer in External ERP

**User Story:** As System, I need to delete a customer from the External ERP when Datom deletes it, ensuring that it has no dependencies between the preliminary validation and the deletion.

#### Acceptance Criteria

1. WHEN Datom deletes a Customer, THE ERP SHALL revalidate whether it has dependencies in the External ERP before proceeding to delete
2. IF the Customer has dependencies, THE ERP SHALL return an error with the reason; Datom SHALL NOT delete the Customer locally
3. IF the Customer has no dependencies, THE ERP SHALL delete it from the External ERP
4. IF deletion fails for another reason, THE ERP SHALL return a response with the error reason; Datom SHALL NOT delete the Customer locally

### RF-5: Provider Synchronization

**User Story:** As System, I need to synchronize Datom providers with the External ERP, so that they are available in the invoicing system.

#### Acceptance Criteria

1. WHEN Datom saves or updates a Provider, THE ERP SHALL synchronize it with the External ERP
2. THE ERP SHALL search the Provider in the External ERP by its Code; IF it exists, THE ERP SHALL update it; IF it does not exist, THE ERP SHALL create it
3. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the Provider state to "Synchronized" with this information
4. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the Provider state according to this information

### RF-5b: Validate Provider Deletion in External ERP

**User Story:** As System, I need to validate whether a provider can be deleted from the External ERP, before proceeding with the deletion.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to validate whether a Provider can be deleted in the External ERP
2. WHEN Datom requests the validation, THE ERP SHALL check whether the Provider has dependencies (Delivery Notes, Invoices, On-Account Deliveries, etc.) in the External ERP
3. IF the Provider has no dependencies, THE ERP SHALL return a positive response (OK)
4. IF the Provider has dependencies, THE ERP SHALL return an error with the reason
5. The validation of RF-5b is indicative and preliminary; THE ERP SHALL revalidate the state in RF-5c before deleting in order to prevent race conditions

### RF-5c: Delete Provider in External ERP

**User Story:** As System, I need to delete a provider from the External ERP when Datom deletes it, ensuring that it has no dependencies between the preliminary validation and the deletion.

#### Acceptance Criteria

1. WHEN Datom deletes a Provider, THE ERP SHALL revalidate whether it has dependencies in the External ERP before proceeding to delete
2. IF the Provider has dependencies, THE ERP SHALL return an error with the reason; Datom SHALL NOT delete the Provider locally
3. IF the Provider has no dependencies, THE ERP SHALL delete it from the External ERP
4. IF deletion fails for another reason, THE ERP SHALL return a response with the error reason; Datom SHALL NOT delete the Provider locally

### RF-6: Product Synchronization

**User Story:** As System, I need to synchronize Datom products with the External ERP, so that they are available in the invoicing system.

#### Acceptance Criteria

1. WHEN Datom saves or updates a Product, THE ERP SHALL synchronize it with the External ERP
2. THE ERP SHALL search the Product in the External ERP by its Code; IF it exists, THE ERP SHALL update it; IF it does not exist, THE ERP SHALL create it
3. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the Product state to "Synchronized" with this information
4. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the Product state according to this information
5. THE ERP SHALL carry the customs tariff heading of a Product as its Intrastat code: the value `'1'` means "no customs", the value `'2'` means "to review", and any other value is the heading itself. IF Datom sends no heading, THE ERP SHALL default it to `'1'`; IF Datom sends a malformed heading, THE ERP SHALL return an error with the reason. The accepted shape of the heading is provisional pending the physical column in the External ERP

### RF-6b: Validate Product Deletion in External ERP

**User Story:** As System, I need to validate whether a product can be deleted from the External ERP, before proceeding with the deletion.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to validate whether a Product can be deleted in the External ERP
2. WHEN Datom requests the validation, THE ERP SHALL check whether the Product is in any document (Delivery Notes, Invoices, etc.) in the External ERP
3. IF the Product is not in any document, THE ERP SHALL return a positive response (OK)
4. IF the Product is in any document, THE ERP SHALL return an error with the reason
5. The validation of RF-6b is indicative and preliminary; THE ERP SHALL revalidate the state in RF-6c before deleting in order to prevent race conditions

### RF-6c: Delete Product in External ERP

**User Story:** As System, I need to delete a product from the External ERP when Datom deletes it, ensuring that it is not in any document between the preliminary validation and the deletion.

#### Acceptance Criteria

1. WHEN Datom deletes a Product, THE ERP SHALL revalidate whether it is in any document in the External ERP before proceeding to delete
2. IF the Product is in any document, THE ERP SHALL return an error with the reason; Datom SHALL NOT delete the Product locally
3. IF the Product is not in any document, THE ERP SHALL delete it from the External ERP
4. IF deletion fails for another reason, THE ERP SHALL return a response with the error reason; Datom SHALL NOT delete the Product locally

### RF-7: Sales Delivery Note Synchronization

**User Story:** As System, I need to synchronize Datom sales delivery notes with the External ERP, so that they can be invoiced externally.

#### Acceptance Criteria

1. WHEN Datom saves or updates a Sales Delivery Note, THE ERP SHALL first validate its state in the External ERP
2. THE ERP SHALL return the Delivery Note state in the External ERP (invoiced/not invoiced) and, if invoiced, its current total
3. IF the Delivery Note is not invoiced in the External ERP, THE ERP SHALL search it by Year+Number; IF it exists, THE ERP SHALL update it; IF it does not exist, THE ERP SHALL create it
4. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the Delivery Note state to "Synchronized" with this information
5. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the Delivery Note state according to this information
6. THE ERP SHALL carry the customs tariff heading of every Delivery Note line as its Intrastat code, with the same sentinels and the same accepted shape as the Product heading of RF-6. IF a line carries no heading, THE ERP SHALL leave it absent; IF a line carries a malformed heading, THE ERP SHALL return an error with the reason. THE ERP SHALL NOT derive the line heading from the Product: Datom owns the inheritance of the Product heading and its override by the operator
7. THE ERP SHALL verify that the customer of the Delivery Note exists in the External ERP before creating or updating it; IF the customer does not exist, THE ERP SHALL return an error with the reason and SHALL NOT persist the Delivery Note
8. THE ERP SHALL verify that the payment method of the Delivery Note exists in the External ERP before creating or updating it; IF the payment method does not exist, THE ERP SHALL return an error with the reason and SHALL NOT persist the Delivery Note nor its lines
9. THE ERP SHALL verify that the product of every Delivery Note line exists in the External ERP before creating or updating it; IF a product does not exist, THE ERP SHALL return an error with the reason and SHALL NOT persist the Delivery Note nor its lines

### RF-7b: Validate Sales Delivery Note Deletion in External ERP

**User Story:** As System, I need to validate whether a sales delivery note can be deleted from the External ERP, before proceeding with the deletion.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to validate whether a Sales Delivery Note can be deleted in the External ERP
2. WHEN Datom requests the validation, THE ERP SHALL check whether the Delivery Note is invoiced in the External ERP
3. IF the Delivery Note is not invoiced, THE ERP SHALL return a positive response (OK)
4. IF the Delivery Note is invoiced, THE ERP SHALL return an error with the reason
5. The validation of RF-7b is indicative and preliminary; THE ERP SHALL revalidate the state in RF-7c before deleting in order to prevent race conditions

### RF-7c: Delete Sales Delivery Note in External ERP

**User Story:** As System, I need to delete a sales delivery note from the External ERP when Datom deletes it, ensuring that it has not been invoiced between the preliminary validation and the deletion.

#### Acceptance Criteria

1. WHEN Datom deletes a Sales Delivery Note, THE ERP SHALL revalidate its state in the External ERP before proceeding to delete
2. IF the Delivery Note is invoiced in the External ERP, THE ERP SHALL return an error with the reason; Datom SHALL NOT delete the Delivery Note locally
3. IF the Delivery Note is not invoiced, THE ERP SHALL delete it from the External ERP
4. IF deletion fails for another reason, THE ERP SHALL return a response with the error reason; Datom SHALL NOT delete the Delivery Note locally

### RF-8: Purchase Delivery Note Synchronization

**User Story:** As System, I need to synchronize Datom purchase delivery notes with the External ERP, so that they can be accounted for externally.

#### Acceptance Criteria

1. WHEN Datom saves or updates a Purchase Delivery Note, THE ERP SHALL first validate its state in the External ERP
2. THE ERP SHALL return the Delivery Note state in the External ERP (invoiced/not invoiced) and, if invoiced, its current total
3. IF the Delivery Note is not invoiced in the External ERP, THE ERP SHALL search it by Year+Number; IF it exists, THE ERP SHALL update it; IF it does not exist, THE ERP SHALL create it
4. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the Delivery Note state to "Synchronized" with this information
5. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the Delivery Note state according to this information

### RF-8b: Validate Purchase Delivery Note Deletion in External ERP

**User Story:** As System, I need to validate whether a purchase delivery note can be deleted from the External ERP, before proceeding with the deletion.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to validate whether a Purchase Delivery Note can be deleted in the External ERP
2. WHEN Datom requests the validation, THE ERP SHALL check whether the Delivery Note is invoiced in the External ERP
3. IF the Delivery Note is not invoiced, THE ERP SHALL return a positive response (OK)
4. IF the Delivery Note is invoiced, THE ERP SHALL return an error with the reason
5. The validation of RF-8b is indicative and preliminary; THE ERP SHALL revalidate the state in RF-8c before deleting in order to prevent race conditions

### RF-8c: Delete Purchase Delivery Note in External ERP

**User Story:** As System, I need to delete a purchase delivery note from the External ERP when Datom deletes it, ensuring that it has not been invoiced between the preliminary validation and the deletion.

#### Acceptance Criteria

1. WHEN Datom deletes a Purchase Delivery Note, THE ERP SHALL revalidate its state in the External ERP before proceeding to delete
2. IF the Delivery Note is invoiced in the External ERP, THE ERP SHALL return an error with the reason; Datom SHALL NOT delete the Delivery Note locally
3. IF the Delivery Note is not invoiced, THE ERP SHALL delete it from the External ERP
4. IF deletion fails for another reason, THE ERP SHALL return a response with the error reason; Datom SHALL NOT delete the Delivery Note locally

### RF-8d: Purchase Delivery Note Consistency Audit

**User Story:** As System, I need to audit a purchase delivery note against the External ERP, so that Datom can detect when the two diverge.

#### Acceptance Criteria

1. WHEN Datom sends a Purchase Delivery Note for auditing, THE ERP SHALL compare it, column by column, against the Purchase Delivery Note the External ERP holds
2. IF the Purchase Delivery Note is not in the External ERP, THE ERP SHALL return a report with the discrepancy `NOTE_MISSING_IN_ERP`; the absence of the note is a report, not an error
3. IF a header column differs, THE ERP SHALL report a `HEADER_FIELD_MISMATCH` for that column with the expected and the actual values
4. IF a line column differs, THE ERP SHALL report a `LINE_FIELD_MISMATCH` for that line and column; lines SHALL be paired by their line number
5. IF a line sent by Datom is not in the External ERP, THE ERP SHALL report `LINE_MISSING_IN_ERP`; IF the External ERP holds a line that Datom did not send, THE ERP SHALL report `LINE_UNEXPECTED_IN_ERP`
6. THE ERP SHALL return the report with a success response, with or without discrepancies; a malformed payload SHALL be rejected with a client error
7. The audit SHALL be read-only: THE ERP SHALL NOT write, delete or advance any counter in the External ERP

### RF-9: Sales On-Account Delivery Synchronization

**User Story:** As System, I need to synchronize Datom sales on-account deliveries with the External ERP, so that they are recorded in the accounts.

#### Acceptance Criteria

1. WHEN Datom saves a Sales On-Account Delivery, THE ERP SHALL synchronize it with the External ERP
2. WHEN Datom deletes a Sales On-Account Delivery, THE ERP SHALL delete it from the External ERP
3. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the On-Account Delivery state to "Synchronized" with this information
4. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the On-Account Delivery state according to this information
5. WHEN Datom synchronizes a Sales Delivery Note that has associated On-Account Deliveries, THE ERP SHALL also synchronize the On-Account Deliveries in the same operation

### RF-9b: Reconcile (Puntear) Sales On-Account Delivery in External ERP

**User Story:** As System, I need to synchronize the reconciliation (punteo) of a sales on-account delivery with the External ERP, so that the accounting entry is marked as reconciled.

#### Acceptance Criteria

1. WHEN Datom reconciles (puntea) a Sales On-Account Delivery, THE ERP SHALL mark the corresponding entry as "Reconciled" (Punteado) in the External ERP
2. Reconciliation (punteo) does NOT require prior validation; it can be reconciled or unreconciled at any time
3. WHEN reconciliation is successful, THE ERP SHALL return a response indicating success
4. IF reconciliation fails, THE ERP SHALL return a response with the error reason

### RF-10: Purchase On-Account Delivery Synchronization

**User Story:** As System, I need to synchronize Datom purchase on-account deliveries with the External ERP, so that they are recorded in the accounts.

#### Acceptance Criteria

1. WHEN Datom saves a Purchase On-Account Delivery, THE ERP SHALL synchronize it with the External ERP
2. WHEN Datom deletes a Purchase On-Account Delivery, THE ERP SHALL delete it from the External ERP
3. WHEN synchronization is successful, THE ERP SHALL return a response indicating success with the synchronization date and time; Datom will update the On-Account Delivery state to "Synchronized" with this information
4. IF synchronization fails, THE ERP SHALL return a response with the error reason; Datom will update the On-Account Delivery state according to this information
5. WHEN Datom synchronizes a Purchase Delivery Note that has associated On-Account Deliveries, THE ERP SHALL also synchronize the On-Account Deliveries in the same operation

### RF-10b: Reconcile (Puntear) Purchase On-Account Delivery in External ERP

**User Story:** As System, I need to synchronize the reconciliation (punteo) of a purchase on-account delivery with the External ERP, so that the accounting entry is marked as reconciled.

#### Acceptance Criteria

1. WHEN Datom reconciles (puntea) a Purchase On-Account Delivery, THE ERP SHALL mark the corresponding entry as "Reconciled" (Punteado) in the External ERP
2. Reconciliation (punteo) does NOT require prior validation; it can be reconciled or unreconciled at any time
3. WHEN reconciliation is successful, THE ERP SHALL return a response indicating success
4. IF reconciliation fails, THE ERP SHALL return a response with the error reason

### RF-11: Mass Synchronization of Pending Records

**User Story:** As Datom, I want to synchronize all pending records in bulk, in order to recover the consistent state with the External ERP after an outage.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to request synchronization of all records in "Pending" state
2. THE ERP SHALL process pending synchronizations in order
3. WHEN the process completes, THE ERP SHALL notify Datom of the result (successes, failures)
4. IF the External ERP does not respond, THE ERP SHALL maintain the "Pending" state on unprocessed records

### RF-12: Query of Non-Synchronized Records

**User Story:** As Datom, I want to query records that are pending synchronization or that have failed to synchronize, so that I can manage them manually.

#### Acceptance Criteria

1. THE ERP SHALL allow Datom to query records in "Pending" synchronization state
2. THE ERP SHALL allow Datom to filter by entity type (Customer, Provider, Delivery Note, etc.)
3. THE ERP SHALL return for each record the state, reason, and basic identification data

## Non-Functional Requirements

### RNF-1: Performance and Response Time

**Category:** Performance

**Description:** The system must provide fast response times to guarantee a fluid user experience from Datom and avoid blocking operator operations.

#### Acceptance Criteria

1. THE ERP SHALL respond to invoice searches (RF-1, RF-2) in less than 2 seconds under normal load conditions
2. THE ERP SHALL complete the synchronization of an entity (RF-4 to RF-10) in less than 1 second under normal load conditions
3. THE ERP SHALL complete invoice PDF requests (RF-3) in less than 5 seconds under normal load conditions
4. THE ERP SHALL support at least 30 concurrent operations (mix of searches and synchronizations) without significant performance degradation
5. WHEN the response time exceeds the established thresholds, THE ERP SHALL log the event for performance analysis

### RNF-2: Availability and Reliability

**Category:** Availability

**Description:** The system must be continuously available to allow all data to remain perfectly synchronized in the External ERP and minimize productivity loss in Datom.

#### Acceptance Criteria

1. THE ERP SHALL maintain 99.5% monthly availability (maximum downtime of 3.6 hours per month)
2. THE ERP SHALL implement automatic recovery mechanisms upon failure to minimize downtime
3. WHEN a system outage occurs, THE ERP SHALL restore the service within a maximum of 30 minutes
4. WHEN a critical error is detected, THE ERP SHALL automatically notify the technical team for immediate resolution

### RNF-3: API Documentation

**Category:** Maintainability / Integration Contract

**Description:** All REST API exposed by the bridge to Datom must be documented with Swagger (SpringDoc OpenAPI) as a living, machine-readable contract. Swagger is the only valid integration contract.

#### Acceptance Criteria

1. THE ERP SHALL expose Swagger UI at `/swagger-ui.html` with the navigable documentation grouped by module (`@Tag`)
2. THE ERP SHALL expose the OpenAPI contract at `/v3/api-docs` (JSON) and `/v3/api-docs.yaml` (YAML) for automated consumption from Datom or other clients
3. THE ERP SHALL annotate **every controller** with `@Tag(name = "<module>")` and **every public method** with `@Operation(summary = "...")` in Spanish, in the imperative form
4. THE ERP SHALL declare **all possible responses** of each endpoint with `@ApiResponse` (minimum: 2xx and all errors from the `Result` that the use case may return)
5. THE ERP SHALL annotate with `@Schema(description = "...")` those DTO fields whose meaning is not obvious
6. WHEN a new REST endpoint is added without Swagger annotations, THE ERP SHALL reject the integration in code review — the contract with Datom demands it