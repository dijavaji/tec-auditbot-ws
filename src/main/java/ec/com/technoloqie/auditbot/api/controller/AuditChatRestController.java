package ec.com.technoloqie.auditbot.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ec.com.technoloqie.auditbot.api.dto.AuditConversationDto;
import ec.com.technoloqie.auditbot.api.dto.AuditDetailResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditFindingType;
import ec.com.technoloqie.auditbot.api.dto.AuditPageResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditQueryFilterDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSummaryDto;
import ec.com.technoloqie.auditbot.api.dto.ConversationAuditSubmissionResponseDto;
import ec.com.technoloqie.auditbot.api.service.IAuditQueryService;
import ec.com.technoloqie.auditbot.api.service.IConversationAuditSubmissionService;
import lombok.extern.slf4j.Slf4j;

/**
 * Controlador REST para recepción de solicitudes de auditoría y consulta de resultados.
 */
@CrossOrigin(origins = "${ec.com.technoloqie.chatbot.app.url}")
@RestController
@RequestMapping("${ec.com.technoloqie.auditbot.api.prefix}/audits")
@Slf4j
public class AuditChatRestController {

	private final IConversationAuditSubmissionService submissionService;
	private final IAuditQueryService auditQueryService;

	public AuditChatRestController(
			IConversationAuditSubmissionService submissionService,
			IAuditQueryService auditQueryService) {
		this.submissionService = submissionService;
		this.auditQueryService = auditQueryService;
	}

	/**
	 * Endpoint para consultar resultados de auditoría paginados aplicando filtros dinámicos.
	 *
	 * @param pageSize             cantidad de elementos por página (requerido)
	 * @param paginationKey        clave de la página en base 1 (requerido)
	 * @param fromRegistrationDate fecha desde en formato ISO-8601 (opcional)
	 * @param toRegistrationDate   fecha hasta en formato ISO-8601 (opcional)
	 * @param orderBy              criterio de ordenamiento dinámico (opcional)
	 * @param assistantId          filtro opcional por identificador de asistente
	 * @param findingType          filtro opcional por tipo de hallazgo
	 * @return respuesta paginada con HTTP 200 OK
	 */
	@GetMapping
	public ResponseEntity<AuditPageResponseDto<AuditSummaryDto>> getAudits(
			@RequestParam(name = "pageSize") Integer pageSize,
			@RequestParam(name = "paginationKey") String paginationKey,
			@RequestParam(name = "fromRegistrationDate", required = false) String fromRegistrationDate,
			@RequestParam(name = "toRegistrationDate", required = false) String toRegistrationDate,
			@RequestParam(name = "orderBy", required = false) String orderBy,
			@RequestParam(name = "assistantId", required = false) String assistantId,
			@RequestParam(name = "findingType", required = false, defaultValue = "ALL") AuditFindingType findingType) {
		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				paginationKey,
				pageSize,
				fromRegistrationDate,
				toRegistrationDate,
				orderBy,
				assistantId,
				findingType
		);
		AuditPageResponseDto<AuditSummaryDto> response = auditQueryService.findAudits(filter);
		return ResponseEntity.ok(response);
	}

	/**
	 * Endpoint para consultar el detalle completo de una conversación auditada.
	 *
	 * @param chatId identificador de la conversación auditada
	 * @return detalle completo de la auditoría y sus colecciones hijas con HTTP 200 OK
	 */
	@GetMapping("/{chatId}")
	public ResponseEntity<AuditDetailResponseDto> getAuditDetail(@PathVariable String chatId) {
		AuditDetailResponseDto response = auditQueryService.getAuditDetailByChatId(chatId);
		return ResponseEntity.ok(response);
	}

	/**
	 * Endpoint de ingesta segura para recibir y encolar conversaciones completas a auditar.
	 *
	 * @param conversation payload de la conversación a auditar
	 * @return confirmación de la admisión asíncrona con HTTP 202 Accepted
	 */
	@PostMapping("/conversations")
	public ResponseEntity<ConversationAuditSubmissionResponseDto> submitConversation(
			@RequestBody AuditConversationDto conversation) {
		ConversationAuditSubmissionResponseDto response = submissionService.submitConversation(conversation);
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
	}
}
