package ru.itmo.movies.soap;

import java.util.Objects;

import lombok.RequiredArgsConstructor;
import org.springframework.ws.server.endpoint.annotation.*;

import ru.itmo.movies.model.*;
import ru.itmo.movies.operation.OperationCommand;
import ru.itmo.movies.operation.OperationService;
import ru.itmo.movies.repository.SortOrder;
import ru.itmo.movies.service.MovieService;

import static ru.itmo.movies.soap.SoapConfig.NAMESPACE;

@Endpoint
@RequiredArgsConstructor
public class MoviesEndpoint {
    private final MovieService movies;
    private final OperationService operations;

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "CreateMovieRequest")
    public CreateMovieResponse create(@RequestPayload CreateMovieRequest request) {
        var response = new CreateMovieResponse();
        response.setResult(movies.create(request.getMovie()));
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetMovieRequest")
    public GetMovieResponse get(@RequestPayload GetMovieRequest request) {
        var response = new GetMovieResponse();
        response.setResult(movies.getById(request.getMovieId()));
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "UpdateMovieRequest")
    public UpdateMovieResponse update(@RequestPayload UpdateMovieRequest request) {
        var response = new UpdateMovieResponse();
        response.setResult(movies.update(request.getMovieId(), request.getMovie()));
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteMovieRequest")
    public DeleteMovieResponse delete(@RequestPayload DeleteMovieRequest request) {
        movies.deleteById(request.getMovieId());
        return new DeleteMovieResponse();
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "FilterMoviesRequest")
    public FilterMoviesResponse filter(@RequestPayload FilterMoviesRequest request) {
        var response = new FilterMoviesResponse();
        response.setResult(movies.filter(request.getFilter(),
                Objects.requireNonNullElse(request.getPage(), 0),
                Objects.requireNonNullElse(request.getSize(), 10),
                SortOrder.parse(Objects.requireNonNullElse(request.getSort(), "id,asc"))));
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetAverageBudgetRequest")
    public GetAverageBudgetResponse average(@RequestPayload GetAverageBudgetRequest request) {
        var response = new GetAverageBudgetResponse();
        response.setResult(movies.getAverageBudget());
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "GetTotalOscarsRequest")
    public GetTotalOscarsResponse total(@RequestPayload GetTotalOscarsRequest request) {
        var response = new GetTotalOscarsResponse();
        response.setResult(movies.getTotalOscars());
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteByMpaaRatingRequest")
    public DeleteByMpaaRatingResponse deleteByRating(@RequestPayload DeleteByMpaaRatingRequest request) {
        var response = new DeleteByMpaaRatingResponse();
        response.setResult(movies.deleteByMpaaRating(request.getMpaaRating()));
        return response;
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "DeleteByScreenwriterRequest")
    public DeleteByScreenwriterResponse deleteByScreenwriter(@RequestPayload DeleteByScreenwriterRequest request) {
        movies.deleteByScreenwriter(request.getName());
        return new DeleteByScreenwriterResponse();
    }

    @ResponsePayload
    @PayloadRoot(namespace = NAMESPACE, localPart = "ExecuteOperationRequest")
    public ExecuteOperationResponse execute(@RequestPayload ExecuteOperationRequest request) {
        var outcome = operations.execute(OperationCommand.from(request));
        var result = new OperationResult();
        result.setJobId(outcome.jobId.toString());
        result.setStatus(OperationStatus.valueOf(outcome.status.name()));
        result.setUpdatedCount(outcome.updatedCount);
        result.setErrorCode(outcome.errorCode);
        result.setErrorMessage(outcome.errorMessage);
        result.setRetryable(outcome.retryable);
        var response = new ExecuteOperationResponse();
        response.setResult(result);
        return response;
    }
}
