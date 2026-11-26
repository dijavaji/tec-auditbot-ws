# Tasks — US-08 Consultar resultados de auditoría vía REST (`aud_get_audit`)

> Ejecutar en orden de dependencia. Cada tarea se marca `[x]` solo después de completar su implementación y sus pruebas asociadas.  
> Exportar `PROFILE=local` y utilizar Java 17 en todos los comandos Maven.

---

## Fase 1 — DTOs, Excepciones y Especificaciones de Repositorio

- [ ] **T1 — Crear DTOs inmutables para consultas paginadas y detalle.**
  - Crear `dto/AuditFindingType.java` (enum: `ALL`, `GAPS`, `FRUSTRATION`, `LOST_LEAD`).
  - Crear `dto/AuditQueryFilterDto.java` (record: `paginationKey`, `pageSize`, `fromRegistrationDate`, `toRegistrationDate`, `orderBy`, `assistantId`, `findingType`).
  - Crear `dto/AuditSummaryDto.java` (record: proyección para listado con `auditId`, `chatId`, `assistantId`, `status`, `frustrationDetected`, `lostLeadDetected`, `leadScore`, `lostLeadReason`, `gapsCount`, `errorMessage`, `createdDate`, `auditedDate`).
  - Crear `dto/AuditPageResponseDto.java` (record genérico: `content`, `paginationKey`, `pageSize`, `totalElements`, `totalPages`, `isLast`).
  - Crear `dto/AuditGapItemDto.java` (record: `gapId`, `messageId`, `questionText`, `confidenceScore`).
  - Crear `dto/AuditSentimentItemDto.java` (record: `sentimentId`, `messageId`, `label`, `score`, `sequenceOrder`).
  - Crear `dto/AuditRecommendationDetailDto.java` (record: `recommendationId`, `type`, `suggestedText`, `originMessageId`).
  - Crear `dto/AuditDetailResponseDto.java` (record: cabecera completa y listas `gaps`, `sentiments`, `recommendations`).
  - **Cubre:** R10, R12, R20.

- [ ] **T2 — Crear excepción de dominio `AuditNotFoundException`.**
  - Crear `commons/exception/AuditNotFoundException.java` con constructor que reciba `chatId`.
  - **Cubre:** R13.

- [ ] **T3 — Actualizar repositorio y crear especificaciones dinámicas JPA.**
  - Modificar `repository/IAuditResultRepository.java` para extender `JpaSpecificationExecutor<AuditResult>`.
  - Crear `repository/specification/AuditResultSpecifications.java` con métodos estáticos para generar predicados de:
    - Rango de fechas sobre `createdDate` (`fromRegistrationDate`, `toRegistrationDate`).
    - Coincidencia exacta de `assistantId`.
    - Filtro por hallazgo (`findingType`: `GAPS`, `FRUSTRATION`, `LOST_LEAD`).
  - **Cubre:** R5, R6, R7.

---

## Fase 2 — Servicio de Aplicación y Pruebas Unitarias

- [ ] **T4 — Implementar `IAuditQueryService` y `AuditQueryServiceImpl`.**
  - Crear interfaz `service/IAuditQueryService.java`.
  - Crear implementación `service/impl/AuditQueryServiceImpl.java`:
    - Inyectar por constructor `IAuditResultRepository` y `Clock`.
    - Normalizar `paginationKey` de base 1 a base 0 (`pageIndex = paginationKey - 1`), validando que sea numérico >= 1.
    - Acotar `pageSize` defensivamente en rango `[1, 100]`.
    - Interpretar `orderBy`: traducir `startDate` a `createdDate`, resolver dirección ascendente o descendente (si incluye `' desc'`), aplicando `createdDate DESC` por defecto.
    - Parsear fechas ISO-8601 UTC para el filtro de rango.
    - Invocar `auditResultRepository.findAll(specification, pageable)` y mapear a `AuditPageResponseDto<AuditSummaryDto>`.
    - En `getAuditDetailByChatId`: buscar por `chatId`; si no existe, lanzar `AuditNotFoundException(chatId)`; si existe, mapear a `AuditDetailResponseDto`.
    - Anotar métodos con `@Transactional(readOnly = true)`.
  - **Cubre:** R3, R4, R5, R6, R7, R8, R9, R10, R12, R13.

- [ ] **T5 — Crear pruebas unitarias en `AuditQueryServiceImplTest`.**
  - Crear `src/test/java/ec/com/technoloqie/auditbot/api/service/impl/AuditQueryServiceImplTest.java` con Mockito:
    - Verificar conversión de `paginationKey` base 1 a base 0.
    - Verificar límites de `pageSize` (mínimo 1, máximo 100).
    - Verificar mapeo de `orderBy` con y sin sufijo `' desc'`.
    - Verificar invocación de filtros de fechas y `findingType`.
    - Verificar retorno de detalle completo mapeado a DTO.
    - Verificar lanzamiento de `AuditNotFoundException` ante `chatId` inexistente.
  - **Cubre:** R3, R4, R5, R6, R7, R8, R9, R10, R12, R13.

---

## Fase 3 — Seguridad, Manejo de Errores y Controlador REST

- [ ] **T6 — Actualizar `SecurityConfiguration` para permitir consultas GET públicas.**
  - Modificar `config/SecurityConfiguration.java` para permitir acceso público sin token a:
    - `requestMatchers(HttpMethod.GET, apiPrefix + "/audits", apiPrefix + "/audits/**").permitAll()`
  - Mantener `POST /api/v1/audits/conversations` protegido bajo `.authenticated()`.
  - **Cubre:** R16, R17.

- [ ] **T7 — Actualizar `AuditChatControllerAdvice` con manejo de 404 y errores de parámetros.**
  - Modificar `controller/advice/AuditChatControllerAdvice.java`:
    - Agregar manejador `@ExceptionHandler(AuditNotFoundException.class)` retornando `HTTP 404 Not Found` con `ApiErrorResponseDto`.
    - Agregar o ajustar manejador de excepciones de conversión de tipos / parámetros para retornar `HTTP 400 Bad Request` ante fechas inválidas o parámetros numéricos malformados.
  - **Cubre:** R13, R14, R15.

- [ ] **T8 — Actualizar `AuditChatRestController` con endpoints de consulta.**
  - Modificar `controller/AuditChatRestController.java`:
    - Inyectar `IAuditQueryService` por constructor.
    - Reemplazar método dummy `getMessage()` por:
      ```java
      @GetMapping
      public ResponseEntity<AuditPageResponseDto<AuditSummaryDto>> getAudits(
              @RequestParam(name = "pageSize") Integer pageSize,
              @RequestParam(name = "paginationKey") String paginationKey,
              @RequestParam(name = "fromRegistrationDate", required = false) String fromRegistrationDate,
              @RequestParam(name = "toRegistrationDate", required = false) String toRegistrationDate,
              @RequestParam(name = "orderBy", required = false) String orderBy,
              @RequestParam(name = "assistantId", required = false) String assistantId,
              @RequestParam(name = "findingType", required = false, defaultValue = "ALL") AuditFindingType findingType)
      ```
    - Implementar endpoint de detalle:
      ```java
      @GetMapping("/{chatId}")
      public ResponseEntity<AuditDetailResponseDto> getAuditDetail(@PathVariable String chatId)
      ```
  - **Cubre:** R1, R2, R10, R11, R12, R14, R15, R18.

---

## Fase 4 — Pruebas de Integración, Arquitectura y Verificación

- [ ] **T9 — Ampliar `AuditChatRestControllerTest` con pruebas MockMvc para endpoints GET.**
  - Modificar `src/test/java/ec/com/technoloqie/auditbot/api/controller/AuditChatRestControllerTest.java`:
    - Test `GET /api/v1/audits?pageSize=10&paginationKey=1` retorna 200 OK y JSON paginado sin token.
    - Test `GET /api/v1/audits` sin `pageSize` o `paginationKey` retorna 400 Bad Request.
    - Test `GET /api/v1/audits` con `paginationKey` inválido retorna 400 Bad Request.
    - Test `GET /api/v1/audits/{chatId}` existente retorna 200 OK con detalle completo.
    - Test `GET /api/v1/audits/{chatId}` inexistente retorna 404 Not Found.
    - Test de preflight CORS sobre endpoints GET.
  - **Cubre:** R1, R2, R10, R11, R12, R13, R14, R15, R16, R18.

- [ ] **T10 — Crear prueba de integración de repositorio en `AuditResultRepositorySpecificationTest`.**
  - Crear `src/test/java/ec/com/technoloqie/auditbot/api/repository/AuditResultRepositorySpecificationTest.java`:
    - Probar combinaciones de filtros (`fromRegistrationDate`, `toRegistrationDate`, `assistantId`, `findingType`).
    - Probar paginación y ordenamiento sobre base de datos en memoria.
  - **Cubre:** R5, R6, R7, R8, R9.

- [ ] **T11 — Actualizar reglas de arquitectura en `ArchitectureRulesTest`.**
  - Modificar `src/test/java/ec/com/technoloqie/auditbot/api/ArchitectureRulesTest.java`:
    - Verificar que `IAuditQueryService` y `AuditChatRestController` no dependen de clases RabbitMQ / AMQP.
    - Verificar que los controladores no devuelven entidades JPA directamente.
  - **Cubre:** R19, R20.

- [ ] **T12 — Verificación final del build y suite de pruebas.**
  - Ejecutar `./mvnw clean verify` con Java 17 y asegurar 100% de tests en verde.
  - Validar que no quedan advertencias ni violaciones de arquitectura.
