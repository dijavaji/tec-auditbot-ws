package ec.com.technoloqie.auditbot.api.dto;

/**
 * Contenedor inmutable de parámetros de consulta para listados paginados de auditorías.
 *
 * @param paginationKey        clave de paginación en base 1
 * @param pageSize             número de elementos por página
 * @param fromRegistrationDate fecha inicial en formato ISO-8601 UTC
 * @param toRegistrationDate   fecha final en formato ISO-8601 UTC
 * @param orderBy              criterio de ordenamiento dinámico
 * @param assistantId          filtro opcional por asistente
 * @param findingType          filtro opcional por tipo de hallazgo
 */
public record AuditQueryFilterDto(
		String paginationKey,
		Integer pageSize,
		String fromRegistrationDate,
		String toRegistrationDate,
		String orderBy,
		String assistantId,
		AuditFindingType findingType
) {
}
