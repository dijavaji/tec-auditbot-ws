# Requirements — US-08 Consultar resultados de auditoría vía REST (`aud_get_audit`)

## Propósito

Definir la exposición de endpoints REST de consulta de auditoría en el microservicio `tec-auditbot-ws` para permitir al frontend React (Dashboard de Auditoría) consultar los resultados consolidados de auditorías de chatbots empresariales de forma paginada y con filtros (`GET /api/v1/audits`), así como consultar el detalle completo de una conversación auditada (`GET /api/v1/audits/{chatId}`), sin requerir autenticación ni suscripciones a eventos de RabbitMQ.

---

## Glosario

- **Dashboard de Auditoría:** interfaz de usuario web (React) que visualiza métricas de conversaciones auditadas, incidencias (gaps, frustración, pérdidas de venta) y recomendaciones de mejora.
- **Endpoint de Listado Paginado:** ruta HTTP `GET /api/v1/audits` que retorna una colección paginada y filtrada de auditorías.
- **Endpoint de Detalle de Auditoría:** ruta HTTP `GET /api/v1/audits/{chatId}` que retorna la auditoría completa con sus relaciones hijas (gaps, sentimientos y recomendaciones).
- **`pageSize`:** parámetro de consulta numérico entero requerido que define la cantidad máxima de elementos por página.
- **`paginationKey`:** parámetro de consulta de tipo texto requerido que especifica el número de página en base 1 (`"1"` para primera página, `"2"` para segunda, etc.).
- **`fromRegistrationDate`:** parámetro de consulta opcional en formato de fecha y hora ISO-8601 UTC que acota la fecha inicial de creación de la auditoría (`createdDate`).
- **`toRegistrationDate`:** parámetro de consulta opcional en formato de fecha y hora ISO-8601 UTC que acota la fecha final de creación de la auditoría (`createdDate`).
- **`orderBy`:** parámetro de consulta opcional que especifica el atributo y la dirección del ordenamiento (ej. `startDate` o `startDate desc`), mapeado internamente a `createdDate`.
- **`findingType`:** catálogo de filtro de hallazgos (`ALL`, `GAPS`, `FRUSTRATION`, `LOST_LEAD`).
- **Acceso Público (Sin Autenticación):** política de seguridad web donde las operaciones de consulta GET son permitidas sin requerir token Bearer JWT (`permitAll`).

---

## Requisitos funcionales

### A. Endpoint de Listado Paginado y Filtros (`GET /api/v1/audits`)

## R1 — Exposición del endpoint de listado paginado
El sistema DEBE exponer el endpoint HTTP `GET ${ec.com.technoloqie.auditbot.api.prefix}/audits` retornando tipo de contenido `application/json`.

**Verificación:** `AuditChatRestControllerTest#shouldExposeGetAuditsEndpoint`.

## R2 — Parámetros obligatorios de paginación
CUANDO se realiza una petición a `GET /api/v1/audits`, el sistema DEBE exigir la presencia de los parámetros de consulta `pageSize` (Integer) y `paginationKey` (String en base 1).

**Verificación:** `AuditChatRestControllerTest#shouldRequirePageSizeAndPaginationKeyParameters`.

## R3 — Normalización de `paginationKey` a índice de página
CUANDO se recibe `paginationKey` con un valor numérico entero >= 1, el sistema DEBE mapear dicho valor a un índice de página base 0 (`pageIndex = Integer.parseInt(paginationKey) - 1`) para la consulta de base de datos.

**Verificación:** `AuditQueryServiceImplTest#shouldMapPaginationKeyBase1ToPageIndexBase0`.

## R4 — Límite de seguridad en `pageSize`
CUANDO se procesa el parámetro `pageSize`, el sistema DEBE acotar el tamaño solicitado al rango permitido de 1 a 100 elementos por página.

**Verificación:** `AuditQueryServiceImplTest#shouldClampPageSizeToMaxLimit`.

## R5 — Filtro por rango de fechas de registro
DONDE se proporcionen `fromRegistrationDate` y/o `toRegistrationDate` en formato ISO-8601, el sistema DEBE filtrar los registros comparando contra `createdDate` de `audit_result` (rango inclusivo).

**Verificación:** `AuditQueryServiceImplTest#shouldFilterByRegistrationDateRange`.

## R6 — Filtro por identificador de asistente
DONDE se proporcione el parámetro `assistantId`, el sistema DEBE filtrar los registros devolviendo únicamente aquellos cuyo campo `assistantId` coincida exactamente con el valor provisto.

**Verificación:** `AuditQueryServiceImplTest#shouldFilterByAssistantId`.

## R7 — Filtro por tipo de hallazgo
DONDE se proporcione el parámetro `findingType`:
- SI `findingType` es `GAPS`, el sistema DEBE filtrar auditorías con `gapsCount > 0`.
- SI `findingType` es `FRUSTRATION`, el sistema DEBE filtrar auditorías con `frustrationDetected == true`.
- SI `findingType` es `LOST_LEAD`, el sistema DEBE filtrar auditorías con `lostLeadDetected == true`.
- SI `findingType` es `ALL` o nulo, el sistema DEBE incluir todas las auditorías sin filtrar por hallazgos.

**Verificación:** `AuditQueryServiceImplTest#shouldFilterByFindingType`.

## R8 — Ordenamiento dinámico con `orderBy`
CUANDO se procesa el parámetro `orderBy`, el sistema DEBE ordenar por `createdDate` si el atributo solicitado es `startDate` o `createdDate`, aplicando orden descendente si el valor contiene el sufijo `' desc'` (case-insensitive) y ascendente en caso contrario.

**Verificación:** `AuditQueryServiceImplTest#shouldApplyDynamicOrderBySort`.

## R9 — Ordenamiento predeterminado
DONDE el parámetro `orderBy` no se proporcione o esté vacío, el sistema DEBE aplicar ordenamiento predeterminado por `createdDate` en orden descendente.

**Verificación:** `AuditQueryServiceImplTest#shouldDefaultSortToCreatedDateDesc`.

## R10 — Estructura de respuesta de listado paginado
CUANDO una consulta de listado resulta exitosa, el sistema DEBE retornar código `HTTP 200 OK` con un cuerpo JSON `AuditPageResponseDto` conteniendo `content` (lista de `AuditSummaryDto`), `paginationKey`, `pageSize`, `totalElements`, `totalPages` e `isLast`.

**Verificación:** `AuditChatRestControllerTest#shouldReturnPaginatedAuditSummaries`.

---

### B. Endpoint de Detalle de Conversación Auditada (`GET /api/v1/audits/{chatId}`)

## R11 — Exposición del endpoint de detalle por `chatId`
El sistema DEBE exponer el endpoint HTTP `GET ${ec.com.technoloqie.auditbot.api.prefix}/audits/{chatId}` retornando tipo de contenido `application/json`.

**Verificación:** `AuditChatRestControllerTest#shouldExposeGetAuditDetailEndpoint`.

## R12 — Detalle consolidado de conversación auditada
CUANDO se consulta un `chatId` existente, el sistema DEBE retornar código `HTTP 200 OK` con un JSON `AuditDetailResponseDto` que incluya los metadatos de cabecera (`auditId`, `chatId`, `assistantId`, `status`, `frustrationDetected`, `lostLeadDetected`, `leadScore`, `lostLeadReason`, `gapsCount`, `errorMessage`, `createdDate`, `updatedDate`, `auditedDate`) y las listas completas de `gaps`, `sentiments` y `recommendations`.

**Verificación:** `AuditChatRestControllerTest#shouldReturnFullAuditDetailWhenChatIdExists`.

## R13 — Auditoría no encontrada (`404 Not Found`)
SI el `chatId` solicitado no existe en la base de datos ENTONCES el sistema DEBE retornar código `HTTP 404 Not Found` con un cuerpo `ApiErrorResponseDto` indicando que no se encontró el registro de auditoría.

**Verificación:** `AuditChatRestControllerTest#shouldReturn404WhenChatIdDoesNotExist`.

---

### C. Validación de Entrada y Respuestas de Error

## R14 — Rechazo por ausencia de parámetros obligatorios
SI la petición `GET /api/v1/audits` omite `pageSize` o `paginationKey` ENTONCES el sistema DEBE responder con código `HTTP 400 Bad Request` indicando el parámetro faltante.

**Verificación:** `AuditChatRestControllerTest#shouldReturn400WhenRequiredParametersAreMissing`.

## R15 — Rechazo por formato numérico o fecha inválida
SI `paginationKey` no es convertible a un entero positivo >= 1, o `pageSize` no es un número válido, o las fechas no cumplen el estándar ISO-8601 ENTONCES el sistema DEBE responder con código `HTTP 400 Bad Request` y un cuerpo estructurado `ApiErrorResponseDto`.

**Verificación:** `AuditChatRestControllerTest#shouldReturn400WhenParameterFormatIsInvalid`.

---

### D. Seguridad, CORS y Desacoplamiento Arquitectónico

## R16 — Acceso público sin autenticación en consultas GET
El sistema DEBE permitir el acceso sin autenticación (sin requerir token Bearer JWT) a las rutas `GET /api/v1/audits` y `GET /api/v1/audits/**`.

**Verificación:** `AuditChatRestControllerTest#shouldAllowPublicAccessToGetAuditEndpoints`.

## R17 — Protección de endpoints no públicos
El sistema DEBE mantener la exigencia de autenticación obligatoria para el endpoint `POST /api/v1/audits/conversations` y cualquier otra ruta no autorizada explícitamente.

**Verificación:** `SecurityConfigurationTest#shouldRequireAuthenticationForPostConversationSubmission`.

## R18 — Habilitación de políticas CORS
El sistema DEBE retornar cabeceras CORS permitiendo peticiones `GET` y preflight `OPTIONS` provenientes del origen configurado en `${ec.com.technoloqie.chatbot.app.url}`.

**Verificación:** `AuditChatRestControllerTest#shouldReturnCorsHeadersForAuditQueries`.

## R19 — Aislamiento y desacoplamiento de mensajería
El controlador y el servicio de consulta de auditorías NO DEBEN importar clases ni depender de `org.springframework.amqp..` ni `com.rabbitmq..`.

**Verificación:** `ArchitectureRulesTest#shouldKeepQueryEndpointsFreeOfAmqp`.

## R20 — Encapsulamiento de entidades JPA
El controlador REST NO DEBE exponer entidades JPA `AuditResult`, `AuditGap`, `AuditSentiment` o `AuditRecommendation` directamente en las respuestas HTTP, debiendo transformarlas a DTOs inmutables (Java Records).

**Verificación:** `ArchitectureRulesTest#shouldNotLeakEntitiesInRestResponses`.
