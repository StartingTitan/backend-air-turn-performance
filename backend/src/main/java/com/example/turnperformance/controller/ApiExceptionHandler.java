package com.example.turnperformance.controller;

import com.example.turnperformance.model.InvalidDateRangeException;
import com.example.turnperformance.service.UnknownAirportException;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Returns every error as an RFC 9457 problem detail. The base class already maps framework errors, such as
 * a missing parameter, an unparseable date or an unknown route, to the right 4xx status. This class adds
 * the application's own errors and a last-resort 500.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(UnknownAirportException.class)
    ProblemDetail unknownAirport(UnknownAirportException unknownAirport) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, "No SLA is defined for airport '" + unknownAirport.airportCode() + "'");
        problem.setTitle("Unknown airport");
        return problem;
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    ProblemDetail invalidDateRange(InvalidDateRangeException invalidRange) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, invalidRange.getMessage());
        problem.setTitle("Invalid date range");
        return problem;
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ApiResponse(
            responseCode = "500",
            description = "An unexpected error. It is logged on the server, and the response gives no internal details.",
            content = @Content(
                    mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = """
                            {"title": "Internal server error", "status": 500, \
                            "detail": "The request could not be completed. The error has been logged."}""")))
    ProblemDetail unexpected(Exception unexpectedError, HttpServletRequest request) {
        log.error("Unexpected error handling {} {}", request.getMethod(), request.getRequestURI(), unexpectedError);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed. The error has been logged.");
        problem.setTitle("Internal server error");
        return problem;
    }
}
