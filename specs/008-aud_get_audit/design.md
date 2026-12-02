# Design — US-08 Consultar resultados de auditoría vía REST (`aud_get_audit`)

## 1. Resumen

Esta especificación diseña la capa de exposición y consulta REST en `tec-auditbot-ws` para que el frontend React (Dashboard de Auditoría) y analistas de negocio puedan consultar de forma desacoplada los resultados del análisis de auditoría de chatbots.

Se diseñan dos endpoints principales:
1. `GET /api/v1/audits`: Consulta paginada basada en `pageSize` y `paginationKey` (base 1), con filtros opcionales de rango de fecha ISO-8601 (`fromRegistrationDate`, `toRegistrationDate`), identificador de asistente (`assistantId`), tipo de hallazgo (`findingType`: `ALL`, `GAPS`, `FRUSTRATION`, `LOST_LEAD`) y ordenamiento dinámico (`orderBy`). Retorna un DTO paginado `AuditPageResponseDto<AuditSummaryDto>`.
2. `GET /api/v1/audits/{chatId}`: Consulta puntual del detalle exhaustivo de una conversación auditada (`AuditDetailResponseDto`), recuperando el estado general de control junto con sus colecciones hijas (`gaps`, `sentiments`, `recommendations`).

Ambos endpoints son públicos (`permitAll` en `SecurityConfiguration`), cuentan con soporte CORS para el origen de la aplicación React y aíslan por completo la capa de mensajería AMQP y las entidades internas JPA mediante Java Records inmutables.

---

## 2. Diagrama de arquitectura y flujo de ejecución

```mermaid
flowchart TD
    Client["Frontend React / Dashboard"]
    SecFilter["Spring Security / SecurityFilterChain<br/>(permitAll para GET /api/v1/audits y /audits/**)"]
    Controller["AuditChatRestController<br/>[controller]"]
    Advice["AuditChatControllerAdvice<br/>[@RestControllerAdvice]"]
    ServicePort["IAuditQueryService<br/>[service]"]
    ServiceImpl["AuditQueryServiceImpl<br/>[service.impl]"]
    Repo["IAuditResultRepository<br/>(JpaSpecificationExecutor)<br/>[repository]"]
    MySQL[("Base de Datos MySQL<br/>audit_result + tablas hijas")]

    Client -->|"HTTP GET /api/v1/audits?pageSize=10&paginationKey=1"| SecFilter
    Client -->|"HTTP GET /api/v1/audits/{chatId}"| SecFilter
    SecFilter --> Controller

    Controller -->|"getAudits(filter)"| ServicePort
    Controller -->|"getAuditDetail(chatId)"| ServicePort
    ServicePort --> ServiceImpl

    ServiceImpl -->|"1. Parsear paginationKey (base 1 -> base 0) y pageSize"| ServiceImpl
    ServiceImpl -->|"2. Construir Specification dinámica (fechas, assistant, hallazgo)"| ServiceImpl
    ServiceImpl -->|"3. Ejecutar findAll(spec, pageable)"| Repo
    ServiceImpl -->|"4. findByChatId(chatId)"| Repo

    Repo --> MySQL

    MySQL -->|"Entidades AuditResult"| Repo
    Repo --> ServiceImpl

    ServiceImpl -->|"Si chatId no existe -> lanza AuditNotFoundException"| Advice
    Advice -->|"Mapeo a HTTP 404 Not Found"| Client

    ServiceImpl -->|"Transformación a DTOs (Records inmutables)"| Controller
    Controller -->|"HTTP 200 OK con AuditPageResponseDto o AuditDetailResponseDto"| Client
```

---

## 3. Fronteras y responsabilidades de cada capa

| Capa | Paquete | Responsabilidad Principal | Restricciones / Reglas |
|---|---|---|---|
| **Seguridad** | `api.config` | Configurar `SecurityFilterChain` permitiendo `GET /api/v1/audits` y `GET /api/v1/audits/**` sin token (`permitAll`). Mantener `POST /conversations` autenticado. | No debe contener lógica de negocio ni interactuar con repositorios. |
| **Controlador REST** | `api.controller` | Exponer los endpoints `GET /audits` y `GET /audits/{chatId}`, capturar parámetros de consulta y path variables, invocar `IAuditQueryService` y devolver `ResponseEntity`. | Delgado: sin lógica de negocio, sin imports de Spring AMQP ni RabbitMQ, sin retornar entidades JPA directamente. |
| **Manejador de Errores** | `api.controller.advice` | Capturar `AuditNotFoundException` (404), excepciones de validación de parámetros (400) y de formato numérico/fecha (400), retornando `ApiErrorResponseDto`. | Respuestas de error estructuradas y consistentes, sin exponer stack traces ni datos sensibles. |
| **Capa de Servicio** | `api.service` / `api.service.impl` | Implementar `IAuditQueryService`: normalizar paginación base 1 a base 0, acotar `pageSize`, resolver `orderBy` dinámico, construir especificaciones JPA dinámicas y transformar entidades a DTOs. | `@Transactional(readOnly = true)`. Inyección de dependencias exclusivamente por constructor. |
| **Repositorio** | `api.repository` | `IAuditResultRepository` extendiendo `JpaRepository` y `JpaSpecificationExecutor<AuditResult>`. Consulta eficiente por `chatId`. | Sin lógica de negocio ni transaccionalidad. |
| **Contratos DTO** | `api.dto` | Representar el modelo de datos de lectura hacia el exterior mediante Java Records inmutables. | Clases puras e inmutables, sin dependencias de frameworks externos. |

---

## 4. Especificación técnica de endpoints y contratos

### 4.1. Endpoint: Listado Paginado con Filtros
- **Ruta:** `GET /api/v1/audits`
- **Headers:** `Accept: application/json`
- **Query Parameters:**
  - `pageSize` (`Integer`, **requerido**): Tamaño de página acotado a `[1, 100]`.
  - `paginationKey` (`String`, **requerido**): Número de página en base 1 (ej: `"1"`, `"2"`).
  - `fromRegistrationDate` (`String ISO-8601`, opcional): Filtra `createdDate >= fromRegistrationDate`.
  - `toRegistrationDate` (`String ISO-8601`, opcional): Filtra `createdDate <= toRegistrationDate`.
  - `orderBy` (`String`, opcional): Atributo de ordenamiento (ej. `startDate` o `startDate desc`), mapeado internamente a `createdDate`. Default: `startDate desc`.
  - `assistantId` (`String`, opcional): Filtro por coincidencia exacta de asistente.
  - `findingType` (`AuditFindingType`, opcional): Filtro por hallazgo (`ALL`, `GAPS`, `FRUSTRATION`, `LOST_LEAD`).

#### Estructura de Respuesta Exitosa (`HTTP 200 OK`):
```json
{
  "content": [
    {
      "auditId": "a1b2c3d4-e5f6-7890-abcd-1234567890ab",
      "chatId": "chat-101",
      "assistantId": "asst-sales-01",
      "status": "COMPLETED",
      "frustrationDetected": false,
      "lostLeadDetected": true,
      "leadScore": 0.850,
      "lostLeadReason": "El usuario solicitó cotización corporativa y el bot no derivó a un ejecutivo humano",
      "gapsCount": 1,
      "errorMessage": null,
      "createdDate": "2026-11-26T14:00:00Z",
      "auditedDate": "2026-11-26T14:00:15Z"
    }
  ],
  "paginationKey": "1",
  "pageSize": 10,
  "totalElements": 45,
  "totalPages": 5,
  "isLast": false
}
```

---

### 4.2. Endpoint: Detalle de Conversación Auditada
- **Ruta:** `GET /api/v1/audits/{chatId}`
- **Headers:** `Accept: application/json`
- **Path Variable:** `chatId` (`String`, obligatorio).

#### Estructura de Respuesta Exitosa (`HTTP 200 OK`):
```json
{
  "auditId": "a1b2c3d4-e5f6-7890-abcd-1234567890ab",
  "chatId": "chat-101",
  "assistantId": "asst-sales-01",
  "status": "COMPLETED",
  "eventId": "evt-999-uuid",
  "attemptCount": 1,
  "frustrationDetected": false,
  "lostLeadDetected": true,
  "leadScore": 0.850,
  "lostLeadReason": "El usuario solicitó cotización corporativa y el bot no derivó a un ejecutivo humano",
  "gapsCount": 1,
  "errorMessage": null,
  "createdDate": "2026-11-26T14:00:00Z",
  "updatedDate": "2026-11-26T14:00:15Z",
  "auditedDate": "2026-11-26T14:00:15Z",
  "gaps": [
    {
      "gapId": "gap-uuid-1",
      "messageId": "msg-003",
      "questionText": "¿Tienen planes especiales para instituciones educativas?",
      "confidenceScore": 0.920
    }
  ],
  "sentiments": [
    {
      "sentimentId": "sent-uuid-1",
      "messageId": "msg-001",
      "label": "NEUTRAL",
      "score": 0.800,
      "sequenceOrder": 1
    }
  ],
  "recommendations": [
    {
      "recommendationId": "rec-uuid-1",
      "type": "NEW_FAQ",
      "suggestedText": "Agregar FAQ sobre Descuentos Educativos",
      "originMessageId": "msg-003"
    }
  ]
}
```

#### Estructura de Error: Auditoría no encontrada (`HTTP 404 Not Found`):
```json
{
  "timestamp": "2026-11-26T16:30:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "No se encontró ningún registro de auditoría para la conversación solicitada",
  "invalidFields": ["chatId: chat-inexistente"]
}
```

---

## 5. Nuevos componentes y clases a crear o modificar

```
src/main/java/ec/com/technoloqie/auditbot/api/
├── commons/exception/
│   └── AuditNotFoundException.java                      [CREAR: Excepción 404 de auditoría no encontrada]
├── config/
│   └── SecurityConfiguration.java                      [MODIFICAR: permitAll para GET /audits y /audits/**]
├── controller/
│   ├── AuditChatRestController.java                    [MODIFICAR: Reemplazar dummy getMessage(), añadir getAudits() y getAuditDetail()]
│   └── advice/
│       └── AuditChatControllerAdvice.java             [MODIFICAR: Manejo de AuditNotFoundException y errores de formato]
├── dto/
│   ├── AuditFindingType.java                           [CREAR: Enum ALL, GAPS, FRUSTRATION, LOST_LEAD]
│   ├── AuditQueryFilterDto.java                        [CREAR: Record con parámetros de búsqueda]
│   ├── AuditSummaryDto.java                            [CREAR: Record proyección para listado]
│   ├── AuditPageResponseDto.java                       [CREAR: Record genérico de respuesta paginada]
│   ├── AuditGapItemDto.java                            [CREAR: Record detalle de gap]
│   ├── AuditSentimentItemDto.java                      [CREAR: Record detalle de sentimiento]
│   ├── AuditRecommendationDetailDto.java               [CREAR: Record detalle de recomendación]
│   └── AuditDetailResponseDto.java                     [CREAR: Record con detalle integral de auditoría]
├── repository/
│   ├── IAuditResultRepository.java                     [MODIFICAR: Extender JpaSpecificationExecutor<AuditResult>]
│   └── specification/
│       └── AuditResultSpecifications.java              [CREAR: Especificaciones dinámicas de filtros JPA]
├── service/
│   ├── IAuditQueryService.java                         [CREAR: Puerto de servicio para consultas de auditoría]
│   └── impl/
│       └── AuditQueryServiceImpl.java                  [CREAR: Implementación con Specifications y mapeo a DTOs]

src/test/java/ec/com/technoloqie/auditbot/api/
├── controller/
│   └── AuditChatRestControllerTest.java               [MODIFICAR: Tests de endpoints GET con paginación, filtros, 200, 400 y 404]
├── service/impl/
│   └── AuditQueryServiceImplTest.java                  [CREAR: Tests unitarios de lógica de servicio y Specifications]
├── repository/
│   └── AuditResultRepositorySpecificationTest.java     [CREAR: Test de integración JPA para filtros y ordenamiento]
└── ArchitectureRulesTest.java                         [MODIFICAR: Nuevas reglas de aislamiento de queries y desacoplamiento AMQP]
```

---

## 6. Decisiones de diseño y alternativas descartadas

### Decisión 1: `paginationKey` como número de página base 1
- **Decisión:** Interpretar `paginationKey` como un String numérico en base 1 (`"1"`, `"2"`, etc.) que el servicio traduce a índice base 0 (`pageIndex = paginationKey - 1`) para `PageRequest.of(pageIndex, pageSize, sort)`.
- **Alternativa descartada:** Paginación por cursor/keyset opaque token (ej. token base64 cifrado con timestamp o ID). Se descartó porque el usuario solicitó específicamente número de página en base 1 compatible con la navegación habitual de dashboards de tabla y simplifica la integración en el hackathon.

### Decisión 2: Consulta dinámica mediante Spring Data JPA `Specification`
- **Decisión:** Extender `JpaSpecificationExecutor<AuditResult>` y crear `AuditResultSpecifications` con predicados combinables (`conjunction`) para fechas, `assistantId` y `findingType`.
- **Alternativa descartada:** Consultas SQL nativas o JPQL con concatenación dinámica de strings. Se descartó porque las Specifications son tipo-seguras, previenen inyecciones SQL, facilitan la extensibilidad de nuevos filtros y reutilizan el dialecto subyacente de Hibernate.

### Decisión 3: Exclusión formal del parámetro `status`
- **Decisión:** El parámetro `status` queda excluido del endpoint `GET /api/v1/audits` conforme a lo confirmado explícitamente en el refinamiento.
- **Alternativa descartada:** Filtrar por `status=A` o enum `AuditStatus`. Se descartó por definición de alcance y acuerdo con el usuario.

### Decisión 4: Reemplazo del endpoint dummy `GET /api/v1/audits`
- **Decisión:** En `AuditChatRestController`, el método existente `getMessage()` que retornaba un String de bienvenida plano es sustituido por `getAudits(...)` que responde en JSON estructurado.
- **Alternativa descartada:** Crear una subruta separada `/api/v1/audits/list`. Se descartó porque las convenciones REST estándar y los estándares del proyecto establecen la raíz del recurso plural (`GET /api/v1/audits`) para el listado paginado.

---

## 7. Requisitos no funcionales (NFRs)

1. **Rendimiento:** Tiempos de respuesta menores a 200 ms para consultas de listado paginado y detalle bajo volúmenes típicos de base de datos.
2. **Defensa de Recursos (Paginación acotada):** `pageSize` restringido obligatoriamente al rango `[1, 100]`. Peticiones con valores mayores son acotadas a 100 automáticamente.
3. **Inmutabilidad y Seguridad:** DTOs definidos como Java Records sin setters. Ninguna entidad JPA interna se serializa directamente hacia los clientes REST.
4. **Formato de Fechas:** Todas las marcas de tiempo se emiten y parsean según el estándar ISO-8601 en UTC (`yyyy-MM-dd'T'HH:mm:ss'Z'`).
