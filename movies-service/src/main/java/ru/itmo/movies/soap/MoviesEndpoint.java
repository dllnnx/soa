package ru.itmo.movies.soap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpServletConnection;
import org.w3c.dom.Element;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.ErrorCode;
import ru.itmo.movies.error.FieldError;
import ru.itmo.movies.model.MovieFilter;
import ru.itmo.movies.model.MovieInput;
import ru.itmo.movies.model.MpaaRating;
import ru.itmo.movies.operation.OperationCommand;
import ru.itmo.movies.operation.OperationService;
import ru.itmo.movies.repository.SortOrder;
import ru.itmo.movies.service.MovieService;

import static ru.itmo.movies.soap.SoapPayloads.NAMESPACE;
import static ru.itmo.movies.soap.SoapPayloads.invalidRequest;

@Endpoint
public class MoviesEndpoint {
    private static final String SCREENWRITER_NAME = "^[a-zA-Zа-яА-ЯЁё0-9 .,:!?()&-]{1,255}$";

    private final MovieService movies;
    private final OperationService operations;
    private final SoapPayloads payloads;
    private final Validator validator;
    private final String expectedToken;

    MoviesEndpoint(MovieService movies, OperationService operations, SoapPayloads payloads,
                   Validator validator, @Value("${movies.internal-token:}") String expectedToken) {
        this.movies = movies;
        this.operations = operations;
        this.payloads = payloads;
        this.validator = validator;
        this.expectedToken = expectedToken;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "CreateMovieRequest")
    public Element create(@RequestPayload Element request) {
        var input = parameters(request, "movie");
        return payloads.response("CreateMovieResponse", movies.create(model(input, "movie", MovieInput.class)));
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetMovieRequest")
    public Element get(@RequestPayload Element request) {
        var input = parameters(request, "movieId");
        return payloads.response("GetMovieResponse", movies.getById(number(input, "movieId", null, 1, Integer.MAX_VALUE)));
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "UpdateMovieRequest")
    public Element update(@RequestPayload Element request) {
        var input = parameters(request, "movieId", "movie");
        return payloads.response("UpdateMovieResponse", movies.update(
                number(input, "movieId", null, 1, Integer.MAX_VALUE), model(input, "movie", MovieInput.class)));
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteMovieRequest")
    public Element delete(@RequestPayload Element request) {
        var input = parameters(request, "movieId");
        movies.deleteById(number(input, "movieId", null, 1, Integer.MAX_VALUE));
        return payloads.response("DeleteMovieResponse", null);
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "FilterMoviesRequest")
    public Element filter(@RequestPayload Element request) {
        var input = parameters(request, "filter", "page", "size", "sort");
        var filter = model(input, "filter", MovieFilter.class);
        int page = number(input, "page", 0, 0, 100000);
        int size = number(input, "size", 10, 1, 100);
        String sort = input.path("sort").asText("id,asc");
        return payloads.response("FilterMoviesResponse", movies.filter(filter, page, size, SortOrder.parse(sort)));
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetAverageBudgetRequest")
    public Element average(@RequestPayload Element request) {
        parameters(request);
        return payloads.response("GetAverageBudgetResponse", movies.getAverageBudget());
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetTotalOscarsRequest")
    public Element total(@RequestPayload Element request) {
        parameters(request);
        return payloads.response("GetTotalOscarsResponse", movies.getTotalOscars());
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteByMpaaRatingRequest")
    public Element deleteByRating(@RequestPayload Element request) {
        var input = parameters(request, "mpaaRating");
        MpaaRating rating = payloads.read(input.path("mpaaRating"), MpaaRating.class);
        if (rating == null) {
            throw invalidRequest();
        }
        return payloads.response("DeleteByMpaaRatingResponse", movies.deleteByMpaaRating(rating));
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteByScreenwriterRequest")
    public Element deleteByScreenwriter(@RequestPayload Element request) {
        var input = parameters(request, "name");
        String name = input.path("name").asText(null);
        if (name == null) {
            throw invalidRequest();
        }
        if (!name.matches(SCREENWRITER_NAME)) {
            throw validation("name", "Недопустимое имя сценариста");
        }
        movies.deleteByScreenwriter(name);
        return payloads.response("DeleteByScreenwriterResponse", null);
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "ExecuteOperationRequest")
    public Element execute(@RequestPayload Element request) {
        authenticateInternalRequest();
        var input = parameters(request, "jobId", "type", "arguments");
        var command = OperationCommand.from(payloads.read(input, OperationCommand.Request.class));
        return payloads.response("ExecuteOperationResponse", operations.execute(command));
    }

    private ObjectNode parameters(Element request, String... names) {
        var parameters = payloads.read(request);
        var allowed = Set.of(names);
        parameters.fieldNames().forEachRemaining(name -> {
            if (!allowed.contains(name)) {
                throw invalidRequest();
            }
        });
        return parameters;
    }

    private <T> T model(ObjectNode input, String field, Class<T> type) {
        JsonNode value = input.get(field);
        if (value == null || !value.isObject()) {
            throw invalidRequest();
        }
        T model = payloads.read(value, type);
        var details = validator.validate(model).stream()
                .map(violation -> new FieldError(violation.getPropertyPath().toString(), violation.getMessage()))
                .toList();
        if (!details.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "Невалидные значения полей запроса", details);
        }
        return model;
    }

    private int number(ObjectNode input, String field, Integer defaultValue, int min, int max) {
        String value = input.path(field).asText(null);
        if (value == null || value.isEmpty()) {
            if (defaultValue != null) {
                return defaultValue;
            }
            throw invalidRequest();
        }
        final int number;
        try {
            number = Integer.parseInt(value.strip());
        } catch (NumberFormatException exception) {
            throw invalidRequest();
        }
        if (number < min || number > max) {
            throw validation(field, "Значение должно быть от " + min + " до " + max);
        }
        return number;
    }

    private ApiException validation(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, "Невалидные значения полей запроса",
                java.util.List.of(new FieldError(field, message)));
    }

    private void authenticateInternalRequest() {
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
    }
}
