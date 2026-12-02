package ec.com.technoloqie.auditbot.api.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ec.com.technoloqie.auditbot.api.commons.exception.AuditNotFoundException;
import ec.com.technoloqie.auditbot.api.dto.AuditDetailResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditGapItemDto;
import ec.com.technoloqie.auditbot.api.dto.AuditPageResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditQueryFilterDto;
import ec.com.technoloqie.auditbot.api.dto.AuditRecommendationDetailDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSentimentItemDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSummaryDto;
import ec.com.technoloqie.auditbot.api.model.AuditResult;
import ec.com.technoloqie.auditbot.api.repository.IAuditResultRepository;
import ec.com.technoloqie.auditbot.api.repository.specification.AuditResultSpecifications;
import ec.com.technoloqie.auditbot.api.service.IAuditQueryService;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementación de {@link IAuditQueryService} para consultas dinámicas y paginadas de auditorías.
 */
@Service
@Transactional(readOnly = true)
@Slf4j
public class AuditQueryServiceImpl implements IAuditQueryService {

	private static final int DEFAULT_PAGE_SIZE = 10;
	private static final int MAX_PAGE_SIZE = 100;
	private static final String DEFAULT_SORT_PROPERTY = "createdDate";

	private final IAuditResultRepository auditResultRepository;

	public AuditQueryServiceImpl(IAuditResultRepository auditResultRepository) {
		this.auditResultRepository = auditResultRepository;
	}

	@Override
	public AuditPageResponseDto<AuditSummaryDto> findAudits(AuditQueryFilterDto filter) {
		if (filter == null) {
			throw new IllegalArgumentException("El filtro de consulta no puede ser nulo");
		}

		int pageIndex = resolvePageIndex(filter.paginationKey());
		int pageSize = resolvePageSize(filter.pageSize());
		Sort sort = resolveSort(filter.orderBy());

		Instant fromInstant = parseDateBoundary(filter.fromRegistrationDate(), false, "fromRegistrationDate");
		Instant toInstant = parseDateBoundary(filter.toRegistrationDate(), true, "toRegistrationDate");

		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				fromInstant,
				toInstant,
				filter.assistantId(),
				filter.findingType()
		);

		Pageable pageable = PageRequest.of(pageIndex, pageSize, sort);
		Page<AuditResult> resultPage = auditResultRepository.findAll(spec, pageable);

		List<AuditSummaryDto> items = resultPage.getContent().stream()
				.map(this::toSummaryDto)
				.toList();

		log.info("Consulta paginada ejecutada. pageIndex={}, pageSize={}, totalElements={}, totalPages={}",
				pageIndex, pageSize, resultPage.getTotalElements(), resultPage.getTotalPages());

		return new AuditPageResponseDto<>(
				items,
				filter.paginationKey() != null ? filter.paginationKey() : "1",
				pageSize,
				resultPage.getTotalElements(),
				resultPage.getTotalPages(),
				resultPage.isLast()
		);
	}

	@Override
	public AuditDetailResponseDto getAuditDetailByChatId(String chatId) {
		if (chatId == null || chatId.isBlank()) {
			throw new IllegalArgumentException("El identificador chatId no puede ser nulo ni vacío");
		}

		AuditResult auditResult = auditResultRepository.findByChatId(chatId.trim())
				.orElseThrow(() -> new AuditNotFoundException(chatId.trim()));

		log.info("Detalle de auditoría recuperado exitosamente para chatId={}", chatId);
		return toDetailDto(auditResult);
	}

	private int resolvePageIndex(String paginationKey) {
		if (paginationKey == null || paginationKey.isBlank()) {
			throw new IllegalArgumentException("El parámetro paginationKey es obligatorio");
		}
		try {
			int pageNumber = Integer.parseInt(paginationKey.trim());
			if (pageNumber < 1) {
				throw new IllegalArgumentException("paginationKey debe ser un número entero mayor o igual a 1");
			}
			return pageNumber - 1;
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("paginationKey debe ser un número entero válido mayor o igual a 1", ex);
		}
	}

	private int resolvePageSize(Integer pageSize) {
		if (pageSize == null || pageSize <= 0) {
			return DEFAULT_PAGE_SIZE;
		}
		return Math.min(pageSize, MAX_PAGE_SIZE);
	}

	private Sort resolveSort(String orderBy) {
		if (orderBy == null || orderBy.isBlank()) {
			return Sort.by(Sort.Direction.DESC, DEFAULT_SORT_PROPERTY);
		}

		String trimmed = orderBy.trim();
		boolean isDesc = trimmed.toLowerCase().endsWith(" desc");
		String property = isDesc ? trimmed.substring(0, trimmed.length() - 5).trim() : trimmed;

		if ("startDate".equalsIgnoreCase(property) || "createdDate".equalsIgnoreCase(property)) {
			property = DEFAULT_SORT_PROPERTY;
		} else if ("auditedDate".equalsIgnoreCase(property)) {
			property = "auditedDate";
		} else if ("chatId".equalsIgnoreCase(property)) {
			property = "chatId";
		}

		Sort.Direction direction = isDesc ? Sort.Direction.DESC : Sort.Direction.ASC;
		return Sort.by(direction, property);
	}

	private Instant parseDateBoundary(String dateStr, boolean endOfDay, String fieldName) {
		if (dateStr == null || dateStr.isBlank()) {
			return null;
		}
		String trimmed = dateStr.trim();
		try {
			if (trimmed.contains("T") || trimmed.endsWith("Z")) {
				return Instant.parse(trimmed);
			}
			LocalDate localDate = LocalDate.parse(trimmed);
			if (endOfDay) {
				return localDate.atTime(LocalTime.MAX).atZone(ZoneOffset.UTC).toInstant();
			}
			return localDate.atStartOfDay(ZoneOffset.UTC).toInstant();
		} catch (DateTimeParseException ex) {
			throw new IllegalArgumentException("Formato de fecha inválido para " + fieldName + ": " + dateStr, ex);
		}
	}

	private AuditSummaryDto toSummaryDto(AuditResult entity) {
		return new AuditSummaryDto(
				entity.getAuditId(),
				entity.getChatId(),
				entity.getAssistantId(),
				entity.getStatus(),
				entity.getFrustrationDetected(),
				entity.getLostLeadDetected(),
				entity.getLeadScore(),
				entity.getLostLeadReason(),
				entity.getGapsCount(),
				entity.getErrorMessage(),
				entity.getCreatedDate(),
				entity.getAuditedDate()
		);
	}

	private AuditDetailResponseDto toDetailDto(AuditResult entity) {
		List<AuditGapItemDto> gapDtos = entity.getGaps() == null ? Collections.emptyList() :
				entity.getGaps().stream()
						.map(g -> new AuditGapItemDto(g.getGapId(), g.getMessageId(), g.getQuestionText(), g.getConfidenceScore()))
						.toList();

		List<AuditSentimentItemDto> sentimentDtos = entity.getSentiments() == null ? Collections.emptyList() :
				entity.getSentiments().stream()
						.map(s -> new AuditSentimentItemDto(s.getSentimentId(), s.getMessageId(), s.getLabel(), s.getScore(), s.getSequenceOrder()))
						.toList();

		List<AuditRecommendationDetailDto> recommendationDtos = entity.getRecommendations() == null ? Collections.emptyList() :
				entity.getRecommendations().stream()
						.map(r -> new AuditRecommendationDetailDto(r.getRecommendationId(), r.getType(), r.getSuggestedText(), r.getOriginMessageId()))
						.toList();

		return new AuditDetailResponseDto(
				entity.getAuditId(),
				entity.getChatId(),
				entity.getAssistantId(),
				entity.getStatus(),
				entity.getEventId(),
				entity.getAttemptCount(),
				entity.getFrustrationDetected(),
				entity.getLostLeadDetected(),
				entity.getLeadScore(),
				entity.getLostLeadReason(),
				entity.getGapsCount(),
				entity.getErrorMessage(),
				entity.getCreatedDate(),
				entity.getUpdatedDate(),
				entity.getAuditedDate(),
				gapDtos,
				sentimentDtos,
				recommendationDtos
		);
	}
}
