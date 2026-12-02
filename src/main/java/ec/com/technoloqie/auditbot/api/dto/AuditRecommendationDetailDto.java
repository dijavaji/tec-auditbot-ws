package ec.com.technoloqie.auditbot.api.dto;

import ec.com.technoloqie.auditbot.api.model.RecommendationType;

/**
 * Detalle individual de una recomendación de mejora generada en la auditoría.
 *
 * @param recommendationId identificador único de la recomendación
 * @param type             tipo de recomendación (NEW_FAQ, ALTERNATIVE_FLOW)
 * @param suggestedText    contenido sugerido para resolver la incidencia
 * @param originMessageId  identificador opcional del mensaje origen
 */
public record AuditRecommendationDetailDto(
		String recommendationId,
		RecommendationType type,
		String suggestedText,
		String originMessageId
) {
}
