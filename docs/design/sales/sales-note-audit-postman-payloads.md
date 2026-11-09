# Catálogo de payloads de prueba — auditoría de consistencia del albarán de venta (RF-7d)

| Campo | Valor |
|---|---|
| **Módulo** | `sales` — subdominio `note` |
| **Endpoints** | `POST /api/sales-notes/audit` · `POST /api/sales-notes/audit/batch` |
| **Requisito** | RF-7d (auditoría de consistencia del albarán de venta) |
| **Decisión** | [ADR-040](../../../architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md) |
| **Paquete** | `com.digalco.erp.sales.note.infrastructure.http.controller` |
| **Estado** | Payloads **verificados en vivo** contra la aplicación con perfil `test` (H2 + `data.sql`), 2026-11-05 |
| **Idioma** | prosa en castellano; identificadores, literales y mensajes en inglés (ADR-024) |
| **Alcance** | El payload unitario (idéntico y con discrepancia) y el payload por lotes (camino feliz y camino con discrepancias), con las **respuestas observadas** de cada llamada |
| **Script** | [`scripts/seed-and-test-sales-audit.sh`](../../../scripts/seed-and-test-sales-audit.sh) — siembra, audita y **deja los albaranes vivos en la base de datos** |

---

## 0. Para qué sirve este documento

El catálogo de sincronización ([`sales-note-postman-payloads.md`](sales-note-postman-payloads.md))
documenta **lo que el bridge escribe** en el ERP Externo. Este documento documenta **lo que el
bridge compara**: los mismos albaranes, enviados otra vez, pero como **lado esperado** de una
confrontación contra lo que el ERP tiene almacenado.

La auditoría es la capacidad que le devuelve a Datom la respuesta a la pregunta *"¿lo que yo creo
que he guardado es lo que hay guardad en el ERP?"*, sin escribir nada:

| | `POST /api/sales-notes/sync` | `POST /api/sales-notes/audit` |
|---|---|---|
| **Qué hace** | **Escribe** el albarán en el ERP Externo | **Sólo lee**: confronta el payload con la fila almacenada |
| **Efecto** | Avanza contadores, crea la fila | Ninguno: ni escribe, ni avanza contadores, ni toca el estado de facturación |
| **Respuesta** | El albarán rehidratado (ADR-035) | El **informe de discrepancias** |

### 0.1 Mapa de la documentación de `sales/note`

| Artefacto | Foco |
|---|---|
| [`sales-note-domain-design.md`](sales-note-domain-design.md) | Documento integral del subdominio |
| [`sales-note-aggregate-root-spec.md`](sales-note-aggregate-root-spec.md) | Especificación normativa de la raíz del agregado |
| [`sales-note-postman-payloads.md`](sales-note-postman-payloads.md) | Payloads de **sincronización**: los cinco `LineRole` y las invariantes de jerarquía |
| **`sales-note-audit-postman-payloads.md`** (este fichero) | Payloads de **auditoría**: unitario y por lotes, con sus respuestas observadas |
| [ADR-040](../../../architecture/adr/ADR-040-auditoria-consistencia-albaran-venta-wingest.md) | La decisión: dos endpoints, comparación por columna, vocabulario de discrepancias |

### 0.2 El contrato de la auditoría, en cinco reglas

1. **El cuerpo unitario es el `SalesNoteDto` completo**, exactamente el mismo contrato que
   `/sync`: sin el payload de Datom no hay contra qué comparar (el bridge es sin estado, ADR-001).
2. **El cuerpo por lotes es `{from, to, notes}`**: un rango de fechas **y** la lista de albaranes
   que Datom ha enviado. El rango es lo que permite encontrar las notas que el ERP tiene y Datom
   no envió.
3. **Los dos rangos de fechas no usan el mismo formato**: el rango del lote es ISO (`yyyy-MM-dd`,
   `LocalDate`) y las fechas del albarán son `dd-MM-yyyy` (`Date.FORMAT`).
4. **La respuesta es siempre `200`**, tenga o no discrepancias: un informe con diferencias es un
   informe correcto. `400`/`422` son para un payload inválido, no para un documento incoherente.
5. **La auditoría es de sólo lectura**: no borra nada, no avanza ningún contador y no modifica el
   estado de facturación de la nota.

### 0.3 El vocabulario de las discrepancias

| Código | Ámbito | Severidad | Qué significa |
|---|---|---|---|
| `NOTE_MISSING_IN_ERP` | cabecera | `ERROR` | Datom envió la nota y el ERP **no** la tiene |
| `NOTE_UNEXPECTED_IN_ERP` | cabecera | `WARNING` | El ERP tiene la nota y Datom **no** la envió (puede ser de otro canal) |
| `LINE_MISSING_IN_ERP` | línea | `ERROR` | Datom envió la línea y el ERP no la tiene |
| `LINE_UNEXPECTED_IN_ERP` | línea | `ERROR` | El ERP tiene la línea y Datom no la envió |
| `HEADER_FIELD_MISMATCH` | cabecera | `ERROR` | La columna comparada de la cabecera difiere |
| `LINE_FIELD_MISMATCH` | línea | `ERROR` | La columna comparada de la línea difiere |

El `field` es la **clave semántica** de la columna comparada (`TOTAL_AMOUNT`, `lines[3].UNIT_PRICE`),
no el nombre del campo del JSON ni el nombre de la columna física del ERP: la auditoría compara
columnas, no agregados (ADR-040 §2.4 y §6.1). La columna física de Wingest (`TOTFAC`,
`PREVEN`…) se traduce en el adaptador de cada módulo y no viaja en el contrato.

---

## 1. Cómo ejecutar las pruebas

### 1.1 Arranque

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app spring-boot:run
```

El perfil activo es `test`: **H2 en memoria** con el seed de `data.sql`, así que el cliente `205`,
la forma de pago `Recibo a la Vista` y los artículos del catálogo existen de verdad.

| Cabecera | Valor |
|---|---|
| `Content-Type` | `application/json` |
| `Authorization` | `Bearer <erp.security.token>` — en el perfil `test`, `local-dev-token-change-me` |

### 1.2 El script (la vía recomendada)

```bash
scripts/seed-and-test-sales-audit.sh
```

El script **siembra** los tres albaranes del catálogo, lanza **las cinco auditorías** de este
documento y **no borra nada**: al terminar, los albaranes `9101`, `9103` y `9105` siguen en la base
de datos de la aplicación en marcha, listos para seguir probando desde Postman.

| Variable | Por defecto | Para qué |
|---|---|---|
| `BASE_URL` | sondea `http://localhost:8086` y luego `http://localhost:8080` | URL base del bridge (el perfil `test` escucha en el **8086**) |
| `ERP_TOKEN` | `local-dev-token-change-me` | Token Bearer de la API |

```bash
BASE_URL=http://localhost:8080 ERP_TOKEN=mi-token scripts/seed-and-test-sales-audit.sh
```

> **Los datos viven en la memoria de la aplicación.** Con el perfil `test` la base de datos es un
> H2 en memoria: los albaranes sembrados desaparecen cuando la aplicación se para. Para datos
> persistentes hay que apuntar el perfil a SQL Server.

### 1.3 A mano (curl o Postman)

```bash
curl -s -X POST "http://localhost:8086/api/sales-notes/audit" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @scripts/sales-audit/payloads/note-9101.json
```

Los payloads de este documento están también, en JSON, en
[`scripts/sales-audit/payloads/`](../../../scripts/sales-audit/payloads/) y los que se generan
mutando los de base, en [`scripts/sales-audit/build-payloads.py`](../../../scripts/sales-audit/build-payloads.py).

---

## 2. Los albaranes base

Los tres albaranes que se siembran salen **verbatim** del catálogo de sincronización, de modo que
la auditoría compara documentos que ya se han verificado contra el endpoint de escritura.

| Albarán | Caso del catálogo | Roles de línea | Qué aporta a la auditoría |
|---|---|---|---|
| `9101` | **A** | `STANDALONE` | Cabecera simple, 2 líneas — el caso de la **cabecera discrepante** |
| `9103` | **C** | `PACK_HEADER`, `PACK_COMPONENT`, `WORKSHOP_EXTENSION` | 5 líneas, una de taller — el caso de la **línea discrepante** |
| `9105` | **E** | los **cinco** roles | 7 líneas — el caso del **albarán que el ERP tiene y Datom no envía** |

Los tres se emiten el `03-11-2026`, así que el rango `2026-11-01 .. 2026-11-30` los cubre a todos.

---

## 3. Auditoría unitaria — `POST /api/sales-notes/audit`

### 3.1 Caso idéntico — el albarán concuerda con el ERP

El payload es **exactamente** el que se sembró (`note-9101.json`).

```json
{
  "exercise": 2026,
  "series": "MAIN",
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
        "vatType": "STANDARD",
        "rate": 21.0
      }
    ]
  },
  "totals": {
    "taxableBase": 1215.0,
    "taxAmount": 255.15,
    "withholdingAmount": 0.0,
    "total": 1470.15,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 21.0,
        "taxableBase": 1215.0,
        "taxAmount": 255.15,
        "totalAmount": 1470.15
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
    "packageCount": 1,
    "weight": 6.62,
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
    "exchangeRate": 1.0
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.5,
      "quantity": 1.0,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.0,
        "unitPrice": 1200.0,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.0
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.12,
      "quantity": 1.0,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.0,
        "unitPrice": 15.0,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 21.0
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

**Respuesta observada (`200`):**

```json
{
  "documentKey": "26/009101",
  "discrepancies": []
}
```

`discrepancies` vacía significa que **cada columna comparable del albarán que Datom envía coincide
con la fila almacenada**: cabecera (`TOTAL_AMOUNT`, `TAX_BASE_1`, `TAX_AMOUNT_1`, `TAX_RATE_1`…), líneas
(`UNIT_PRICE`, `ORDERED_QUANTITY`, `LINE_SUBTOTAL`, `LINE_NET_AMOUNT`…) y metadatos (`ISSUE_DATE`,
`SERIAL_NUMBERS`, `LINE_COMMENT`…).

### 3.2 Caso con discrepancia — la cabecera dice otra cosa

La mutación es **de cabecera**: el albarán declara un IVA del **20 %** en lugar del 21 %.

```json
{
  "exercise": 2026,
  "series": "MAIN",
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
        "vatType": "STANDARD",
        "rate": 20.0
      }
    ]
  },
  "totals": {
    "taxableBase": 1215.0,
    "taxAmount": 243.0,
    "withholdingAmount": 0.0,
    "total": 1458.0,
    "breakdown": [
      {
        "vatType": "STANDARD",
        "percentage": 20.0,
        "taxableBase": 1215.0,
        "taxAmount": 243.0,
        "totalAmount": 1458.0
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
    "packageCount": 1,
    "weight": 6.62,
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
    "exchangeRate": 1.0
  },
  "lines": [
    {
      "hierarchy": {
        "lineNumber": 1,
        "role": "STANDALONE"
      },
      "sku": "HP00156",
      "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
      "weight": 6.5,
      "quantity": 1.0,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 800.0,
        "unitPrice": 1200.0,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 20.0
      },
      "serialNumbers": [
        "HP8000ELITE-8X2R51"
      ]
    },
    {
      "hierarchy": {
        "lineNumber": 2,
        "role": "STANDALONE"
      },
      "sku": "RATUSB",
      "description": "Ratón USB Reacondicionado",
      "weight": 0.12,
      "quantity": 1.0,
      "warranty": {
        "type": "STANDARD",
        "days": 365
      },
      "pricing": {
        "unitCost": 5.0,
        "unitPrice": 15.0,
        "discount": {
          "kind": "NONE"
        }
      },
      "taxInfo": {
        "vatType": "STANDARD",
        "vatRate": 20.0
      },
      "serialNumbers": [
        "RAT-5LD73M"
      ]
    }
  ]
}
```

**Respuesta observada (`200`):**

```json
{
  "documentKey": "26/009101",
  "discrepancies": [
    {
      "documentKey": "26/009101",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TAX_RATE_1",
      "expectedValue": "20.000",
      "actualValue": "21.000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/009101",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TAX_AMOUNT_1",
      "expectedValue": "243.000000",
      "actualValue": "255.150000",
      "severity": "ERROR"
    },
    {
      "documentKey": "26/009101",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "HEADER_FIELD_MISMATCH",
      "field": "TOTAL_AMOUNT",
      "expectedValue": "1458.000000",
      "actualValue": "1470.150000",
      "severity": "ERROR"
    }
  ]
}
```

| Columna | Esperado (Datom) | Real (ERP) | Por qué difiere |
|---|---|---|---|
| `TAX_RATE_1` | `20.000` | `21.000` | El tipo de IVA de la cabecera es 20 % en vez de 21 % |
| `TAX_AMOUNT_1` | `243.000000` | `255.150000` | El importe del IVA es el 20 % de `1215.00` y no el 21 % |
| `TOTAL_AMOUNT` | `1458.000000` | `1470.150000` | **El total de la cabecera** es la base + el IVA |

> **Por qué la mutación toca también los totales.** El dominio rechaza un albarán cuya base
> imponible no cuadre con la suma de los importes de sus líneas, y cuyo total no sea
> `base + IVA − retención`. Una cabecera que dice "20 %" es un documento **coherente**: su IVA y su
> total se recalculan. Por eso la mutación cambia tres columnas a la vez y por eso la auditoría
> devuelve **tres** discrepancias y no una. Una auditoría que devolviera una sola
> `HEADER_FIELD_MISMATCH` por una cabecera sería un informe *menos* útil, no más.

### 3.3 Caso adicional — la nota no está en el ERP

Auditar un albarán **que nunca se ha sincronizado** no es un error: es un informe con
`NOTE_MISSING_IN_ERP`. Para reproducirlo, se toma un payload sembrado y se cambia su `number` por
uno que no existe (aquí, `9105` → `9999`):

```bash
# el mismo payload de note-9105.json con "number": 9999
curl -s -X POST "http://localhost:8086/api/sales-notes/audit" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer local-dev-token-change-me" \
  --data-binary @note-9999.json
```

**Respuesta observada (`200`):**

```json
{
  "documentKey": "26/009999",
  "discrepancies": [
    {
      "documentKey": "26/009999",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "NOTE_MISSING_IN_ERP",
      "field": null,
      "expectedValue": null,
      "actualValue": null,
      "severity": "ERROR"
    }
  ]
}
```

> La nota **no comparable** no es la que falta: la clave `26/009999` se construye con el mismo
> identificador que usa el ERP, así que el informe dice exactamente qué documento no está. Con el
> script completo los tres albaranes **sí** están en la base de datos, porque el script los siembra.

---

## 4. Auditoría por lotes — `POST /api/sales-notes/audit/batch`

### 4.1 Camino feliz — el lote entero concuerda

Rango `2026-11-01 .. 2026-11-30` (cubre la fecha de emisión `03-11-2026` de los tres albaranes) y
los **tres albaranes idénticos** a los sembrados.

```json
{
  "from": "2026-11-01",
  "to": "2026-11-30",
  "notes": [
    {
      "exercise": 2026,
      "series": "MAIN",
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
            "vatType": "STANDARD",
            "rate": 21.0
          }
        ]
      },
      "totals": {
        "taxableBase": 1215.0,
        "taxAmount": 255.15,
        "withholdingAmount": 0.0,
        "total": 1470.15,
        "breakdown": [
          {
            "vatType": "STANDARD",
            "percentage": 21.0,
            "taxableBase": 1215.0,
            "taxAmount": 255.15,
            "totalAmount": 1470.15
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
        "packageCount": 1,
        "weight": 6.62,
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
        "exchangeRate": 1.0
      },
      "lines": [
        {
          "hierarchy": {
            "lineNumber": 1,
            "role": "STANDALONE"
          },
          "sku": "HP00156",
          "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
          "weight": 6.5,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 800.0,
            "unitPrice": 1200.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "HP8000ELITE-8X2R51"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 2,
            "role": "STANDALONE"
          },
          "sku": "RATUSB",
          "description": "Ratón USB Reacondicionado",
          "weight": 0.12,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 5.0,
            "unitPrice": 15.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "RAT-5LD73M"
          ]
        }
      ]
    },
    {
      "exercise": 2026,
      "series": "MAIN",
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
            "vatType": "STANDARD",
            "rate": 21.0
          }
        ]
      },
      "totals": {
        "taxableBase": 1300.0,
        "taxAmount": 273.0,
        "withholdingAmount": 0.0,
        "total": 1573.0,
        "breakdown": [
          {
            "vatType": "STANDARD",
            "percentage": 21.0,
            "taxableBase": 1300.0,
            "taxAmount": 273.0,
            "totalAmount": 1573.0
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
        "packageCount": 1,
        "weight": 7.07,
        "tracking": {
          "code": "TRK-9103",
          "url": "https://tracking.example.com/9103"
        },
        "freightCost": null
      },
      "observations": {
        "publicObservations": "Kit con cambio de disco en el ordenador",
        "internalObservations": "C · PACK + WORKSHOP_EXTENSION"
      },
      "currency": {
        "currency": "EUR",
        "exchangeRate": 1.0
      },
      "lines": [
        {
          "hierarchy": {
            "lineNumber": 1,
            "role": "PACK_HEADER"
          },
          "sku": "HP00124",
          "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
          "weight": 7.07,
          "quantity": 1.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 0.0,
            "unitPrice": 0.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 2,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": true
          },
          "sku": "HP00156",
          "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
          "weight": 6.5,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 800.0,
            "unitPrice": 1200.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "HP8000ELITE-8X2R51"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 3,
            "role": "WORKSHOP_EXTENSION",
            "parentLineNumber": 2
          },
          "sku": "AMP00014",
          "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
          "weight": 0.0,
          "quantity": 1.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 20.0,
            "unitPrice": 60.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 4,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": false
          },
          "sku": "TECUSB",
          "description": "Teclado USB Reacondicionado",
          "weight": 0.45,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 8.0,
            "unitPrice": 25.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "TEC-9WQ22Z"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 5,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": false
          },
          "sku": "RATUSB",
          "description": "Ratón USB Reacondicionado",
          "weight": 0.12,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 5.0,
            "unitPrice": 15.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "RAT-5LD73M"
          ]
        }
      ]
    },
    {
      "exercise": 2026,
      "series": "MAIN",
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
            "vatType": "STANDARD",
            "rate": 21.0
          }
        ]
      },
      "totals": {
        "taxableBase": 2240.0,
        "taxAmount": 470.4,
        "withholdingAmount": 0.0,
        "total": 2710.4,
        "breakdown": [
          {
            "vatType": "STANDARD",
            "percentage": 21.0,
            "taxableBase": 2240.0,
            "taxAmount": 470.4,
            "totalAmount": 2710.4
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
        "weight": 8.67,
        "tracking": {
          "code": "TRK-9105",
          "url": "https://tracking.example.com/9105"
        },
        "freightCost": null
      },
      "observations": {
        "publicObservations": "Portátil con garantía extendida y kit con cambio de disco",
        "internalObservations": "E · los cinco roles"
      },
      "currency": {
        "currency": "EUR",
        "exchangeRate": 1.0
      },
      "lines": [
        {
          "hierarchy": {
            "lineNumber": 1,
            "role": "STANDALONE"
          },
          "sku": "HP01624",
          "description": "Portátil HP EliteBook 840 G4-Bateria Nueva Reacondicionado",
          "weight": 1.6,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 600.0,
            "unitPrice": 850.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "ELITE840G4-7FV19D"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 2,
            "role": "WARRANTY_EXTENSION",
            "parentLineNumber": 1
          },
          "sku": "AMP00025",
          "description": "Extensión Garantía a 2 años",
          "weight": 0.0,
          "quantity": 1.0,
          "warranty": {
            "type": "EXTENDED",
            "days": 730
          },
          "pricing": {
            "unitCost": 10.0,
            "unitPrice": 90.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 3,
            "role": "PACK_HEADER"
          },
          "sku": "HP00124",
          "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
          "weight": 7.07,
          "quantity": 1.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 0.0,
            "unitPrice": 0.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 4,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 3,
            "mainComponent": true
          },
          "sku": "HP00156",
          "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
          "weight": 6.5,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 800.0,
            "unitPrice": 1200.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "HP8000ELITE-8X2R51"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 5,
            "role": "WORKSHOP_EXTENSION",
            "parentLineNumber": 4
          },
          "sku": "AMP00014",
          "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
          "weight": 0.0,
          "quantity": 1.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 20.0,
            "unitPrice": 60.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 6,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 3,
            "mainComponent": false
          },
          "sku": "TECUSB",
          "description": "Teclado USB Reacondicionado",
          "weight": 0.45,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 8.0,
            "unitPrice": 25.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "TEC-9WQ22Z"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 7,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 3,
            "mainComponent": false
          },
          "sku": "RATUSB",
          "description": "Ratón USB Reacondicionado",
          "weight": 0.12,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 5.0,
            "unitPrice": 15.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "RAT-5LD73M"
          ]
        }
      ]
    }
  ]
}
```

**Respuesta observada (`200`):**

```json
{
  "from": "2026-11-01",
  "to": "2026-11-30",
  "results": [
    {
      "documentKey": "26/009101",
      "discrepancies": []
    },
    {
      "documentKey": "26/009103",
      "discrepancies": []
    },
    {
      "documentKey": "26/009105",
      "discrepancies": []
    }
  ],
  "unexpectedInErp": []
}
```

Tres informes vacíos y `unexpectedInErp` vacío: en la ventana de fechas **todo lo que hay en el
ERP es lo que Datom envió**.

### 4.2 Camino con discrepancias — cabecera, línea y albarán de más

Mismo rango, pero con el `notes` **mutado**: la cabecera del `9101` con el 20 % de IVA (§3.2), la
línea 3 del `9103` con otro precio y otra cantidad, y **el `9105` omitido** del listado.

```json
{
  "from": "2026-11-01",
  "to": "2026-11-30",
  "notes": [
    {
      "exercise": 2026,
      "series": "MAIN",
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
            "vatType": "STANDARD",
            "rate": 20.0
          }
        ]
      },
      "totals": {
        "taxableBase": 1215.0,
        "taxAmount": 243.0,
        "withholdingAmount": 0.0,
        "total": 1458.0,
        "breakdown": [
          {
            "vatType": "STANDARD",
            "percentage": 20.0,
            "taxableBase": 1215.0,
            "taxAmount": 243.0,
            "totalAmount": 1458.0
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
        "packageCount": 1,
        "weight": 6.62,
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
        "exchangeRate": 1.0
      },
      "lines": [
        {
          "hierarchy": {
            "lineNumber": 1,
            "role": "STANDALONE"
          },
          "sku": "HP00156",
          "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
          "weight": 6.5,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 800.0,
            "unitPrice": 1200.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 20.0
          },
          "serialNumbers": [
            "HP8000ELITE-8X2R51"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 2,
            "role": "STANDALONE"
          },
          "sku": "RATUSB",
          "description": "Ratón USB Reacondicionado",
          "weight": 0.12,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 5.0,
            "unitPrice": 15.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 20.0
          },
          "serialNumbers": [
            "RAT-5LD73M"
          ]
        }
      ]
    },
    {
      "exercise": 2026,
      "series": "MAIN",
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
            "vatType": "STANDARD",
            "rate": 21.0
          }
        ]
      },
      "totals": {
        "taxableBase": 1380.0,
        "taxAmount": 289.8,
        "withholdingAmount": 0.0,
        "total": 1669.8,
        "breakdown": [
          {
            "vatType": "STANDARD",
            "percentage": 21.0,
            "taxableBase": 1380.0,
            "taxAmount": 289.8,
            "totalAmount": 1669.8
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
        "packageCount": 1,
        "weight": 7.07,
        "tracking": {
          "code": "TRK-9103",
          "url": "https://tracking.example.com/9103"
        },
        "freightCost": null
      },
      "observations": {
        "publicObservations": "Kit con cambio de disco en el ordenador",
        "internalObservations": "C · PACK + WORKSHOP_EXTENSION"
      },
      "currency": {
        "currency": "EUR",
        "exchangeRate": 1.0
      },
      "lines": [
        {
          "hierarchy": {
            "lineNumber": 1,
            "role": "PACK_HEADER"
          },
          "sku": "HP00124",
          "description": "KIT ORDENADOR HP 8300 + TECLADO Y RATÓN USB",
          "weight": 7.07,
          "quantity": 1.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 0.0,
            "unitPrice": 0.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 2,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": true
          },
          "sku": "HP00156",
          "description": "Ordenador HP 8000 Elite USDT Reacondicionado",
          "weight": 6.5,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 800.0,
            "unitPrice": 1200.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "HP8000ELITE-8X2R51"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 3,
            "role": "WORKSHOP_EXTENSION",
            "parentLineNumber": 2
          },
          "sku": "AMP00014",
          "description": "Cambio a Disco SSD 480 Gb. Reacondicionado",
          "weight": 0.0,
          "quantity": 2.0,
          "warranty": {
            "type": "NONE",
            "days": 0
          },
          "pricing": {
            "unitCost": 20.0,
            "unitPrice": 70.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          }
        },
        {
          "hierarchy": {
            "lineNumber": 4,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": false
          },
          "sku": "TECUSB",
          "description": "Teclado USB Reacondicionado",
          "weight": 0.45,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 8.0,
            "unitPrice": 25.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "TEC-9WQ22Z"
          ]
        },
        {
          "hierarchy": {
            "lineNumber": 5,
            "role": "PACK_COMPONENT",
            "parentLineNumber": 1,
            "mainComponent": false
          },
          "sku": "RATUSB",
          "description": "Ratón USB Reacondicionado",
          "weight": 0.12,
          "quantity": 1.0,
          "warranty": {
            "type": "STANDARD",
            "days": 365
          },
          "pricing": {
            "unitCost": 5.0,
            "unitPrice": 15.0,
            "discount": {
              "kind": "NONE"
            }
          },
          "taxInfo": {
            "vatType": "STANDARD",
            "vatRate": 21.0
          },
          "serialNumbers": [
            "RAT-5LD73M"
          ]
        }
      ]
    }
  ]
}
```

**Respuesta observada (`200`):**

```json
{
  "from": "2026-11-01",
  "to": "2026-11-30",
  "results": [
    {
      "documentKey": "26/009101",
      "discrepancies": [
        {
          "documentKey": "26/009101",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_RATE_1",
          "expectedValue": "20.000",
          "actualValue": "21.000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009101",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_AMOUNT_1",
          "expectedValue": "243.000000",
          "actualValue": "255.150000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009101",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TOTAL_AMOUNT",
          "expectedValue": "1458.000000",
          "actualValue": "1470.150000",
          "severity": "ERROR"
        }
      ]
    },
    {
      "documentKey": "26/009103",
      "discrepancies": [
        {
          "documentKey": "26/009103",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_BASE_1",
          "expectedValue": "1380.000000",
          "actualValue": "1300.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TAX_AMOUNT_1",
          "expectedValue": "289.800000",
          "actualValue": "273.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "HEADER",
          "lineNumber": null,
          "code": "HEADER_FIELD_MISMATCH",
          "field": "TOTAL_AMOUNT",
          "expectedValue": "1669.800000",
          "actualValue": "1573.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "LINE",
          "lineNumber": 3,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[3].ORDERED_QUANTITY",
          "expectedValue": "2.000000",
          "actualValue": "1.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "LINE",
          "lineNumber": 3,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[3].UNIT_PRICE",
          "expectedValue": "70.000000",
          "actualValue": "60.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "LINE",
          "lineNumber": 3,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[3].LINE_SUBTOTAL",
          "expectedValue": "140.000000",
          "actualValue": "60.000000",
          "severity": "ERROR"
        },
        {
          "documentKey": "26/009103",
          "scope": "LINE",
          "lineNumber": 3,
          "code": "LINE_FIELD_MISMATCH",
          "field": "lines[3].LINE_NET_AMOUNT",
          "expectedValue": "140.000000",
          "actualValue": "60.000000",
          "severity": "ERROR"
        }
      ]
    }
  ],
  "unexpectedInErp": [
    {
      "documentKey": "26/009105",
      "scope": "HEADER",
      "lineNumber": null,
      "code": "NOTE_UNEXPECTED_IN_ERP",
      "field": null,
      "expectedValue": null,
      "actualValue": null,
      "severity": "WARNING"
    }
  ]
}
```

Qué está marcando cada discrepancia:

| Documento | Ámbito | Columna | Esperado | Real | Por qué |
|---|---|---|---|---|---|
| `26/009101` | cabecera | `TAX_RATE_1` | `20.000` | `21.000` | Tipo de IVA distinto |
| `26/009101` | cabecera | `TAX_AMOUNT_1` | `243.000000` | `255.150000` | Importe del IVA distinto |
| `26/009101` | cabecera | `TOTAL_AMOUNT` | `1458.000000` | `1470.150000` | **Total de cabecera** distinto |
| `26/009103` | cabecera | `TAX_BASE_1` | `1380.000000` | `1300.000000` | La base imponible arrastra el cambio de la línea |
| `26/009103` | cabecera | `TAX_AMOUNT_1` | `289.800000` | `273.000000` | El IVA arrastra el cambio de la base |
| `26/009103` | cabecera | `TOTAL_AMOUNT` | `1669.800000` | `1573.000000` | El total arrastra el cambio de la base |
| `26/009103` | línea 3 | `lines[3].ORDERED_QUANTITY` | `2.000000` | `1.000000` | **Cantidad** de la línea distinta |
| `26/009103` | línea 3 | `lines[3].UNIT_PRICE` | `70.000000` | `60.000000` | **Precio** de la línea distinto |
| `26/009103` | línea 3 | `lines[3].LINE_SUBTOTAL` | `140.000000` | `60.000000` | Importe de la línea (`precio × cantidad`) distinto |
| `26/009103` | línea 3 | `lines[3].LINE_NET_AMOUNT` | `140.000000` | `60.000000` | Neto de la línea distinto |
| `26/009105` | cabecera | — | — | — | **`NOTE_UNEXPECTED_IN_ERP`** (`WARNING`): el ERP lo tiene y Datom no lo envió |

> **La mutación de una línea fuerza la de la cabecera.** La línea 3 del `9103` es la ampliación de
> taller `AMP00014`; con precio `70.00` y cantidad `2.000` su importe pasa de `60.00` a `140.00`,
> así que la base imponible del albarán pasa de `1300.00` a `1380.00` y el total de `1573.00` a
> `1669.80`. Es lo mismo que §3.2: el documento mutado es **coherente**, y la auditoría dice
> exactamente en qué columnas el ERP discrepa.

> **Por qué `NOTE_UNEXPECTED_IN_ERP` es `WARNING` y no `ERROR`.** Una nota que Datom no envió puede
> haberse creado en Wingest por otro canal: no es un error del bridge, es una diferencia de
> inventario entre las dos aplicaciones. Por eso vive en `unexpectedInErp`, **fuera** de los
> informes por albarán, y no en `discrepancies` (ADR-040 §2.7 y §2.11).

### 4.3 La forma de la respuesta por lotes

| Campo | Qué es |
|---|---|
| `from` / `to` | El rango auditado, tal y como llegó |
| `results` | **Un informe por albarán enviado**, con la misma forma que el unitario |
| `unexpectedInErp` | Las notas que el ERP tiene en el rango y Datom no envió |

El informe por lotes **es la suma de los informes unitarios** más el paso de "notas de más": el
lote no reimplementa la comparación (ADR-040 §2.11).

---

## 5. Qué se puede hacer después, desde Postman

El script **deja los tres albaranes vivos** en la base de datos de la aplicación en marcha. A partir
de ahí, sin sembrar nada más:

| Prueba | Payload | Respuesta esperada |
|---|---|---|
| Auditar el `9101` sembrado | `note-9101.json` | `discrepancies: []` |
| Auditar el `9103` sembrado | `note-9103.json` | `discrepancias: []` |
| Auditar el `9105` sembrado | `note-9105.json` | `discrepancias: []` |
| Auditar el `9101` mutado | `audit-9101-header.json` | 3 `HEADER_FIELD_MISMATCH` (`TAX_RATE_1`, `TAX_AMOUNT_1`, `TOTAL_AMOUNT`) |
| Auditar el `9103` mutado | `audit-9103-line.json` | 4 `LINE_FIELD_MISMATCH` + 3 `HEADER_FIELD_MISMATCH` |
| Auditar un albarán inexistente | `note-9105.json` con `number: 9999` | `NOTE_MISSING_IN_ERP` |
| Lote con el `9105` omitido | `batch-mutated.json` | `unexpectedInErp` con `26/009105` |
| Borrar un albarán y reauditarlo | `DELETE /api/sales-notes/{exercise}/{number}` (RF-7c) | `NOTE_MISSING_IN_ERP` |

Ojo con el borrado: `DELETE` sí **elimina** la fila, y a partir de ahí el albarán desaparece de la
base de datos y de la ventana del lote. El script no borra nada; ese borrado es una decisión
manual.

---

## 6. Detalles del entorno que conviene no olvidar

| Detalle | Valor |
|---|---|
| Puerto | El perfil `test` escucha en el **8086** (`app/src/main/resources/application-test.yml`). El script sondea el 8086 y el 8080, y `BASE_URL` lo fija |
| Token | `local-dev-token-change-me` (`erp.security.token`) |
| Base de datos | H2 **en memoria** con `ddl-auto: create-drop`: al parar la aplicación, los albaranes sembrados desaparecen |
| Contador `IDVENTA` | La auditoría **no lo avanza**: el lado esperado se construye con un identificador ficticio y esa columna no se compara |
| `SERFAC` | La serie de facturación es un **atributo**, nunca parte de la identidad: no aparece en el informe |
| `EJEFAC` / `NUMFAC` | Los pone Wingest al facturar: **nunca** se comparan (ADR-025) |
