package ru.itmo.movies.operation;

import java.util.UUID;

import ru.itmo.movies.error.ApiException;
import ru.itmo.movies.error.ErrorCode;
import ru.itmo.movies.model.ExecuteOperationRequest;

public record OperationCommand(UUID jobId, Type type, String genre) {
    public enum Type { REWARD_R, RESET_BY_GENRE }

    public static OperationCommand from(ExecuteOperationRequest request) {
        UUID id;
        try {
            id = UUID.fromString(request.getJobId());
            if (!id.toString().equalsIgnoreCase(request.getJobId())) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, "jobId должен быть UUID");
        }
        var type = Type.valueOf(request.getType().name());
        var genre = request.getArguments() == null ? null : request.getArguments().getGenre();
        if ((type == Type.RESET_BY_GENRE) != (genre != null)) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER,
                    "REWARD_R не принимает аргументы, RESET_BY_GENRE требует genre");
        }
        return new OperationCommand(id, type, genre == null ? null : genre.value());
    }
}
