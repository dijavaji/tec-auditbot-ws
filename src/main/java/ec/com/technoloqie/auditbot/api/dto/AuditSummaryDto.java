package ec.com.technoloqie.auditbot.api.dto;

import java.math.BigDecimal;
import java.time.Instant;

import ec.com.technoloqie.auditbot.api.model.AuditStatus;

/**
 * Proyección resumida de auditoría para listados paginados.
 *
 * @param auditId             identificador único de la auditoría
 * @param chatId              identificador de la conversación auditada
 * @param assistantId         identificador del asistente IA
 * @param status              estado actual del ciclo de auditoría
 * @param frustrationDetected indicador de frustración detectada
 * @param lostLeadDetected    indicador de lead comercial perdido
 * @param leadScore           puntuación de oportunidad comercial
 * @param lostLeadReason      motivo de pérdida de oportunidad
 * @param gapsCount           cantidad de brechas de conocimiento detectadas
 * @param errorMessage        mensaje de error legible en caso de fallo
 * @param createdDate         fecha de inicio/registro en UTC
 * @param auditedDate         fecha de finalización en UTC
 */
public record AuditSummaryDto(
		String auditId,
		String chatId,
		String assistantId,
		AuditStatus status,
		Boolean frustrationDetected,
		Boolean lostLeadDetected,
		BigDecimal leadScore,
		String lostLeadReason,
		Integer gapsCount,
		String errorMessage,
		Instant createdDate,
		Instant auditedDate
) {
}
