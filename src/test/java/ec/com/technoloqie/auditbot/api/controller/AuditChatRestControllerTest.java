package ec.com.technoloqie.auditbot.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import ec.com.technoloqie.auditbot.api.commons.exception.AuditNotFoundException;
import ec.com.technoloqie.auditbot.api.commons.exception.AuditPublicationException;
import ec.com.technoloqie.auditbot.api.commons.exception.InvalidAuditRequestException;
import ec.com.technoloqie.auditbot.api.config.JwtTokenValidator;
import ec.com.technoloqie.auditbot.api.config.SecurityConfiguration;
import ec.com.technoloqie.auditbot.api.controller.advice.AuditChatControllerAdvice;
import ec.com.technoloqie.auditbot.api.dto.AuditConversationDto;
import ec.com.technoloqie.auditbot.api.dto.AuditDetailResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditGapItemDto;
import ec.com.technoloqie.auditbot.api.dto.AuditMessageDto;
import ec.com.technoloqie.auditbot.api.dto.AuditPageResponseDto;
import ec.com.technoloqie.auditbot.api.dto.AuditQueryFilterDto;
import ec.com.technoloqie.auditbot.api.dto.AuditRecommendationDetailDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSentimentItemDto;
import ec.com.technoloqie.auditbot.api.dto.AuditSummaryDto;
import ec.com.technoloqie.auditbot.api.dto.ConversationAuditSubmissionResponseDto;
import ec.com.technoloqie.auditbot.api.model.AuditStatus;
import ec.com.technoloqie.auditbot.api.model.RecommendationType;
import ec.com.technoloqie.auditbot.api.model.SentimentLabel;
import ec.com.technoloqie.auditbot.api.service.IAuditQueryService;
import ec.com.technoloqie.auditbot.api.service.IConversationAuditSubmissionService;

@WebMvcTest(AuditChatRestController.class)
@Import({SecurityConfiguration.class, JwtTokenValidator.class, AuditChatControllerAdvice.class})
class AuditChatRestControllerTest {

	private static final Instant FIXED_NOW = Instant.parse("2026-11-25T11:00:00Z");

	@Autowired
	private MockMvc mockMvc;

	private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

	@Autowired
	private JwtTokenValidator jwtTokenValidator;

	@MockitoBean
	private IConversationAuditSubmissionService submissionService;

	@MockitoBean
	private IAuditQueryService auditQueryService;

	@MockitoBean
	private Clock clock;

	private String validToken;

	@BeforeEach
	void setUp() {
		when(clock.instant()).thenReturn(FIXED_NOW);
		validToken = jwtTokenValidator.generateToken("test-user", 60000);
	}

	@Test
	void shouldAllowPublicAccessToGetAuditEndpoints() throws Exception {
		AuditPageResponseDto<AuditSummaryDto> emptyPage = new AuditPageResponseDto<>(
				List.of(), "1", 10, 0L, 0, true
		);
		when(auditQueryService.findAudits(any())).thenReturn(emptyPage);

		mockMvc.perform(get("/api/v1/audits")
						.param("pageSize", "10")
						.param("paginationKey", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paginationKey").value("1"))
				.andExpect(jsonPath("$.pageSize").value(10))
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void shouldReturn400WhenRequiredParametersAreMissing() throws Exception {
		mockMvc.perform(get("/api/v1/audits"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.error").value("Bad Request"));
	}

	@Test
	void shouldReturn400WhenParameterFormatIsInvalid() throws Exception {
		when(auditQueryService.findAudits(any()))
				.thenThrow(new IllegalArgumentException("paginationKey debe ser un número entero mayor o igual a 1"));

		mockMvc.perform(get("/api/v1/audits")
						.param("pageSize", "10")
						.param("paginationKey", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.error").value("Bad Request"))
				.andExpect(jsonPath("$.invalidFields[0]").value("paginationKey debe ser un número entero mayor o igual a 1"));
	}

	@Test
	void shouldReturnPaginatedAuditSummaries() throws Exception {
		AuditSummaryDto summary = new AuditSummaryDto(
				"audit-1",
				"chat-101",
				"asst-1",
				AuditStatus.COMPLETED,
				false,
				true,
				new BigDecimal("0.850"),
				"Venta perdida",
				1,
				null,
				FIXED_NOW,
				FIXED_NOW.plusSeconds(10)
		);
		AuditPageResponseDto<AuditSummaryDto> page = new AuditPageResponseDto<>(
				List.of(summary), "1", 10, 1L, 1, true
		);
		when(auditQueryService.findAudits(any())).thenReturn(page);

		mockMvc.perform(get("/api/v1/audits")
						.param("pageSize", "10")
						.param("paginationKey", "1")
						.param("fromRegistrationDate", "2026-11-01")
						.param("toRegistrationDate", "2026-11-20")
						.param("assistantId", "asst-1")
						.param("findingType", "LOST_LEAD")
						.param("orderBy", "startDate desc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].chatId").value("chat-101"))
				.andExpect(jsonPath("$.content[0].assistantId").value("asst-1"))
				.andExpect(jsonPath("$.content[0].status").value("COMPLETED"))
				.andExpect(jsonPath("$.content[0].lostLeadDetected").value(true));
	}

	@Test
	void shouldReturnFullAuditDetailWhenChatIdExists() throws Exception {
		AuditGapItemDto gap = new AuditGapItemDto("gap-1", "msg-1", "¿Precio?", new BigDecimal("0.900"));
		AuditSentimentItemDto sentiment = new AuditSentimentItemDto("sent-1", "msg-1", SentimentLabel.NEUTRAL, new BigDecimal("0.800"), 1);
		AuditRecommendationDetailDto rec = new AuditRecommendationDetailDto("rec-1", RecommendationType.NEW_FAQ, "Agregar FAQ", "msg-1");

		AuditDetailResponseDto detail = new AuditDetailResponseDto(
				"audit-1",
				"chat-123",
				"asst-1",
				AuditStatus.COMPLETED,
				"evt-1",
				1,
				false,
				false,
				null,
				null,
				1,
				null,
				FIXED_NOW,
				FIXED_NOW,
				FIXED_NOW,
				List.of(gap),
				List.of(sentiment),
				List.of(rec)
		);
		when(auditQueryService.getAuditDetailByChatId("chat-123")).thenReturn(detail);

		mockMvc.perform(get("/api/v1/audits/chat-123"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.chatId").value("chat-123"))
				.andExpect(jsonPath("$.assistantId").value("asst-1"))
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.gaps[0].questionText").value("¿Precio?"))
				.andExpect(jsonPath("$.sentiments[0].label").value("NEUTRAL"))
				.andExpect(jsonPath("$.recommendations[0].type").value("NEW_FAQ"));
	}

	@Test
	void shouldReturn404WhenChatIdDoesNotExist() throws Exception {
		when(auditQueryService.getAuditDetailByChatId("chat-unknown"))
				.thenThrow(new AuditNotFoundException("chat-unknown"));

		mockMvc.perform(get("/api/v1/audits/chat-unknown"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.error").value("Not Found"))
				.andExpect(jsonPath("$.invalidFields[0]").value("chatId: chat-unknown"));
	}

	@Test
	void shouldReturnCorsHeadersForAuditQueries() throws Exception {
		mockMvc.perform(options("/api/v1/audits")
						.header("Origin", "http://127.0.0.1:3000")
						.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isOk())
				.andExpect(header().exists("Access-Control-Allow-Origin"));
	}

	@Test
	void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
		AuditConversationDto body = new AuditConversationDto("c1", "a1", FIXED_NOW, null, List.of());

		mockMvc.perform(post("/api/v1/audits/conversations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(body)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.error").value("Unauthorized"));
	}

	@Test
	void shouldReturn401WhenTokenIsInvalid() throws Exception {
		AuditConversationDto body = new AuditConversationDto("c1", "a1", FIXED_NOW, null, List.of());

		mockMvc.perform(post("/api/v1/audits/conversations")
						.header("Authorization", "Bearer invalid-token-sample")
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(body)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void shouldAcceptValidConversationAndReturn202() throws Exception {
		AuditMessageDto message = new AuditMessageDto("msg-1", "USER", "Hola", FIXED_NOW);
		AuditConversationDto conversation = new AuditConversationDto(
				"chat-123",
				"asst-1",
				FIXED_NOW,
				FIXED_NOW.plusSeconds(30),
				List.of(message)
		);

		UUID eventId = UUID.randomUUID();
		ConversationAuditSubmissionResponseDto responseDto = new ConversationAuditSubmissionResponseDto(
				eventId,
				"chat-123",
				"ACCEPTED",
				"Solicitud de auditoría recibida y enviada a procesamiento asíncrono",
				FIXED_NOW
		);

		when(submissionService.submitConversation(any())).thenReturn(responseDto);

		mockMvc.perform(post("/api/v1/audits/conversations")
						.header("Authorization", "Bearer " + validToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(conversation)))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.eventId").value(eventId.toString()))
				.andExpect(jsonPath("$.chatId").value("chat-123"))
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.submittedAt").value(FIXED_NOW.toString()));
	}

	@Test
	void shouldReturn400WhenPayloadIsInvalid() throws Exception {
		AuditConversationDto invalidConv = new AuditConversationDto("", "asst-1", FIXED_NOW, null, List.of());

		when(submissionService.submitConversation(any()))
				.thenThrow(new InvalidAuditRequestException(List.of("conversation.chatId", "conversation.messages")));

		mockMvc.perform(post("/api/v1/audits/conversations")
						.header("Authorization", "Bearer " + validToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(invalidConv)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.error").value("Bad Request"))
				.andExpect(jsonPath("$.invalidFields[0]").value("conversation.chatId"))
				.andExpect(jsonPath("$.invalidFields[1]").value("conversation.messages"));
	}

	@Test
	void shouldReturn400WhenJsonIsMalformed() throws Exception {
		mockMvc.perform(post("/api/v1/audits/conversations")
						.header("Authorization", "Bearer " + validToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{malformed-json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.error").value("Bad Request"));
	}

	@Test
	void shouldReturn502WhenRabbitMqFails() throws Exception {
		AuditMessageDto message = new AuditMessageDto("msg-1", "USER", "¿Precios?", FIXED_NOW);
		AuditConversationDto conversation = new AuditConversationDto("chat-999", "asst-1", FIXED_NOW, null, List.of(message));

		when(submissionService.submitConversation(any()))
				.thenThrow(new AuditPublicationException(UUID.randomUUID(), "broker caído"));

		mockMvc.perform(post("/api/v1/audits/conversations")
						.header("Authorization", "Bearer " + validToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(conversation)))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.status").value(502))
				.andExpect(jsonPath("$.error").value("Bad Gateway"));
	}

	@Test
	void shouldSupportCorsForConfiguredOrigin() throws Exception {
		mockMvc.perform(options("/api/v1/audits/conversations")
						.header("Origin", "http://127.0.0.1:3000")
						.header("Access-Control-Request-Method", "POST"))
				.andExpect(status().isOk())
				.andExpect(header().exists("Access-Control-Allow-Origin"));
	}
}
