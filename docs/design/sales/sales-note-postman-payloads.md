# Catálogo de payloads de prueba — sincronización de albaranes de venta (RF-7)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Endpoint** | `POST /api/sales-notes/sync` |
| **Requisito** | RF-7 (sincronización del albarán de venta) |
| **Paquete** | `com.digalco.erp.sales.note.infrastructure.http.controller` |
| **Estado** | Payloads **verificados en vivo** contra la aplicación con perfil `test` (H2 + `data.sql`), 2026-11-03 |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | Catálogo de payloads JSON que cubren los cinco `LineRole` (`STANDALONE`, `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`) con **datos reales del seed** y las cinco invariantes de jerarquía que el agregado rechaza (casos F) |
| **Decisiones cerradas** | ADR-031 (existencia del cliente), ADR-032 (existencia de la forma de pago), ADR-033 (existencia de los artículos), ADR-034 (jerarquía de líneas en `albfacli.COMENTAR`) |

---

## 0. Para qué sirve este documento

Un catálogo de payloads **listos para probar a mano** contra el endpoint de
sincronización, con los cinco roles de línea y los errores que cada invariante
de la jerarquía produce. Todo lo que hay aquí se ejecutó contra la aplicación
real y las respuestas que se documentan son las observadas, no las esperadas.

Los tres datos que el endpoint exige y que este documento usa **sólo** del seed
`app/src/main/resources/data.sql`:

| Dato | Valor | Dónde vive |
|---|---|---|
| Cliente | `205` / `GRUPO DIGALCO` | fila `clientes` del seed |
| Forma de pago | `Recibo a la Vista` (código `G0`) | fila `forpag` del seed |
| Artículos | `HP00156`, `AMP00014`, `AMP00025`, `TECUSB`, `RATUSB`, `CABVGA18M` | filas `articulo` del seed |

### 0.1 Mapa de la documentación de `sales/note`

| Artefacto | Foco | Cuándo consultarlo |
|---|---|---|
| [`sales-note-domain-design.md`](sales-note-domain-design.md) | Documento **integral** del subdominio: aggregate root, entidad de línea, 30 VOs, liquidación fiscal, invariantes A1..A12 | Lectura completa del subdominio |
| [`sales-note-aggregate-root-spec.md`](sales-note-aggregate-root-spec.md) | **Especificación técnica normativa de la raíz**: identidad, ciclo de vida, consolidación fiscal, invariantes de agregación | Cuando el cambio afecta a la cabecera o a las reglas entre cabecera y líneas |
| **`sales-note-postman-payloads.md`** (este fichero) | **Catálogo de payloads JSON** verificados contra el endpoint: los cinco `LineRole` y las invariantes de jerarquía | Pruebas manuales (Postman / `curl`) y referencia de qué se persiste en `COMENTAR` |
| [`sales-note-overview.svg`](sales-note-overview.svg) | Forma del agregado sin ruido | Orientación en 30 segundos |
| [`sales-note-header.svg`](sales-note-header.svg) | Detalle de cabecera y totales | Modificar un VO de cabecera |
| [`sales-note-lines.svg`](sales-note-lines.svg) | Detalle de `SalesNoteLine`: jerarquía, producto, valoración, fiscalidad y trazabilidad | Modificar una línea |

---

## 1. Cómo ejecutar las pruebas

### 1.1 Arranque

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app spring-boot:run
```

El perfil activo por defecto es `test` (ver `app/src/main/resources/application.yml`): la
aplicación arranca contra el **H2 en memoria** con el seed de `data.sql` aplicado, así que el
cliente, la forma de pago y los artículos de este catálogo existen de verdad.

### 1.2 Cabeceras HTTP

```bash
curl -s -i -X POST "http://localhost:8086/api/sales-notes/sync" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @A-standalone.json
```

| Cabecera | Valor | Por qué |
|---|---|---|
| `Content-Type` | `application/json` | El cuerpo es un `SalesNoteDto` |
| `Authorization` | `Bearer <erp.security.token>` | `SecurityConfig` protege `/api/sales-notes/**`; el token del perfil `test` es `local-dev-token-change-me` (`app/src/main/resources/application-test.yml`) |

> **No hay `context-path`.** El endpoint vive en `/api/sales-notes/sync`, no bajo `/api/v1`: no
> existe `server.servlet.context-path` en ningún `application.yml` del repositorio (el arranque
> confirma `Tomcat started on port 8086 (http) with context path '/'`).

### 1.3 Respuesta

```json
{"exercise":2026,"series":1,"number":9105,"timestamp":"2026-11-03T15:07:59.721569Z","action":"CREATED"}
```

El controller responde **200** (nunca 201). `action` es `CREATED` la primera vez y `UPDATED` en
cualquier POST posterior del mismo albarán (el UPSERT va por clave natural `(ejercicio, serie,
número)`, ADR-012).

### 1.4 Errores

| Situación | Status | Cuerpo |
|---|---|---|
| Sin `Authorization` | **401** | — |
| Cliente inexistente | **422** | `{"error":"customer_not_found","message":"Customer 999999 does not exist in the external ERP"}` |
| Forma de pago inexistente | **422** | `{"error":"payment_method_not_found","message":"Payment method '...' does not exist in the external ERP"}` |
| Artículo inexistente | **422** | `{"error":"product_not_found","message":"Products ... do not exist in the external ERP"}` |
| Invariante de jerarquía o de totales | **422** | `{"error":"validation","message":"Invalid sales note: ..."}` |
| Albarán ya facturado | **409** | `{"error":"already_invoiced","message":"..."}` |

---

## 2. Contrato del payload

`SalesNoteDto` (`com.digalco.erp.sales.note.application.dto`). Los campos marcados como
obligatorios lo son por Bean Validation (`@NotNull` / `@NotBlank`).

| Campo | Tipo | Obligatorio | Notas |
|---|---|---|---|
| `exercise` | `Integer` | sí | Ejercicio fiscal, entre 1900 y 2100 |
| `series` | `Integer` | sí | `1` MAIN · `2` RECTIFYING · `3` REVERSE_CHARGE |
| `number` | `Integer` | sí | Mayor que 0 |
| `dates` | `SalesNoteDatesDto` | sí | Fechas en **`dd-MM-yyyy`** (`Date.FORMAT`); sólo `orderDate` es obligatoria |
| `references` | `SalesNoteReferencesDto` | sí | Las tres referencias son opcionales |
| `customer` | `SalesNoteCustomerDto` | sí | `code` + `tradeName` |
| `commercialAgent` | `String` | no | Nombre del agente comercial |
| `paymentMethod` | `SalesNotePaymentMethodDto` | no | `paymentMethod` es el **nombre exacto** de la forma de pago del catálogo |
| `billingType` | `String` | no | `DAILY` · `WEEKLY` · `MONTHLY` · `DEPOSIT30` |
| `taxConfiguration` | `SalesNoteTaxConfigurationDto` | sí | `vatRegime` (2 caracteres `[A-Z0-9]`), `vatExemption` (`NONE` · `EXEMPT`), `vatRates` |
| `totals` | `SalesNoteTotalsDto` | sí | **Liquidados por Datom**: deben cuadrar con las líneas |
| `shippingDetails` | `SalesNoteShippingDetailsDto` | no | `transportType` (`PAID` · `DUE`), dirección, transportista, bultos, peso, seguimiento, portes |
| `observations` | `SalesNoteObservationsDto` | sí | Ambas opcionales |
| `currency` | `SalesNoteCurrencyDto` | sí | `EUR` · `GBP` · `USD` + tipo de cambio |
| `lines` | `List<SalesNoteLineDto>` | no | Puede ir vacía |

Cada línea (`SalesNoteLineDto`) lleva `hierarchy`, `sku`, `description`, `weight`, `quantity`,
`warranty`, `pricing` y `taxInfo` obligatorios; `intrastatCode`, `serialNumbers` y `batches`
opcionales. La jerarquía (`SalesNoteLineHierarchyDto`) es `lineNumber` + `role` obligatorios, y
`parentLineNumber` / `mainComponent` opcionales.

### 2.1 Cabecera común a todos los payloads

Sólo cambian `number`, `totals` y `lines`:

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9105,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9105",
    "customerOrderReference": "CUST-9105",
    "webOrderReference": "WEB-9105"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [10, 20],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9105",
      "url": "https://tracking.example.com/9105"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "…",
    "internalObservations": "…"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  }
}
```

---

## 3. Catálogo de payloads

| # | `number` | Roles | Resultado observado |
|---|---|---|---|
| **A** | 9101 | `STANDALONE` | **200 `CREATED`** |
| **B** | 9102 | `PACK_HEADER`, `PACK_COMPONENT` | **200 `CREATED`** |
| **C** | 9103 | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | **200 `CREATED`** |
| **D** | 9104 | `PACK_HEADER`, `PACK_COMPONENT`, `WARRANTY_EXTENSION` | **200 `CREATED`** |
| **E** | 9105 | `STANDALONE`, `WORKSHOP_EXTENSION`, `WARRANTY_EXTENSION`, `PACK_HEADER`, `PACK_COMPONENT` | **200 `CREATED`** |
| **F1** | 9106 | `PACK_HEADER` | **422 `validation` — `a pack header requires at least one pack component`** |
| **F2** | 9107 | `STANDALONE`, `PACK_COMPONENT` | **422 `validation` — `the parent of a pack component must be a pack header`** |
| **F3** | 9108 | `PACK_HEADER`, `PACK_COMPONENT` | **422 `validation` — `a pack header requires exactly one main component`** |
| **F4** | 9109 | `STANDALONE`, `WORKSHOP_EXTENSION` | **422 `validation` — `orphan line: the parent line does not exist`** |
| **F5** | 9110 | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | **422 `validation` — `the parent of an extension must be a standalone line or a pack component`** |

### 3.1 Reglas de la jerarquía que el agregado aplica

Las invariantes viven en `SalesNote.requireLineHierarchy` / `requirePacks` (spec del agregado,
§"invariantes de agregación"):

| Regla | Error cuando se incumple |
|---|---|
| El número de línea es único | `duplicated line number` |
| La línea padre existe | `orphan line: the parent line does not exist` |
| El padre tiene número **menor** que el hijo | `the parent line number must be lower than the line number` |
| El padre de un `PACK_COMPONENT` es una cabecera de pack | `the parent of a pack component must be a pack header` |
| El padre de una extensión es `STANDALONE` o `PACK_COMPONENT` | `the parent of an extension must be a standalone line or a pack component` |
| Una cabecera de pack tiene **al menos un** componente | `a pack header requires at least one pack component` |
| Una cabecera de pack tiene **exactamente un** componente principal | `a pack header requires exactly one main component` |
| El componente principal es la **primera** línea del pack | `the main component of a pack must be the first line of the pack` |
| Una cabecera de pack **no lleva importe** (precio `0.00`) | `a pack header must have a zero line total` |
| La base del desglose de IVA es la suma de los importes de línea | `does not match the sum of the line totals '…'` |

Además, `mainComponent` sólo puede ser `true` en un `PACK_COMPONENT`: un `STANDALONE` con
`mainComponent: true` lo rechaza el propio VO `LineHierarchy`.

---

## A · `STANDALONE`

Albarán con dos líneas **independientes**: un equipo base y un accesorio. Ninguna línea cuelga de otra.

**Resultado observado:** `200 `CREATED``

### Payload — `number` 9101

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9101,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9101",
    "customerOrderReference": "CUST-9101",
    "webOrderReference": "WEB-9101"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1225.00,
    "taxAmount": 257.25,
    "withholdingAmount": 0.00,
    "total": 1482.25,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 1225.00,
        "taxAmount": 257.25,
        "totalAmount": 1482.25
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9101",
      "url": "https://tracking.example.com/9101"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Albarán con líneas independientes, sin jerarquía",
    "internalObservations": "A · STANDALONE"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## B · `PACK_HEADER` + `PACK_COMPONENT`

Un **pack**: la línea 1 es la cabecera (precio `0.00`, es un contenedor) y las líneas 2 y 3 son sus componentes. La línea 2 es el **componente principal** (`mainComponent: true`) y por tanto debe ser la de número de línea más bajo del pack.

**Resultado observado:** `200 `CREATED``

### Payload — `number` 9102

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9102,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9102",
    "customerOrderReference": "CUST-9102",
    "webOrderReference": "WEB-9102"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 85.00,
    "taxAmount": 17.85,
    "withholdingAmount": 0.00,
    "total": 102.85,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 85.00,
        "taxAmount": 17.85,
        "totalAmount": 102.85
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9102",
      "url": "https://tracking.example.com/9102"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Pack con cabecera y dos componentes (uno principal)",
    "internalObservations": "B · PACK_HEADER + PACK_COMPONENT"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": false
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## C · pack + `WORKSHOP_EXTENSION`

Una **ampliación de taller** (cambio de disco) colgando de un **componente de pack**, no de la cabecera.

**Resultado observado:** `200 `CREATED``

### Payload — `number` 9103

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9103,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9103",
    "customerOrderReference": "CUST-9103",
    "webOrderReference": "WEB-9103"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 75.00,
    "taxAmount": 15.75,
    "withholdingAmount": 0.00,
    "total": 90.75,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 75.00,
        "taxAmount": 15.75,
        "totalAmount": 90.75
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9103",
      "url": "https://tracking.example.com/9103"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Ampliación de taller sobre un componente de pack",
    "internalObservations": "C · PACK + WORKSHOP_EXTENSION"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 2
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 5.00,
        "unitPrice": 15.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## D · pack + `WARRANTY_EXTENSION`

Una **extensión de garantía** colgando de un **componente de pack**.

**Resultado observado:** `200 `CREATED``

### Payload — `number` 9104

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9104,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9104",
    "customerOrderReference": "CUST-9104",
    "webOrderReference": "WEB-9104"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 150.00,
    "taxAmount": 31.50,
    "withholdingAmount": 0.00,
    "total": 181.50,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 150.00,
        "taxAmount": 31.50,
        "totalAmount": 181.50
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9104",
      "url": "https://tracking.example.com/9104"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Extensión de garantía sobre un componente de pack",
    "internalObservations": "D · PACK + WARRANTY_EXTENSION"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 2
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## E · los cinco roles a la vez

Un único albarán que ejercita **los cinco `LineRole`**: equipo base con dos ampliaciones, un pack con su componente principal y una tercera ampliación colgando de ese componente.

**Resultado observado:** `200 `CREATED``

### Payload — `number` 9105

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9105,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9105",
    "customerOrderReference": "CUST-9105",
    "webOrderReference": "WEB-9105"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1393.00,
    "taxAmount": 292.53,
    "withholdingAmount": 0.00,
    "total": 1685.53,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 1393.00,
        "taxAmount": 292.53,
        "totalAmount": 1685.53
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9105",
      "url": "https://tracking.example.com/9105"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Equipo base con ampliaciones y un pack con componente y ampliación",
    "internalObservations": "E · los cinco roles"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WARRANTY_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "AMP00025",
      "description": "Extensión Garantía a 2 años",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 10.00,
        "unitPrice": 90.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 4,
        "role": "PACK_HEADER"
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 5,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 4,
        "mainComponent": true
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 6,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 5
      },
      "sku": "CABVGA18M",
      "description": "Cable VGA 1,8 mts Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 6.00,
        "unitPrice": 18.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## F1 · cabecera de pack sin componentes

Una cabecera de pack **sin ningún componente**. El desglose de IVA se declara con base no nula a propósito: si fuese cero, el rechazo lo produciría la validación del desglose y no la regla del pack.

**Resultado observado:** `422 `validation` — `a pack header requires at least one pack component``

### Payload — `number` 9106

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9106,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9106",
    "customerOrderReference": "CUST-9106",
    "webOrderReference": "WEB-9106"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 60.00,
    "taxAmount": 12.60,
    "withholdingAmount": 0.00,
    "total": 72.60,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 60.00,
        "taxAmount": 12.60,
        "totalAmount": 72.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9106",
      "url": "https://tracking.example.com/9106"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: un pack exige al menos un componente",
    "internalObservations": "F1 · cabecera de pack sin componentes"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## F2 · componente de pack con padre `STANDALONE`

Un `PACK_COMPONENT` cuyo padre es una línea `STANDALONE`. El padre de un componente debe ser **la cabecera de su pack**.

**Resultado observado:** `422 `validation` — `the parent of a pack component must be a pack header``

### Payload — `number` 9107

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9107,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9107",
    "customerOrderReference": "CUST-9107",
    "webOrderReference": "WEB-9107"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1260.00,
    "taxAmount": 264.60,
    "withholdingAmount": 0.00,
    "total": 1524.60,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 1260.00,
        "taxAmount": 264.60,
        "totalAmount": 1524.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9107",
      "url": "https://tracking.example.com/9107"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: el padre de un componente debe ser la cabecera del pack",
    "internalObservations": "F2 · componente de pack con padre standalone"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## F3 · dos componentes principales

Dos `PACK_COMPONENT` con `mainComponent: true` en el mismo pack. Un pack admite **exactamente uno**.

**Resultado observado:** `422 `validation` — `a pack header requires exactly one main component``

### Payload — `number` 9108

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9108,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9108",
    "customerOrderReference": "CUST-9108",
    "webOrderReference": "WEB-9108"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 85.00,
    "taxAmount": 17.85,
    "withholdingAmount": 0.00,
    "total": 102.85,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 85.00,
        "taxAmount": 17.85,
        "totalAmount": 102.85
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9108",
      "url": "https://tracking.example.com/9108"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: un pack exige exactamente un componente principal",
    "internalObservations": "F3 · dos componentes principales"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## F4 · extensión huérfana

Una `WORKSHOP_EXTENSION` que apunta a una línea 9 que **no existe** en el albarán.

**Resultado observado:** `422 `validation` — `orphan line: the parent line does not exist``

### Payload — `number` 9109

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9109,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9109",
    "customerOrderReference": "CUST-9109",
    "webOrderReference": "WEB-9109"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 1260.00,
    "taxAmount": 264.60,
    "withholdingAmount": 0.00,
    "total": 1524.60,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 1260.00,
        "taxAmount": 264.60,
        "totalAmount": 1524.60
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9109",
      "url": "https://tracking.example.com/9109"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: la línea padre no existe",
    "internalObservations": "F4 · extensión huérfana"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 800.00,
        "unitPrice": 1200.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 9
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## F5 · extensión sobre la cabecera del pack

Una `WORKSHOP_EXTENSION` que cuelga de la **cabecera** del pack. Una extensión sólo puede colgar de una línea `STANDALONE` o de un `PACK_COMPONENT`.

**Resultado observado:** `422 `validation` — `the parent of an extension must be a standalone line or a pack component``

### Payload — `number` 9110

```json
{
  "exercise": 2026,
  "series": 1,
  "number": 9110,
  "dates": {
    "issueDate": "03-11-2026",
    "deliveryDate": "05-11-2026",
    "orderDate": "02-11-2026"
  },
  "references": {
    "orderReference": "ORD-2026-9110",
    "customerOrderReference": "CUST-9110",
    "webOrderReference": "WEB-9110"
  },
  "customer": {
    "code": 205,
    "tradeName": "GRUPO DIGALCO"
  },
  "commercialAgent": null,
  "paymentMethod": {
    "paymentMethod": "Recibo a la Vista",
    "paymentDays": [
      10,
      20
    ],
    "intervalDays": 30,
    "numberOfPayments": 2
  },
  "billingType": "MONTHLY",
  "taxConfiguration": {
    "vatRegime": "RE",
    "vatExemption": "NONE",
    "vatRates": [
      {
        "vatType": "N",
        "rate": 21.00
      }
    ]
  },
  "totals": {
    "taxableBase": 85.00,
    "taxAmount": 17.85,
    "withholdingAmount": 0.00,
    "total": 102.85,
    "breakdown": [
      {
        "vatType": "N",
        "percentage": 21.00,
        "taxableBase": 85.00,
        "taxAmount": 17.85,
        "totalAmount": 102.85
      }
    ]
  },
  "shippingDetails": {
    "transportType": "PAID",
    "deliveryAddress": {
      "streetType": "PZ",
      "streetName": "ALCALDE JOSÉ NAYA",
      "streetNumber": "7",
      "floor": "4º",
      "apartment": "E",
      "city": "ARTEIXO",
      "postalCode": "15690",
      "province": "CORUÑA, A",
      "country": {
        "countryCode": "ES",
        "name": "España"
      }
    },
    "carrier": {
      "code": 7,
      "name": "SEUR"
    },
    "packageCount": 2,
    "weight": 12.500,
    "tracking": {
      "code": "TRK-9110",
      "url": "https://tracking.example.com/9110"
    },
    "freightCost": null
  },
  "observations": {
    "publicObservations": "Inválido: una extensión cuelga de una línea standalone o de un componente",
    "internalObservations": "F5 · extensión sobre la cabecera del pack"
  },
  "currency": {
    "currency": "EUR",
    "exchangeRate": 1.000000
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "PACK_HEADER"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.500,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 0.00,
        "unitPrice": 0.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "PACK_COMPONENT",
        "parentLineNumber": 1,
        "mainComponent": true
      },
      "sku": "AMP00014",
      "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 20.00,
        "unitPrice": 60.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    },
    {
      "hierarchy": {
        "lineNumber": 3,
        "role": "WORKSHOP_EXTENSION",
        "parentLineNumber": 1
      },
      "sku": "TECUSB",
      "description": "Teclado USB Reacondicionado",
      "weight": 1.000,
      "quantity": 1.000,
      "warranty": {
        "type": "NONE",
        "days": 0
      },
      "pricing": {
        "unitCost": 8.00,
        "unitPrice": 25.00,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "N",
        "vatRate": 21.00
      }
    }
  ]
}
```

---

## 4. Qué se persiste en `albfacli.COMENTAR`

El envelope de la jerarquía viaja en la columna `COMENTAR` de la línea (ADR-034). Estos son los
valores **observados** en el `INSERT` real contra la base de datos, para el payload E (los cinco
roles):

| Línea | `CODART` | Rol | `COMENTAR` escrito |
|---|---|---|---|
| 1 | `HP00156` | `STANDALONE` | *(cadena vacía)* |
| 2 | `AMP00014` | `WORKSHOP_EXTENSION` | `{"role":"WORKSHOP_EXTENSION","parentLineNumber":1,"mainComponent":false}` |
| 3 | `AMP00025` | `WARRANTY_EXTENSION` | `{"role":"WARRANTY_EXTENSION","parentLineNumber":1,"mainComponent":false}` |
| 4 | `TECUSB` | `PACK_HEADER` | `{"role":"PACK_HEADER","parentLineNumber":null,"mainComponent":false}` |
| 5 | `RATUSB` | `PACK_COMPONENT` | `{"role":"PACK_COMPONENT","parentLineNumber":4,"mainComponent":true}` |
| 6 | `CABVGA18M` | `WORKSHOP_EXTENSION` | `{"role":"WORKSHOP_EXTENSION","parentLineNumber":5,"mainComponent":false}` |

Una línea `STANDALONE` escribe la **cadena vacía**: el envelope sólo viaja cuando la línea aporta
jerarquía, para no inundar la pantalla de Wingest ni el albarán impreso con JSON.

---

## 5. Verificación

| Check | Resultado |
|---|---|
| Payload A (`STANDALONE` ×2) | **200** `CREATED` |
| Payload B (pack con dos componentes) | **200** `CREATED` |
| Payload C (pack + ampliación de taller) | **200** `CREATED` |
| Payload D (pack + extensión de garantía) | **200** `CREATED` |
| Payload E (los cinco roles) | **200** `CREATED` |
| Payload F1 (cabecera de pack sin componentes) | **422** `a pack header requires at least one pack component` |
| Payload F2 (componente de pack con padre standalone) | **422** `the parent of a pack component must be a pack header` |
| Payload F3 (dos componentes principales) | **422** `a pack header requires exactly one main component` |
| Payload F4 (extensión huérfana) | **422** `orphan line: the parent line does not exist` |
| Payload F5 (extensión sobre la cabecera del pack) | **422** `the parent of an extension must be a standalone line or a pack component` |

Todos los payloads se ejecutaron contra la aplicación arrancada con `./mvnw -pl app
spring-boot:run` (perfil `test`, H2 + `data.sql`) el **2026-11-03**.

> **Nota sobre el caso F1.** El desglose de IVA se declara con base no nula a propósito. Con base
> cero, el rechazo lo produce la validación del desglose
> (`a breakdown line with no taxable base and no tax amount is not allowed`), que se evalúa
> **antes** que la jerarquía; así el caso aísla la regla del pack.
