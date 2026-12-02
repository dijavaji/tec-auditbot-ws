package ec.com.technoloqie.auditbot.api.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import ec.com.technoloqie.auditbot.api.commons.exception.AuditNotFoundException;
import ec.com.technoloqie.auditbot.api.dto.AuditDetailResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditFindingType;
import ec.com.technoloqie.auditbot.api.dto.AuditPageResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditQueryFilterDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSummaryDto;
import ec.com.technoloqie.auditbot.api.model.AuditGap;
import ec.com.technoloqie.auditbot.api.model.AuditRecommendation;
import ec.com.technoloqie.auditbot.api.model.AuditResult;
import ec.com.technoloqie.auditbot.api.model.AuditSentiment;
import ec.com.technoloqie.auditbot.api.model.AuditStatus;
import ec.com.technoloqie.auditbot.api.model.RecommendationType;
import ec.com.technoloqie.auditbot.api.model.SentimentLabel;
import ec.com.technoloqie.auditbot.api.repository.IAuditResultRepository;

@ExtendWith(MockitoExtension.class)
class AuditQueryServiceImplTest {

	@Mock
	private IAuditResultRepository auditResultRepository;

	private AuditQueryServiceImpl auditQueryService;

	@BeforeEach
	void setUp() {
		auditQueryService = new AuditQueryServiceImpl(auditResultRepository);
	}

	@Test
	void shouldMapPaginationKeyBase1ToPageIndexBase0() {
		AuditResult entity = buildSampleAuditResult("chat-1");
		Page<AuditResult> page = new PageImpl<>(List.of(entity));
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"2",
				10,
				null,
				null,
				null,
				null,
				AuditFindingType.ALL
		);

		AuditPageResponseDto<AuditSummaryDto> response = auditQueryService.findAudits(filter);

		ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
		verify(auditResultRepository).findAll(any(Specification.class), pageableCaptor.capture());

		Pageable pageable = pageableCaptor.getValue();
		assertEquals(1, pageable.getPageNumber());
		assertEquals(10, pageable.getPageSize());
		assertEquals("2", response.paginationKey());
		assertEquals(1, response.content().size());
	}

	@Test
	void shouldClampPageSizeToMaxLimit() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				500,
				null,
				null,
				null,
				null,
				null
		);

		auditQueryService.findAudits(filter);

		ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
		verify(auditResultRepository).findAll(any(Specification.class), pageableCaptor.capture());

		Pageable pageable = pageableCaptor.getValue();
		assertEquals(100, pageable.getPageSize());
	}

	@Test
	void shouldApplyDynamicOrderBySort() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				null,
				null,
				"startDate desc",
				null,
				null
		);

		auditQueryService.findAudits(filter);

		ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
		verify(auditResultRepository).findAll(any(Specification.class), pageableCaptor.capture());

		Sort.Order order = pageableCaptor.getValue().getSort().getOrderFor("createdDate");
		assertNotNull(order);
		assertEquals(Sort.Direction.DESC, order.getDirection());
	}

	@Test
	void shouldDefaultSortToCreatedDateDesc() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				null,
				null,
				null,
				null,
				null
		);

		auditQueryService.findAudits(filter);

		ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
		verify(auditResultRepository).findAll(any(Specification.class), pageableCaptor.capture());

		Sort.Order order = pageableCaptor.getValue().getSort().getOrderFor("createdDate");
		assertNotNull(order);
		assertEquals(Sort.Direction.DESC, order.getDirection());
	}

	@Test
	void shouldFilterByRegistrationDateRange() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				"2026-11-01",
				"2026-11-20",
				null,
				null,
				null
		);

		AuditPageResponseDto<AuditSummaryDto> response = auditQueryService.findAudits(filter);
		assertNotNull(response);
		verify(auditResultRepository).findAll(any(Specification.class), any(Pageable.class));
	}

	@Test
	void shouldFilterByAssistantId() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				null,
				null,
				null,
				"asst-support-01",
				null
		);

		AuditPageResponseDto<AuditSummaryDto> response = auditQueryService.findAudits(filter);
		assertNotNull(response);
		verify(auditResultRepository).findAll(any(Specification.class), any(Pageable.class));
	}

	@Test
	void shouldFilterByFindingType() {
		when(auditResultRepository.findAll(any(Specification.class), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				null,
				null,
				null,
				null,
				AuditFindingType.LOST_LEAD
		);

		AuditPageResponseDto<AuditSummaryDto> response = auditQueryService.findAudits(filter);
		assertNotNull(response);
		verify(auditResultRepository).findAll(any(Specification.class), any(Pageable.class));
	}

	@Test
	void shouldReturnFullAuditDetailWhenChatIdExists() {
		AuditResult entity = buildSampleAuditResult("chat-detail-1");
		when(auditResultRepository.findByChatId("chat-detail-1")).thenReturn(Optional.of(entity));

		AuditDetailResponseDto response = auditQueryService.getAuditDetailByChatId("chat-detail-1");

		assertNotNull(response);
		assertEquals("chat-detail-1", response.chatId());
		assertEquals("asst-test", response.assistantId());
		assertEquals(AuditStatus.COMPLETED, response.status());
		assertEquals(1, response.gaps().size());
		assertEquals("¿Tiene soporte?", response.gaps().get(0).questionText());
		assertEquals(1, response.sentiments().size());
		assertEquals(SentimentLabel.NEUTRAL, response.sentiments().get(0).label());
		assertEquals(1, response.recommendations().size());
		assertEquals(RecommendationType.NEW_FAQ, response.recommendations().get(0).type());
	}

	@Test
	void shouldThrowAuditNotFoundExceptionWhenChatIdDoesNotExist() {
		when(auditResultRepository.findByChatId("chat-unknown")).thenReturn(Optional.empty());

		assertThrows(AuditNotFoundException.class, () ->
				auditQueryService.getAuditDetailByChatId("chat-unknown"));
	}

	@Test
	void shouldThrowIllegalArgumentExceptionWhenPaginationKeyIsInvalid() {
		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"invalid-number",
				10,
				null,
				null,
				null,
				null,
				null
		);

		assertThrows(IllegalArgumentException.class, () -> auditQueryService.findAudits(filter));
	}

	@Test
	void shouldThrowIllegalArgumentExceptionWhenDateFormatIsInvalid() {
		AuditQueryFilterDto filter = new AuditQueryFilterDto(
				"1",
				10,
				"not-a-date",
				null,
				null,
				null,
				null
		);

		assertThrows(IllegalArgumentException.class, () -> auditQueryService.findAudits(filter));
	}

	private AuditResult buildSampleAuditResult(String chatId) {
		AuditResult result = new AuditResult();
		result.setAuditId("audit-uuid-1");
		result.setChatId(chatId);
		result.setAssistantId("asst-test");
		result.setStatus(AuditStatus.COMPLETED);
		result.setEventId("event-uuid-1");
		result.setAttemptCount(1);
		result.setFrustrationDetected(false);
		result.setLostLeadDetected(true);
		result.setLeadScore(new BigDecimal("0.750"));
		result.setLostLeadReason("No concretó");
		result.setGapsCount(1);
		result.setCreatedDate(Instant.now());
		result.setUpdatedDate(Instant.now());
		result.setAuditedDate(Instant.now());

		AuditGap gap = new AuditGap();
		gap.setGapId("gap-1");
		gap.setAuditResult(result);
		gap.setMessageId("msg-1");
		gap.setQuestionText("¿Tiene soporte?");
		gap.setConfidenceScore(new BigDecimal("0.900"));
		gap.setCreatedDate(Instant.now());
		result.setGaps(List.of(gap));

		AuditSentiment sentiment = new AuditSentiment();
		sentiment.setSentimentId("sent-1");
		sentiment.setAuditResult(result);
		sentiment.setMessageId("msg-1");
		sentiment.setLabel(SentimentLabel.NEUTRAL);
		sentiment.setScore(new BigDecimal("0.800"));
		sentiment.setSequenceOrder(1);
		sentiment.setCreatedDate(Instant.now());
		result.setSentiments(List.of(sentiment));

		AuditRecommendation rec = new AuditRecommendation();
		rec.setRecommendationId("rec-1");
		rec.setAuditResult(result);
		rec.setType(RecommendationType.NEW_FAQ);
		rec.setSuggestedText("Agregar FAQ soporte");
		rec.setOriginMessageId("msg-1");
		rec.setCreatedDate(Instant.now());
		result.setRecommendations(List.of(rec));

		return result;
	}
}
