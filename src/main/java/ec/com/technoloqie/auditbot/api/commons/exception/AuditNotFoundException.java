package ec.com.technoloqie.auditbot.api.commons.exception;

/**
 * Excepción lanzada cuando no se encuentra ningún registro de auditoría
 * asociado al identificador de conversación consultado.
 */
public final class AuditNotFoundException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final String chatId;

	public AuditNotFoundException(String chatId) {
		super("No se encontró ningún registro de auditoría para la conversación solicitada: " + chatId);
		this.chatId = chatId;
	}

	public String getChatId() {
		return chatId;
	}
}
