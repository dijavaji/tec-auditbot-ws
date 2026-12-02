package ec.com.technoloqie.auditbot.api.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import ec.com.technoloqie.auditbot.api.dto.AuditFindingType;
import ec.com.technoloqie.auditbot.api.model.AuditResult;
import ec.com.technoloqie.auditbot.api.model.AuditStatus;
import ec.com.technoloqie.auditbot.api.repository.specification.AuditResultSpecifications;

@SpringBootTest
@ActiveProfiles("local")
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:auditspectest;DB_CLOSE_DELAY=-1;MODE=MySQL",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.flyway.enabled=false",
		"spring.rabbitmq.host=127.0.0.1",
		"spring.rabbitmq.port=5672",
		"spring.rabbitmq.username=rabbitmq",
		"spring.rabbitmq.password=Password.1",
		"spring.rabbitmq.listener.simple.auto-startup=false",
		"spring.ai.openai.api-key=ollama",
		"spring.ai.openai.chat.base-url=http://localhost:11434/v1"
})
@Transactional
class AuditResultRepositorySpecificationTest {

	@Autowired
	private IAuditResultRepository repository;

	private Instant t1;
	private Instant t2;
	private Instant t3;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
		t1 = Instant.parse("2026-11-01T10:00:00Z");
		t2 = Instant.parse("2026-11-10T10:00:00Z");
		t3 = Instant.parse("2026-11-20T10:00:00Z");

		// Record 1: asst-sales, t1, gaps=2, frustration=false, lostLead=false
		AuditResult r1 = buildRecord("chat-spec-1", "asst-sales", t1, 2, false, false);
		// Record 2: asst-support, t2, gaps=0, frustration=true, lostLead=false
		AuditResult r2 = buildRecord("chat-spec-2", "asst-support", t2, 0, true, false);
		// Record 3: asst-sales, t3, gaps=0, frustration=false, lostLead=true
		AuditResult r3 = buildRecord("chat-spec-3", "asst-sales", t3, 0, false, true);

		repository.save(r1);
		repository.save(r2);
		repository.save(r3);
	}

	@Test
	void shouldFilterByDateRange() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				Instant.parse("2026-11-05T00:00:00Z"),
				Instant.parse("2026-11-15T23:59:59Z"),
				null,
				null
		);

		Page<AuditResult> page = repository.findAll(spec, PageRequest.of(0, 10));

		assertThat(page.getTotalElements()).isEqualTo(1);
		assertThat(page.getContent().get(0).getChatId()).isEqualTo("chat-spec-2");
	}

	@Test
	void shouldFilterByAssistantId() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				null, null, "asst-sales", null
		);

		Page<AuditResult> page = repository.findAll(spec, PageRequest.of(0, 10));

		assertThat(page.getTotalElements()).isEqualTo(2);
		assertThat(page.getContent()).extracting(AuditResult::getAssistantId)
				.containsOnly("asst-sales");
	}

	@Test
	void shouldFilterByFindingTypeGaps() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				null, null, null, AuditFindingType.GAPS
		);

		Page<AuditResult> page = repository.findAll(spec, PageRequest.of(0, 10));

		assertThat(page.getTotalElements()).isEqualTo(1);
		assertThat(page.getContent().get(0).getChatId()).isEqualTo("chat-spec-1");
	}

	@Test
	void shouldFilterByFindingTypeFrustration() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				null, null, null, AuditFindingType.FRUSTRATION
		);

		Page<AuditResult> page = repository.findAll(spec, PageRequest.of(0, 10));

		assertThat(page.getTotalElements()).isEqualTo(1);
		assertThat(page.getContent().get(0).getChatId()).isEqualTo("chat-spec-2");
	}

	@Test
	void shouldFilterByFindingTypeLostLead() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(
				null, null, null, AuditFindingType.LOST_LEAD
		);

		Page<AuditResult> page = repository.findAll(spec, PageRequest.of(0, 10));

		assertThat(page.getTotalElements()).isEqualTo(1);
		assertThat(page.getContent().get(0).getChatId()).isEqualTo("chat-spec-3");
	}

	@Test
	void shouldSortByCreatedDateDescending() {
		Specification<AuditResult> spec = AuditResultSpecifications.withFilters(null, null, null, null);

		Page<AuditResult> page = repository.findAll(
				spec,
				PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdDate"))
		);

		assertThat(page.getTotalElements()).isEqualTo(3);
		assertThat(page.getContent().get(0).getChatId()).isEqualTo("chat-spec-3");
		assertThat(page.getContent().get(1).getChatId()).isEqualTo("chat-spec-2");
		assertThat(page.getContent().get(2).getChatId()).isEqualTo("chat-spec-1");
	}

	private AuditResult buildRecord(String chatId, String assistantId, Instant createdAt, int gaps, boolean frustration, boolean lostLead) {
		AuditResult r = new AuditResult();
		r.setAuditId(UUID.randomUUID().toString());
		r.setChatId(chatId);
		r.setAssistantId(assistantId);
		r.setStatus(AuditStatus.COMPLETED);
		r.setEventId(UUID.randomUUID().toString());
		r.setAttemptCount(1);
		r.setCreatedDate(createdAt);
		r.setUpdatedDate(createdAt);
		r.setAuditedDate(createdAt.plusSeconds(5));
		r.setGapsCount(gaps);
		r.setFrustrationDetected(frustration);
		r.setLostLeadDetected(lostLead);
		if (lostLead) {
			r.setLeadScore(new BigDecimal("0.800"));
			r.setLostLeadReason("Perdió compra");
		}
		return r;
	}
}
