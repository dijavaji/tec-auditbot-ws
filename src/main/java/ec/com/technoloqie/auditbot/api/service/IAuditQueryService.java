package ec.com.technoloqie.auditbot.api.service;

import ec.com.technoloqie.auditbot.api.dto.AuditDetailResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditPageResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditQueryFilterDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSummaryDto;

/**
 * Puerto de servicio para consultas paginadas y de detalle de auditorías.
 */
public interface IAuditQueryService {

	/**
	 * Consulta resultados de auditoría de forma paginada aplicando filtros dinámicos.
	 *
	 * @param filter criterios de búsqueda y paginación
	 * @return respuesta paginada estructurada
	 */
	AuditPageResponseDto<AuditSummaryDto> findAudits(AuditQueryFilterDto filter);

	/**
	 * Obtiene el detalle consolidado de una conversación auditada.
	 *
	 * @param chatId identificador de la conversación
	 * @return detalle completo de la auditoría y sus hallazgos
	 */
	AuditDetailResponseDto getAuditDetailByChatId(String chatId);
}
