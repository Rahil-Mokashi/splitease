package com.splitease.rest;

import com.splitease.dto.ErrorMessage;
import jakarta.json.JsonException;
import jakarta.json.bind.JsonbException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Last line of defence for everything that is not an ApiException.
 * JAX-RS errors keep their own status (404, 405, 415 ...), unreadable JSON is a 400,
 * and anything else is logged and answered with a plain 500 that leaks no detail.
 */
@Provider
public class UnexpectedExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(UnexpectedExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable ex) {
        if (ex instanceof WebApplicationException web) {
            Response original = web.getResponse();
            if (original.getStatus() < 400) {
                return original;
            }
            return body(Response.fromResponse(original), original.getStatus(),
                    original.getStatusInfo().getReasonPhrase());
        }
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof JsonbException || t instanceof JsonException) {
                LOG.log(Level.FINE, "Unreadable JSON", ex);
                return body(Response.status(400), 400, "The request body is not valid JSON for this endpoint");
            }
        }
        LOG.log(Level.SEVERE, "Unexpected error", ex);
        return body(Response.status(500), 500, "Something went wrong on the server");
    }

    private static Response body(Response.ResponseBuilder builder, int status, String text) {
        return builder.entity(new ErrorMessage(status, text)).type(MediaType.APPLICATION_JSON).build();
    }
}
