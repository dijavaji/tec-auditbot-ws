package ec.com.technoloqie.auditbot.api.dto;

import java.math.BigDecimal;

/**
 * Detalle individual de una brecha de conocimiento identificada en la auditoría.
 *
 * @param gapId           identificador único de la brecha
 * @param messageId       identificador del mensaje origen
 * @param questionText    texto de la pregunta no respondida adecuadamente
 * @param confidenceScore puntuación de confianza de la clasificación IA
 */
public record AuditGapItemDto(
		String gapId,
		String messageId,
		String questionText,
		BigDecimal confidenceScore
) {
}
