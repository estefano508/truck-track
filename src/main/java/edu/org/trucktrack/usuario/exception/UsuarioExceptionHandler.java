package edu.org.trucktrack.usuario.exception;

import edu.org.trucktrack.validacion.service.CamposInvalidos;
import edu.org.trucktrack.usuario.dto.ErrorResponse;
import edu.org.trucktrack.usuario.repository.UsuarioAccesoDatosException;
import edu.org.trucktrack.usuario.repository.UsuarioDuplicadoException;
import edu.org.trucktrack.usuario.service.CredencialesInvalidasException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class UsuarioExceptionHandler {

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ErrorResponse> manejarCredenciales(
            CredencialesInvalidasException exception) {

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(UsuarioDuplicadoException.class)
    public ResponseEntity<ErrorResponse> manejarUsuarioDuplicado(
            UsuarioDuplicadoException exception) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(exception.getMessage(), exception.campos()));
    }

    @ExceptionHandler(CamposInvalidos.class)
    public ResponseEntity<ErrorResponse> campos(CamposInvalidos error) {
        return ResponseEntity.badRequest().body(new ErrorResponse(error.getMessage(), error.campos()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> manejarDatosInvalidos(
            IllegalArgumentException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(UsuarioAccesoDatosException.class)
    public ResponseEntity<ErrorResponse> manejarAccesoDatos(
            UsuarioAccesoDatosException exception) {

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno al acceder a los usuarios"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> manejarValidacion(
            MethodArgumentNotValidException exception) {

        Map<String, String> campos = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fieldError -> fieldError.getDefaultMessage() != null
                                ? fieldError.getDefaultMessage()
                                : "Valor inválido",
                        (primero, segundo) -> primero
                ));

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "Los datos enviados no son válidos",
                        campos
                ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> manejarJsonInvalido(
            HttpMessageNotReadableException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse("El cuerpo JSON no es válido"));
    }
}
