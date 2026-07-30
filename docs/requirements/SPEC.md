# ERP

## Propósito

ERP es un servicio que actúa como puente unidireccional entre el ERP interno (Datom) y el ERP externo.

**Datom** es el ERP que gestiona toda la información operacional del negocio: clientes, proveedores, productos, albaranes de venta y compra, entregas a cuenta. Es el sistema fuente de verdad.

**ERP Externo** es el sistema encargado de la facturación, generación de recibos y contabilidad. No gestiona stock ni estadísticas.

La sincronización fluye siempre desde Datom hacia el ERP externo. Datom es quien inicia todas las llamadas: envía datos para sincronizar, solicita información (ej: listado de facturas, PDFs) y consulta estados. El ERP no realiza llamadas a Datom ni escribe en Datom; se limita a procesar las solicitudes de Datom y devolver respuestas (datos o errores).

Para poder facturar en el ERP externo, es necesario tener sincronizados previamente: clientes, proveedores y productos.

Cada albarán enviado desde Datom permanece en estado "pendiente de facturar" hasta que se confirma la sincronización. El estado de los albaranes (facturado/no facturado) se controla desde Datom. Antes de facturar, Datom verifica que los albaranes en ambos sistemas coincidan.

**Entidades a sincronizar:**
- Productos: Productos
- Ventas: Clientes, Albaranes Ventas
- Compras: Proveedores, Albaranes Compra
- Entregas a Cuenta: Entregas a Cuenta de Ventas, Entregas a Cuenta de Compras

**Orden de Sincronización**

La sincronización debe respetar un orden lógico: primero se sincronizan las entidades independientes (Clientes, Proveedores, Productos), y después las entidades con dependencias (Albaranes, Entregas a Cuenta). Si un Albarán referencia un Producto o Cliente que aún no existe en el ERP Externo, la sincronización fallará y el error se detectará en la validación masiva.

**Tablas Auxiliares (Formas de Pago, Regímenes de IVA)**

Las tablas auxiliares no se sincronizan con el ERP externo. Se gestionan mediante un mapeo técnico al guardar Cliente, Proveedor, Albarán u otra entidad en el ERP externo. Por ejemplo, una forma de pago "Recibo 30 días" en Datom se mapeará al identificador correspondiente en el ERP externo.

**Comunicación con el ERP Externo**

ERP se comunica con el ERP Externo mediante llamadas Api-Rest con autenticación. Datom y ERP están en el mismo dominio, por lo que la comunicación entre ellos no requiere autenticación adicional.

**Control de Sincronización**

Es crítico mantener el estado de sincronización de cada documento. Antes de facturar, Datom verifica que los datos coincidan con los del ERP externo. Si hay discrepancias (ej: importe diferente), se debe notificar antes de proceder.

El estado de sincronización se gestiona en Datom:
- **"Pendiente"** / Motivo: "Pendiente de sincronizar" → estado inicial, no se ha intentado sincronizar
- **"Pendiente Validación"** / Motivo: detalle del error de validación → se intentó sincronizar pero falló por datos (ej: forma de pago no encontrada)
- **"Error"** / Motivo: detalle del error técnico → fallo grave (timeout, ERP Externo caído)
- **"Sincronizado"** / Motivo: fecha y hora → sincronización exitosa

Datom nunca recibe eventos del ERP externo. Si el ERP externo modifica un documento, Datom no lo sabe. Por eso es fundamental verificar la coincidencia de datos antes de facturar.

## Actores

### Datom

Sistema fuente de verdad. Único consumidor del servicio ERP. Inicia todas las sincronizaciones y consultas. Datom puede:

- Sincronizar entidades (clientes, proveedores, albaranes, entregas a cuenta)
- Consultar facturas en el ERP externo
- Solicitar facturas en PDF
- Gestionar entregas a cuenta

### Sistema

Actor técnico que representa la lógica automatizada del servicio ERP. El Sistema es responsable de:

- Validar que un albarán no esté ya facturado antes de sincronizar
- Validar que los datos a sincronizar sean consistentes
- Detectar y notificar discrepancias entre Datom y ERP externo
- Gestionar el control de sincronización
- Enviar notificaciones de errores de sincronización

## Glosario

- **ERP**: Servicio puente entre Datom y el ERP externo
- **Datom**: Sistema fuente de verdad, gestiona la información operacional
- **ERP Externo**: Sistema de facturación, recibos y contabilidad
- **Cliente**: Entidad a sincronizar con el ERP externo
- **Proveedor**: Entidad a sincronizar con el ERP externo
- **Producto**: Entidad a sincronizar con el ERP externo
- **Albarán Venta**: Documento de venta a sincronizar
- **Albarán Compra**: Documento de compra a sincronizar
- **Entrega a Cuenta Venta**: Cobro anticipado de un cliente en cuenta de una futura venta
- **Entrega a Cuenta Compra**: Pago anticipado a un proveedor en cuenta de una futura compra
- **Estado Sincronización**: Estado que indica si una entidad está sincronizada
- **Factura**: Documento fiscal generado en el ERP externo

## Puntos de Duda o Ambigüedades

### 1. Gestión de Errores de Sincronización

**Descripción:** No se ha definido qué ocurre cuando la sincronización con el ERP Externo falla por error técnico (timeout, ERP no responde). Tampoco se ha definido si el ERP debe reintentar automáticamente las sincronizaciones fallidas.

**Impacto:** Esta decisión afecta a:
- La resiliencia del sistema ante caídas temporales del ERP Externo
- El volumen de registros en estado "Error" o "Pendiente Validación"
- La carga sobre el ERP Externo cuando se recupera tras una caída

**Estados de error definidos:**
- "Pendiente Validación": error de datos (ej: forma de pago no encontrada)
- "Error": error técnico (ej: timeout, ERP caído)

**Opciones a considerar:**
- Reintentos automáticos con backoff exponencial para errores técnicos
- Sin reintentos automáticos; Datom decide cuándo reintentar (RF-11 Sincronización Masiva)
- Sistema híbrido: reintentos automáticos solo para errores técnicos, no para errores de validación

### 2. Criterios de Búsqueda de Facturas

**Descripción:** No se ha definido qué criterios de búsqueda están permitidos al consultar facturas (número de factura, fecha, cliente, etc.) ni si hay paginación o límite de resultados.

**Impacto:** Esta decisión afecta a:
- La precisión de los resultados devueltos al operario
- El rendimiento del servicio al consultar grandes volúmenes de facturas
- La experiencia de uso del operario en Datom

**Opciones a considerar:**
- Búsqueda por número de factura (criterio más común)
- Búsqueda por rango de fechas
- Búsqueda por cliente/proveedor
- Combinación de criterios
- Paginación con un número máximo de resultados

### 3. Identificación de Registros entre Sistemas

**Descripción:** No se ha definido cómo se identifica cada registro en ambos sistemas para poder vincularlos tras la sincronización.

**Impacto:** Esta decisión afecta a:
- La capacidad de localizar un registro en el ERP Externo tras sincronizarlo
- La correcta actualización y eliminación de registros sincronizados
- La detección de duplicados

**Opciones a considerar:**
- Uso de códigos únicos por entidad (ej: Cliente usa Código, Albarán usa Ejercicio+Número)
- Identificador generado por el ERP Externo tras la creación, almacenado en Datom
- Combinación de ambos: código interno de Datom + identificador externo

### 4. Modificación de Albaranes Facturados

**Descripción:** No se ha definido qué campos de un Albarán ya facturado se pueden modificar sin necesidad de sincronizar con el ERP Externo. Se sabe que cambios que NO alteran el total (ej: dirección de envío, notas, gastos de transporte no facturables al proveedor) podrían permitirse.

**Impacto:** Esta decisión afecta a:
- La lógica de validación previa a la sincronización de albaranes
- Las reglas de negocio en Datom para distinguir cambios "cosméticos" de cambios que afectan a la factura
- La experiencia del operario (poder corregir datos administrativos sin bloquear)

**Opciones a considerar:**
- Permitir cualquier cambio si el total no varía
- Whitelist explícita de campos modificables tras facturar (ej: dirección de envío, notas, gastos de transporte internos)
- No permitir ningún cambio tras facturar (forzar factura rectificativa)

### 5. Atomicidad en Eliminación entre Datom y ERP Externo

**Descripción:** Existe un problema de consistencia entre la eliminación local en Datom y la eliminación del registro en el ERP Externo. Si la eliminación falla en uno de los dos sistemas, los datos quedan inconsistentes.

**Impacto:** Esta decisión afecta a:
- La consistencia de datos entre Datom y el ERP Externo
- La complejidad del flujo de eliminación (validación previa + eliminación)
- La capacidad de recuperación ante fallos parciales (ej: caída de Datom entre dos operaciones)

**Opciones a considerar:**
- Eliminar primero en el ERP Externo vía ERP, y solo eliminar en Datom si la operación tiene éxito (riesgo: inconsistencia si Datom cae entre los dos pasos, resoluble con RF-11)
- Soft delete en ambos sistemas: marcar como eliminado, sincronizar marca, proceso de limpieza en background
- Implementar patrón Saga / Outbox para consistencia eventual
- Aceptar inconsistencia temporal y resolverla con RF-11 Sincronización Masiva

### 6. Sincronización de Entregas a Cuenta con Albaranes

**Descripción:** Cuando un albarán tiene entregas a cuenta asociadas, ambas se sincronizan en la misma operación. Esto requiere definir un orden de procesamiento y cómo manejar errores parciales (qué pasa si la entrega de cuenta se sincroniza pero el albarán falla).

**Impacto:** Esta decisión afecta a:
- La lógica de orquestación de Datom al sincronizar albaranes con entregas asociadas
- El manejo de errores parciales durante la sincronización compuesta
- La consistencia entre albarán y entrega de cuenta en el ERP Externo

**Opciones a considerar:**
- Sincronización conjunta atómica (ambas o ninguna)
- Sincronización secuencial con manejo de errores por separado
- Sincronización independiente y validación posterior

## Requisitos

> **Nota sobre el flujo de sincronización:** El ERP no escribe directamente en Datom. Cuando un requisito indica "actualizar el estado en Datom" o similar, el flujo real es: el ERP procesa la operación y devuelve una respuesta con el resultado (éxito o error, incluyendo motivo); Datom recibe esa respuesta y actualiza su propio estado de sincronización local. Esto aplica a todos los requisitos de sincronización (RF-4 a RF-10), eliminación (RF-4c, RF-5c, RF-6c, RF-7c, RF-8c) y punteo (RF-9b, RF-10b).

### RF-1: Búsqueda de Facturas de Venta

**Historia de Usuario:** Como Datom, quiero buscar facturas de venta en el ERP Externo usando criterios de búsqueda, para obtener información de facturación generada externamente.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom buscar facturas de venta usando criterios de búsqueda
2. CUANDO Datom proporcione criterios válidos, EL ERP DEBERÁ filtrar las facturas que coincidan
3. EL ERP DEBERÁ devolver al menos el nombre del Cliente, código de Cliente, número de factura, fecha de emisión y total en Euros
4. CUANDO no existan facturas que coincidan, EL ERP DEBERÁ devolver un mensaje indicando que no hay resultados

### RF-2: Búsqueda de Facturas de Compra

**Historia de Usuario:** Como Datom, quiero buscar facturas de compra en el ERP Externo usando criterios de búsqueda, para obtener información de facturación recibida.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom buscar facturas de compra usando criterios de búsqueda
2. CUANDO Datom proporcione criterios válidos, EL ERP DEBERÁ filtrar las facturas que coincidan
3. EL ERP DEBERÁ devolver al menos el nombre del Proveedor, código de Proveedor, número de factura, fecha de emisión y total en Euros
4. CUANDO no existan facturas que coincidan, EL ERP DEBERÁ devolver un mensaje indicando que no hay resultados

### RF-3: Solicitar Facturas de Venta en PDF

**Historia de Usuario:** Como Datom, quiero solicitar el PDF de una o varias facturas de venta al ERP Externo, para que el operario pueda consultarlas, imprimirlas o enviarlas por correo.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom solicitar el PDF de una o varias facturas de venta
2. CUANDO Datom proporcione una lista de identificadores de factura (Ejercicio+Número), EL ERP DEBERÁ obtener el PDF correspondiente a cada una
3. EL ERP DEBERÁ devolver un único PDF que contenga todas las facturas solicitadas
4. SI alguna factura no existe en el ERP Externo, EL ERP DEBERÁ notificar el error indicando los identificadores no encontrados

### RF-4: Sincronización de Clientes

**Historia de Usuario:** Como Sistema, necesito sincronizar los clientes de Datom con el ERP Externo, para que estén disponibles en el sistema de facturación.

#### Criterios de Aceptación

1. CUANDO Datom guarde o actualice un Cliente, EL ERP DEBERÁ sincronizarlo con el ERP Externo
2. EL ERP DEBERÁ buscar el Cliente en el ERP Externo por su Código; SI existe, EL ERP DEBERÁ actualizarlo; SI no existe, EL ERP DEBERÁ crearlo
3. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado del Cliente a "Sincronizado" con esta información
4. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado del Cliente según esta información

### RF-4b: Validar Eliminación de Cliente en ERP Externo

**Historia de Usuario:** Como Sistema, necesito validar si un cliente se puede eliminar del ERP Externo, antes de proceder a la eliminación.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom validar si un Cliente se puede eliminar en el ERP Externo
2. CUANDO Datom solicite la validación, EL ERP DEBERÁ comprobar si el Cliente tiene dependencias (Albaranes, Facturas, Entregas a Cuenta, etc.) en el ERP Externo
3. SI el Cliente no tiene dependencias, EL ERP DEBERÁ devolver respuesta positiva (OK)
4. SI el Cliente tiene dependencias, EL ERP DEBERÁ devolver error con el motivo
5. La validación de RF-4b es orientativa y previa; EL ERP DEBERÁ revalidar el estado en RF-4c antes de eliminar para prevenir condiciones de concurrencia

### RF-4c: Eliminar Cliente en ERP Externo

**Historia de Usuario:** Como Sistema, necesito eliminar un cliente del ERP Externo cuando Datom lo elimine, garantizando que no tenga dependencias entre la validación previa y la eliminación.

#### Criterios de Aceptación

1. CUANDO Datom elimine un Cliente, EL ERP DEBERÁ revalidar si tiene dependencias en el ERP Externo antes de proceder a eliminar
2. SI el Cliente tiene dependencias, EL ERP DEBERÁ devolver un error con el motivo; Datom NO DEBERÁ eliminar el Cliente localmente
3. SI el Cliente no tiene dependencias, EL ERP DEBERÁ eliminarlo del ERP Externo
4. SI la eliminación falla por otro motivo, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom NO DEBERÁ eliminar el Cliente localmente

### RF-5: Sincronización de Proveedores

**Historia de Usuario:** Como Sistema, necesito sincronizar los proveedores de Datom con el ERP Externo, para que estén disponibles en el sistema de facturación.

#### Criterios de Aceptación

1. CUANDO Datom guarde o actualice un Proveedor, EL ERP DEBERÁ sincronizarlo con el ERP Externo
2. EL ERP DEBERÁ buscar el Proveedor en el ERP Externo por su Código; SI existe, EL ERP DEBERÁ actualizarlo; SI no existe, EL ERP DEBERÁ crearlo
3. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado del Proveedor a "Sincronizado" con esta información
4. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado del Proveedor según esta información

### RF-5b: Validar Eliminación de Proveedor en ERP Externo

**Historia de Usuario:** Como Sistema, necesito validar si un proveedor se puede eliminar del ERP Externo, antes de proceder a la eliminación.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom validar si un Proveedor se puede eliminar en el ERP Externo
2. CUANDO Datom solicite la validación, EL ERP DEBERÁ comprobar si el Proveedor tiene dependencias (Albaranes, Facturas, Entregas a Cuenta, etc.) en el ERP Externo
3. SI el Proveedor no tiene dependencias, EL ERP DEBERÁ devolver respuesta positiva (OK)
4. SI el Proveedor tiene dependencias, EL ERP DEBERÁ devolver error con el motivo
5. La validación de RF-5b es orientativa y previa; EL ERP DEBERÁ revalidar el estado en RF-5c antes de eliminar para prevenir condiciones de concurrencia

### RF-5c: Eliminar Proveedor en ERP Externo

**Historia de Usuario:** Como Sistema, necesito eliminar un proveedor del ERP Externo cuando Datom lo elimine, garantizando que no tenga dependencias entre la validación previa y la eliminación.

#### Criterios de Aceptación

1. CUANDO Datom elimine un Proveedor, EL ERP DEBERÁ revalidar si tiene dependencias en el ERP Externo antes de proceder a eliminar
2. SI el Proveedor tiene dependencias, EL ERP DEBERÁ devolver un error con el motivo; Datom NO DEBERÁ eliminar el Proveedor localmente
3. SI el Proveedor no tiene dependencias, EL ERP DEBERÁ eliminarlo del ERP Externo
4. SI la eliminación falla por otro motivo, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom NO DEBERÁ eliminar el Proveedor localmente

### RF-6: Sincronización de Productos

**Historia de Usuario:** Como Sistema, necesito sincronizar los productos de Datom con el ERP Externo, para que estén disponibles en el sistema de facturación.

#### Criterios de Aceptación

1. CUANDO Datom guarde o actualice un Producto, EL ERP DEBERÁ sincronizarlo con el ERP Externo
2. EL ERP DEBERÁ buscar el Producto en el ERP Externo por su Código; SI existe, EL ERP DEBERÁ actualizarlo; SI no existe, EL ERP DEBERÁ crearlo
3. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado del Producto a "Sincronizado" con esta información
4. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado del Producto según esta información

### RF-6b: Validar Eliminación de Producto en ERP Externo

**Historia de Usuario:** Como Sistema, necesito validar si un producto se puede eliminar del ERP Externo, antes de proceder a la eliminación.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom validar si un Producto se puede eliminar en el ERP Externo
2. CUANDO Datom solicite la validación, EL ERP DEBERÁ comprobar si el Producto está en algún documento (Albaranes, Facturas, etc.) en el ERP Externo
3. SI el Producto no está en ningún documento, EL ERP DEBERÁ devolver respuesta positiva (OK)
4. SI el Producto está en algún documento, EL ERP DEBERÁ devolver error con el motivo
5. La validación de RF-6b es orientativa y previa; EL ERP DEBERÁ revalidar el estado en RF-6c antes de eliminar para prevenir condiciones de concurrencia

### RF-6c: Eliminar Producto en ERP Externo

**Historia de Usuario:** Como Sistema, necesito eliminar un producto del ERP Externo cuando Datom lo elimine, garantizando que no esté en ningún documento entre la validación previa y la eliminación.

#### Criterios de Aceptación

1. CUANDO Datom elimine un Producto, EL ERP DEBERÁ revalidar si está en algún documento en el ERP Externo antes de proceder a eliminar
2. SI el Producto está en algún documento, EL ERP DEBERÁ devolver un error con el motivo; Datom NO DEBERÁ eliminar el Producto localmente
3. SI el Producto no está en ningún documento, EL ERP DEBERÁ eliminarlo del ERP Externo
4. SI la eliminación falla por otro motivo, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom NO DEBERÁ eliminar el Producto localmente

### RF-7: Sincronización de Albaranes de Venta

**Historia de Usuario:** Como Sistema, necesito sincronizar los albaranes de venta de Datom con el ERP Externo, para que puedan ser facturados externamente.

#### Criterios de Aceptación

1. CUANDO Datom guarde o actualice un Albarán de Venta, EL ERP DEBERÁ validar primero su estado en el ERP Externo
2. EL ERP DEBERÁ devolver el estado del Albarán en el ERP Externo (facturado/no facturado) y, si está facturado, su total actual
3. SI el Albarán no está facturado en el ERP Externo, EL ERP DEBERÁ buscarlo por Ejercicio+Número; SI existe, EL ERP DEBERÁ actualizarlo; SI no existe, EL ERP DEBERÁ crearlo
4. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado del Albarán a "Sincronizado" con esta información
5. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado del Albarán según esta información

### RF-7b: Validar Eliminación de Albarán de Venta en ERP Externo

**Historia de Usuario:** Como Sistema, necesito validar si un albarán de venta se puede eliminar del ERP Externo, antes de proceder a la eliminación.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom validar si un Albarán de Venta se puede eliminar en el ERP Externo
2. CUANDO Datom solicite la validación, EL ERP DEBERÁ comprobar si el Albarán está facturado en el ERP Externo
3. SI el Albarán no está facturado, EL ERP DEBERÁ devolver respuesta positiva (OK)
4. SI el Albarán está facturado, EL ERP DEBERÁ devolver error con el motivo
5. La validación de RF-7b es orientativa y previa; EL ERP DEBERÁ revalidar el estado en RF-7c antes de eliminar para prevenir condiciones de concurrencia

### RF-7c: Eliminar Albarán de Venta en ERP Externo

**Historia de Usuario:** Como Sistema, necesito eliminar un albarán de venta del ERP Externo cuando Datom lo elimine, garantizando que no haya sido facturado entre la validación previa y la eliminación.

#### Criterios de Aceptación

1. CUANDO Datom elimine un Albarán de Venta, EL ERP DEBERÁ revalidar su estado en el ERP Externo antes de proceder a eliminar
2. SI el Albarán está facturado en el ERP Externo, EL ERP DEBERÁ devolver un error con el motivo; Datom NO DEBERÁ eliminar el Albarán localmente
3. SI el Albarán no está facturado, EL ERP DEBERÁ eliminarlo del ERP Externo
4. SI la eliminación falla por otro motivo, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom NO DEBERÁ eliminar el Albarán localmente

### RF-8: Sincronización de Albaranes de Compra

**Historia de Usuario:** Como Sistema, necesito sincronizar los albaranes de compra de Datom con el ERP Externo, para que puedan ser contabilizados externamente.

#### Criterios de Aceptación

1. CUANDO Datom guarde o actualice un Albarán de Compra, EL ERP DEBERÁ validar primero su estado en el ERP Externo
2. EL ERP DEBERÁ devolver el estado del Albarán en el ERP Externo (facturado/no facturado) y, si está facturado, su total actual
3. SI el Albarán no está facturado en el ERP Externo, EL ERP DEBERÁ buscarlo por Ejercicio+Número; SI existe, EL ERP DEBERÁ actualizarlo; SI no existe, EL ERP DEBERÁ crearlo
4. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado del Albarán a "Sincronizado" con esta información
5. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado del Albarán según esta información

### RF-8b: Validar Eliminación de Albarán de Compra en ERP Externo

**Historia de Usuario:** Como Sistema, necesito validar si un albarán de compra se puede eliminar del ERP Externo, antes de proceder a la eliminación.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom validar si un Albarán de Compra se puede eliminar en el ERP Externo
2. CUANDO Datom solicite la validación, EL ERP DEBERÁ comprobar si el Albarán está facturado en el ERP Externo
3. SI el Albarán no está facturado, EL ERP DEBERÁ devolver respuesta positiva (OK)
4. SI el Albarán está facturado, EL ERP DEBERÁ devolver error con el motivo
5. La validación de RF-8b es orientativa y previa; EL ERP DEBERÁ revalidar el estado en RF-8c antes de eliminar para prevenir condiciones de concurrencia

### RF-8c: Eliminar Albarán de Compra en ERP Externo

**Historia de Usuario:** Como Sistema, necesito eliminar un albarán de compra del ERP Externo cuando Datom lo elimine, garantizando que no haya sido facturado entre la validación previa y la eliminación.

#### Criterios de Aceptación

1. CUANDO Datom elimine un Albarán de Compra, EL ERP DEBERÁ revalidar su estado en el ERP Externo antes de proceder a eliminar
2. SI el Albarán está facturado en el ERP Externo, EL ERP DEBERÁ devolver un error con el motivo; Datom NO DEBERÁ eliminar el Albarán localmente
3. SI el Albarán no está facturado, EL ERP DEBERÁ eliminarlo del ERP Externo
4. SI la eliminación falla por otro motivo, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom NO DEBERÁ eliminar el Albarán localmente

### RF-9: Sincronización de Entregas a Cuenta de Ventas

**Historia de Usuario:** Como Sistema, necesito sincronizar las entregas a cuenta de ventas de Datom con el ERP Externo, para que queden registradas contablemente.

#### Criterios de Aceptación

1. CUANDO Datom guarde una Entrega a Cuenta de Venta, EL ERP DEBERÁ sincronizarla con el ERP Externo
2. CUANDO Datom elimine una Entrega a Cuenta de Venta, EL ERP DEBERÁ eliminarla del ERP Externo
3. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado de la Entrega a Cuenta a "Sincronizado" con esta información
4. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado de la Entrega a Cuenta según esta información
5. CUANDO Datom sincronice un Albarán de Venta que tenga Entregas a Cuenta asociadas, EL ERP DEBERÁ sincronizar también las Entregas a Cuenta en la misma operación

### RF-9b: Puntear Entrega a Cuenta de Venta en ERP Externo

**Historia de Usuario:** Como Sistema, necesito sincronizar el punteo de una entrega a cuenta de venta con el ERP Externo, para que el asiento quede marcado como punteado.

#### Criterios de Aceptación

1. CUANDO Datom puntee una Entrega a Cuenta de Venta, EL ERP DEBERÁ marcar el asiento correspondiente como "Punteado" en el ERP Externo
2. EL punteo NO requiere validación previa; se puede puntear o despuntear en cualquier momento
3. CUANDO el punteo sea exitoso, EL ERP DEBERÁ devolver una respuesta indicando éxito
4. SI el punteo falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error

### RF-10: Sincronización de Entregas a Cuenta de Compras

**Historia de Usuario:** Como Sistema, necesito sincronizar las entregas a cuenta de compras de Datom con el ERP Externo, para que queden registradas contablemente.

#### Criterios de Aceptación

1. CUANDO Datom guarde una Entrega a Cuenta de Compra, EL ERP DEBERÁ sincronizarla con el ERP Externo
2. CUANDO Datom elimine una Entrega a Cuenta de Compra, EL ERP DEBERÁ eliminarla del ERP Externo
3. CUANDO la sincronización sea exitosa, EL ERP DEBERÁ devolver una respuesta indicando éxito con la fecha y hora de sincronización; Datom actualizará el estado de la Entrega a Cuenta a "Sincronizado" con esta información
4. SI la sincronización falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error; Datom actualizará el estado de la Entrega a Cuenta según esta información
5. CUANDO Datom sincronice un Albarán de Compra que tenga Entregas a Cuenta asociadas, EL ERP DEBERÁ sincronizar también las Entregas a Cuenta en la misma operación

### RF-10b: Puntear Entrega a Cuenta de Compra en ERP Externo

**Historia de Usuario:** Como Sistema, necesito sincronizar el punteo de una entrega a cuenta de compra con el ERP Externo, para que el asiento quede marcado como punteado.

#### Criterios de Aceptación

1. CUANDO Datom puntee una Entrega a Cuenta de Compra, EL ERP DEBERÁ marcar el asiento correspondiente como "Punteado" en el ERP Externo
2. EL punteo NO requiere validación previa; se puede puntear o despuntear en cualquier momento
3. CUANDO el punteo sea exitoso, EL ERP DEBERÁ devolver una respuesta indicando éxito
4. SI el punteo falla, EL ERP DEBERÁ devolver una respuesta con el motivo del error

### RF-11: Sincronización Masiva de Registros Pendientes

**Historia de Usuario:** Como Datom, quiero sincronizar todos los registros pendientes de forma masiva, para recuperar el estado consistente con el ERP Externo tras una caída.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom solicitar la sincronización de todos los registros en estado "Pendiente"
2. EL ERP DEBERÁ procesar las sincronizaciones pendientes en orden
3. CUANDO se complete el proceso, EL ERP DEBERÁ notificar a Datom el resultado (éxitos, fallos)
4. SI el ERP Externo no responde, EL ERP DEBERÁ mantener el estado "Pendiente" en los registros no procesados

### RF-12: Consulta de Registros No Sincronizados

**Historia de Usuario:** Como Datom, quiero consultar los registros que están pendientes de sincronizar o que han fallado al sincronizar, para poder gestionarlos manualmente.

#### Criterios de Aceptación

1. EL ERP DEBERÁ permitir a Datom consultar los registros en estado "Pendiente" de sincronización
2. EL ERP DEBERÁ permitir a Datom filtrar por tipo de entidad (Cliente, Proveedor, Albarán, etc.)
3. EL ERP DEBERÁ devolver para cada registro el estado, motivo y datos básicos de identificación

## Requisitos No Funcionales

### RNF-1: Rendimiento y Tiempo de Respuesta

**Categoría:** Rendimiento

**Descripción:** El sistema debe proporcionar tiempos de respuesta rápidos para garantizar una experiencia fluida de uso desde Datom y evitar bloqueos en las operaciones del operario.

#### Criterios de Aceptación

1. EL ERP DEBERÁ responder a las búsquedas de facturas (RF-1, RF-2) en menos de 2 segundos bajo condiciones normales de carga
2. EL ERP DEBERÁ completar la sincronización de una entidad (RF-4 a RF-10) en menos de 1 segundo bajo condiciones normales de carga
3. EL ERP DEBERÁ completar la solicitud de facturas en PDF (RF-3) en menos de 5 segundos bajo condiciones normales de carga
4. EL ERP DEBERÁ soportar al menos 30 operaciones concurrentes (mezcla de búsquedas y sincronizaciones) sin degradación significativa del rendimiento
5. CUANDO el tiempo de respuesta supere los umbrales establecidos, EL ERP DEBERÁ registrar el evento para análisis de rendimiento

### RNF-2: Disponibilidad y Fiabilidad

**Categoría:** Disponibilidad

**Descripción:** El sistema debe estar disponible de manera continua para permitir que todos los datos queden perfectamente sincronizados en el ERP Externo y minimizar la pérdida de productividad en Datom.

#### Criterios de Aceptación

1. EL ERP DEBERÁ mantener una disponibilidad del 99.5% mensual (tiempo de inactividad máximo de 3.6 horas al mes)
2. EL ERP DEBERÁ implementar mecanismos de recuperación automática ante fallos para minimizar el tiempo de inactividad
3. CUANDO ocurra una caída del sistema, EL ERP DEBERÁ restaurar el servicio en un tiempo máximo de 30 minutos
4. CUANDO se detecte un error crítico, EL ERP DEBERÁ notificar automáticamente al equipo técnico para su resolución inmediata
