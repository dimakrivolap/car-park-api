package io.github.dimakrivolap.carpark.api;

import io.github.dimakrivolap.carpark.domain.CarParkFullException;
import io.github.dimakrivolap.carpark.domain.InvalidVehicleTypeException;
import io.github.dimakrivolap.carpark.domain.VehicleAlreadyParkedException;
import io.github.dimakrivolap.carpark.domain.VehicleNotParkedException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns failures into RFC 9457 problem responses ({@code application/problem+json}).
 *
 * <p>The base class already covers the framework's own errors (malformed JSON, wrong method, wrong
 * content type). This class adds the car park's own failures and names the fields that failed
 * validation.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InvalidVehicleTypeException.class)
    ProblemDetail invalidVehicleType(InvalidVehicleTypeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(VehicleNotParkedException.class)
    ProblemDetail vehicleNotParked(VehicleNotParkedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({VehicleAlreadyParkedException.class, CarParkFullException.class})
    ProblemDetail conflict(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ProblemDetail body = e.getBody();
        body.setProperty("errors", errors);
        return handleExceptionInternal(e, body, headers, status, request);
    }
}
