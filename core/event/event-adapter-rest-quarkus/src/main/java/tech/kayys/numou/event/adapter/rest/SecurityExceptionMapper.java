package tech.kayys.numou.event.adapter.rest;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Prevents authorization failures from being exposed as server errors. */
@Provider
public final class SecurityExceptionMapper implements ExceptionMapper<SecurityException> {
    @Override
    public Response toResponse(SecurityException exception) {
        return Response.status(Response.Status.FORBIDDEN)
                .entity(new ErrorResponse("forbidden", "The requested operator action is not authorized"))
                .build();
    }

    public record ErrorResponse(String code, String message) { }
}
