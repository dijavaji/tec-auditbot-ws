package ec.com.technoloqie.auditbot.api.dto;

import java.math.BigDecimal;

import ec.com.technoloqie.auditbot.api.model.SentimentLabel;

/**
 * Detalle individual de clasificación de sentimiento de un mensaje en la auditoría.
 *
 * @param sentimentId   identificador único del registro de sentimiento
 * @param messageId     identificador del mensaje analizado
 * @param label         clasificación emocional
 * @param score         puntuación de confianza del sentimiento
 * @param sequenceOrder posición secuencial del mensaje en la conversación
 */
public record AuditSentimentItemDto(
		String sentimentId,
		String messageId,
		SentimentLabel label,
		BigDecimal score,
		int sequenceOrder
) {
}
