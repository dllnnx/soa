package ru.itmo.movies.soap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.interceptor.EndpointInterceptorAdapter;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpServletConnection;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.ErrorCode;

@Component
class InternalTokenInterceptor extends EndpointInterceptorAdapter {
    private final String expectedToken;

    InternalTokenInterceptor(@Value("${movies.internal-token:}") String expectedToken) {
        this.expectedToken = expectedToken;
    }

    @Override
    public boolean handleRequest(MessageContext message, Object endpoint) {
        if (expectedToken.isBlank()) {
            throw new ApiException(ErrorCode.OPERATION_UNAVAILABLE, "Нет MOVIES_INTERNAL_TOKEN в env");
        }
        var context = TransportContextHolder.getTransportContext();
        String token = context != null && context.getConnection() instanceof HttpServletConnection connection
                ? connection.getHttpServletRequest().getHeader("X-Internal-Token") : null;
        if (token == null || !MessageDigest.isEqual(expectedToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ErrorCode.INTERNAL_UNAUTHORIZED, "Неверный токен внутреннего API");
        }
        return true;
    }
}
