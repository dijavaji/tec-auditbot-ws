package ec.com.technoloqie.auditbot.api.repository.specification;

import java.time.Instant;

import org.springframework.data.jpa.domain.Specification;

import ec.com.technoloqie.auditbot.api.dto.AuditFindingType;
import ec.com.technoloqie.auditbot.api.model.AuditResult;

/**
 * Fábrica de especificaciones dinámicas JPA para consultas sobre {@link AuditResult}.
 */
public final class AuditResultSpecifications {

	private AuditResultSpecifications() {
	}

	public static Specification<AuditResult> createdDateAfterOrEqual(Instant from) {
		return (root, query, cb) -> from == null ? cb.conjunction() : cb.greaterThanOrEqualTo(root.get("createdDate"), from);
	}

	public static Specification<AuditResult> createdDateBeforeOrEqual(Instant to) {
		return (root, query, cb) -> to == null ? cb.conjunction() : cb.lessThanOrEqualTo(root.get("createdDate"), to);
	}

	public static Specification<AuditResult> hasAssistantId(String assistantId) {
		return (root, query, cb) -> (assistantId == null || assistantId.isBlank())
				? cb.conjunction()
				: cb.equal(root.get("assistantId"), assistantId.trim());
	}

	public static Specification<AuditResult> hasFindingType(AuditFindingType findingType) {
		return (root, query, cb) -> {
			if (findingType == null || findingType == AuditFindingType.ALL) {
				return cb.conjunction();
			}
			return switch (findingType) {
				case GAPS -> cb.greaterThan(root.get("gapsCount"), 0);
				case FRUSTRATION -> cb.isTrue(root.get("frustrationDetected"));
				case LOST_LEAD -> cb.isTrue(root.get("lostLeadDetected"));
				default -> cb.conjunction();
			};
		};
	}

	public static Specification<AuditResult> withFilters(Instant from, Instant to, String assistantId, AuditFindingType findingType) {
		Specification<AuditResult> spec = (root, query, cb) -> cb.conjunction();
		if (from != null) {
			spec = spec.and(createdDateAfterOrEqual(from));
		}
		if (to != null) {
			spec = spec.and(createdDateBeforeOrEqual(to));
		}
		if (assistantId != null && !assistantId.isBlank()) {
			spec = spec.and(hasAssistantId(assistantId));
		}
		if (findingType != null && findingType != AuditFindingType.ALL) {
			spec = spec.and(hasFindingType(findingType));
		}
		return spec;
	}
}
