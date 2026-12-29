package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Типізована помилка зовнішнього сервісу без залежності від HTTP-адаптера. */
public class ExternalServiceException extends RuntimeException {

    public enum Kind {
        INVALID_RESPONSE,
        UNAVAILABLE,
        TIMEOUT
    }

    private final Kind kind;

    public ExternalServiceException(String message, Kind kind) {
        super(message);
        this.kind = requireKind(kind);
    }

    public ExternalServiceException(String message, Kind kind, Throwable cause) {
        super(message, cause);
        this.kind = requireKind(kind);
    }

    public Kind kind() {
        return kind;
    }

    private static Kind requireKind(Kind kind) {
        if (kind == null) {
            throw new IllegalArgumentException("Тип зовнішньої помилки є обов'язковим");
        }
        return kind;
    }
}
