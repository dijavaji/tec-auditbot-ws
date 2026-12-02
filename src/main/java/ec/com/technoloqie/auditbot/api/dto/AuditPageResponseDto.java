package ec.com.technoloqie.auditbot.api.dto;

import java.util.List;

/**
 * Contenedor genérico de respuesta paginada estructurada.
 *
 * @param <T>           tipo de elemento en la página
 * @param content       elementos contenidos en la página actual
 * @param paginationKey clave de la página consultada (base 1)
 * @param pageSize      tamaño de página configurado
 * @param totalElements cantidad total de elementos encontrados
 * @param totalPages    cantidad total de páginas disponibles
 * @param isLast        indica si es la última página
 */
public record AuditPageResponseDto<T>(
		List<T> content,
		String paginationKey,
		int pageSize,
		long totalElements,
		int totalPages,
		boolean isLast
) {
}
