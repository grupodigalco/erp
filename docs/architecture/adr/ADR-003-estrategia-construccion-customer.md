# ADR-003: Estrategia de Construcción del Aggregate Customer

## Metadata

| Campo | Valor |
|---|---|
| **Estado** | Aceptado |
| **Fecha** | 2026-08-06 |
| **Alcance** | RF-4 (sincronización de clientes) |
| **Decisiones relacionadas** | ADR-001 (comunicación y persistencia), ADR-002 (stack técnico) |

---

## 1. Contexto

El aggregate `Customer` arranca con **5 atributos** (`code`, `legalName`, `tradeName`, `vatNumber`, `billingType`) construidos mediante una **factory estática** `Customer.create(...)` con argumentos planos.

La especificación del dominio (RF-4) prevé que el cliente crezca hasta **más de 20 atributos** a medida que se añadan datos de contacto, dirección, condiciones comerciales, datos fiscales ampliados y metadatos de auditoría.

Surge la pregunta: **¿cuál es la mejor estrategia de construcción del aggregate cuando el número de atributos crezca?**

### Restricciones y hechos relevantes

- El aggregate debe ser **always-valid**: no se admiten estados intermedios inválidos durante su construcción.
- Las invariantes deben vivir en los **Value Objects** (VOs), no dispersas en el constructor.
- `code` es el **identificador natural externo** que viene de Datom; la unicidad la enforce el repository port, no el VO.
- El dominio es puro (sin Spring, sin JPA, sin Jakarta); no se admite Lombok por convención del proyecto.
- Los tests deben ser legibles: una firma con muchos argumentos primitivos los vuelve frágiles (posibilidad de transposición de argumentos del mismo tipo).

### Opciones consideradas en este ADR

1. Builder con validación al final.
2. Constructor público + métodos privados + factories tipadas.
3. Factory estática con argumentos planos, refactorizable por fases a VOs compuestos.
4. Aggregate con sub-agregados por dominio funcional.

---

## 2. Decisión

Se adopta la **Opción 3**: mantener la factory estática `Customer.create(...)` con argumentos planos mientras el agregado tenga ≤ 7 atributos, y refactorizar **por fases** según vaya creciendo la complejidad.

### 2.1. Regla de evolución de la firma

| Nº atributos | Estrategia de construcción |
|---|---|
| ≤ 7 | `Customer.create(arg1, arg2, ..., argN)` con argumentos planos (VOs simples) |
| 8 – 14 | Introducir **VOs compuestos** (`Contact`, `CommercialProfile`, etc.). La factory recibe los VOs compuestos, no los atributos sueltos. |
| ≥ 15 | Introducir **overloads por perfil de sync**: `Customer.syncBasic(...)`, `Customer.full(...)`. Cada overload representa un caso de uso real (ej: Datom solo manda lo mínimo; el ERP Externo pide el cliente completo). |

### 2.2. Lo que se hace siempre

- **Constructor privado**: garantiza que TODA creación pasa por una factory validada. Nadie puede hacer `new Customer()` saltándose las invariantes.
- **Múltiples overloads cuando aporten valor semántico**: por ejemplo, `create(code, legalName, tradeName, vatNumber)` con `billingType` por defecto `DAILY`, y `create(code, legalName, tradeName, vatNumber, billingType)` explícito.
- **Validación centralizada en la factory**: si mañana aparece una invariante cross-field (ej: "si `billingType == DEPOSIT30` entonces `vatNumber.country == ES`"), la regla se aplica en la factory y todos los caminos se benefician.
- **`equals`/`hashCode` por `code`**: la identidad del cliente es su código natural de Datom, no la suma de todos sus campos.

### 2.3. Lo que nunca se hará

- **Builder pattern**: permite construir objetos a medio construir (estados inválidos intermedios). Viola el principio "always-valid domain objects".
- **Setters mutables**: rompe la inmutabilidad del agregado y dispersa las invariantes.
- **`Map<String, Object>` o similar**: pierde el tipado fuerte, imposibilita refactor seguro, y vuelve invisibles las invariantes.
- **Lombok `@Builder`**: misma objection que el builder manual, más una dependencia externa que el proyecto no admite por convención.

---

## 3. Refactor planificado (cuando toque)

### Fase actual (5 atributos — estado actual)

```java
public static Customer create(Code code, LegalName legalName,
                              TradeName tradeName, VatNumber vatNumber,
                              BillingType billingType) { ... }

// Overload con default BillingType.DAILY
public static Customer create(Code code, LegalName legalName,
                              TradeName tradeName, VatNumber vatNumber) { ... }
```

### Fase futura (~8-14 atributos — introducir VOs compuestos)

```java
public record Contact(Address address, City city, PostalCode postalCode,
                      CountryCode country, PhoneNumber phone, Email email) { ... }

public record CommercialProfile(LegalName legalName, TradeName tradeName,
                                VatNumber vatNumber, BillingType billingType) { ... }

public static Customer create(Code code, CommercialProfile commercial, Contact contact) { ... }
```

### Fase futura (~15+ atributos — overloads por perfil)

```java
// Datom siempre manda esto (sync mínima)
public static Customer syncBasic(Code code, CommercialProfile commercial) { ... }

// ERP Externo pide cliente completo
public static Customer full(Code code, CommercialProfile commercial,
                            Contact contact, CommercialTerms terms, ...) { ... }
```

---

## 4. Consecuencias

### 4.1. Positivas

- **Firma legible hoy**: con 5 atributos la factory es fácil de leer y usar.
- **Camino de migración claro**: cuando llegue el momento, el refactor está guiado por la regla (no se improvisa).
- **Invariantes centralizadas**: viven en la factory y en los VOs, no dispersas en setters o builders.
- **Always-valid**: nunca existe un `Customer` a medio construir; o se crea válido o se lanza excepción de dominio.
- **Testeable**: cada fase tiene una firma clara que los tests pueden asertar.
- **Sin over-engineering prematuro**: no introducimos VOs compuestos ni perfiles de sync hasta que los atributos reales los justifiquen.

### 4.2. Negativas

- **Riesgo de no reaccionar a tiempo**: si alguien añade atributos sin darse cuenta de que se ha cruzado el umbral de 7, la firma se vuelve ilegible. Mitigación: code review + este ADR visible en el repositorio.
- **Cada refactor de la firma rompe call sites**: todos los tests y callers deben actualizarse. Mitigación: el compilador de Java lo detecta; no hay forma de "olvidarse".
- **Refactor periódico**: la regla exige refactorizar cada cierto tiempo. No es "set and forget".

### 4.3. Neutras

- La factory es estática. Esto es **patrón DDD canónico** (Eric Evans, Vaughn Vernon) para aggregate roots; no es abuso de `static`.
- Si la lógica de creación crece mucho (validaciones complejas, enriquecimiento con datos externos), la factory migra a un **use case** que devuelve `Result<Customer, ErrorSincronizacion>`. Ese salto queda fuera de este ADR.

---

## 5. Alternativas consideradas

### 5.1. Builder pattern con `.build()` final

```java
Customer c = Customer.builder()
    .code(code).legalName(legalName).tradeName(tradeName)
    .vatNumber(vatNumber).billingType(BillingType.DAILY)
    .build();
```

**Rechazado** porque:
- Permite objetos a medio construir (estado inválido antes de `.build()`).
- El `.build()` final aplica todas las invariantes de golpe, no incrementalmente.
- Verboso para pocos campos (5); no aporta legibilidad hasta los 8-10+.
- Expone setters parciales vía API pública.

### 5.2. Constructor público + factories externas

```java
// Constructor público
Customer c = new Customer(code, legalName, tradeName, vatNumber);

// "Factory" en otra clase
CustomerFactory.createBasic(...);
```

**Rechazado** porque:
- Constructor público permite saltarse las invariantes.
- Una clase `CustomerFactory` separada es over-engineering para un solo aggregate.
- Para cuando la creación necesite enriquecer datos externos, la factory migra a use case directamente.

### 5.3. Aggregate con sub-agregados desde el inicio

Dividir `Customer` en `Identity`, `CommercialProfile`, `Contact`, `Relationship` desde ya.

**Rechazado** porque:
- Con 5 atributos, crear 4 sub-agregados vacíos o con un solo campo cada uno es sobreingeniería.
- Los sub-agregados emergen orgánicamente cuando los atributos se agrupan por cohesión real, no por anticipación.
- Esperaremos a tener los datos reales para definir las cohesiones correctas.

---

## 6. Trabajo futuro

- **Trigger del refactor**: cuando el agregado llegue a 8 atributos, abrir issue de refactor a VOs compuestos.
- **Naming de VOs compuestos**: a decidir cuando llegue el momento, basándose en los datos reales (no en suposiciones).
- **Migración a use case**: si la creación pasa a necesitar datos externos (ej: enriquecer con info del ERP Externo), la factory se mueve a un use case que devuelve `Result<Customer, ErrorSincronizacion>`. Eso será objeto de un ADR separado.
