package ec.com.technoloqie.auditbot.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ec.com.technoloqie.auditbot.api.model.AuditStatus;

/**
 * Contenedor exhaustivo con el detalle completo de una conversación auditada.
 *
 * @param auditId             identificador único de la auditoría
 * @param chatId              identificador de la conversación auditada
 * @param assistantId         identificador del asistente IA
 * @param status              estado actual del ciclo de auditoría
 * @param eventId             identificador del evento AMQP procesado
 * @param attemptCount        número de intentos de procesamiento
 * @param frustrationDetected indicador de frustración detectada
 * @param lostLeadDetected    indicador de lead comercial perdido
 * @param leadScore           puntuación de oportunidad comercial
 * @param lostLeadReason      motivo de pérdida de oportunidad comercial
 * @param gapsCount           cantidad de brechas de conocimiento detectadas
 * @param errorMessage        mensaje de error si el estado es FAILED
 * @param createdDate         fecha de registro en UTC
 * @param updatedDate         fecha de última actualización en UTC
 * @param auditedDate         fecha de finalización en UTC
 * @param gaps                lista de brechas de conocimiento detectadas
 * @param sentiments          lista de clasificaciones de sentimiento por mensaje
 * @param recommendations     lista de recomendaciones de mejora generadas
 */
public record AuditDetailResponseDto(
		String auditId,
		String chatId,
		String assistantId,
		AuditStatus status,
		String eventId,
		int attemptCount,
		Boolean frustrationDetected,
		Boolean lostLeadDetected,
		BigDecimal leadScore,
		String lostLeadReason,
		Integer gapsCount,
		String errorMessage,
		Instant createdDate,
		Instant updatedDate,
		Instant auditedDate,
		List<AuditGapItemDto> gaps,
		List<AuditSentimentItemDto> sentiments,
		List<AuditRecommendationDetailDto> recommendations
) {
}
