package zhaizq.aio.sso.sdk;

import lombok.Getter;

@Getter
public class SsoException extends RuntimeException {
    private final int code;

    public SsoException(int code, String message) {
        super(message);
        this.code = code;
    }

    public SsoException(String message, Throwable cause) {
        super(message, cause);
        this.code = 502;
    }
}
