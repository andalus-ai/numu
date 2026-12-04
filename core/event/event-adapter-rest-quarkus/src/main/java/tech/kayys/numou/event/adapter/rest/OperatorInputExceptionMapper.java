package tech.kayys.numou.event.adapter.rest;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Maps application input validation failures to a stable client response. */
@Provider
public final class OperatorInputExceptionMapper implements ExceptionMapper<IllegalArgumentException> {
    @Override
    public Response toResponse(IllegalArgumentException exception) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(new ErrorResponse("invalid_request", "The operator request is invalid"))
                .build();
    }

    public record ErrorResponse(String code, String message) { }
}
