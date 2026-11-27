package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
import es.safareyes.parkingapp.excepciones.RelacionNoEncontrada;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ErrorGlobalController {

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail autenticacionNoValida() {
        return construir(HttpStatus.UNAUTHORIZED, "No autorizado", "No se pudo autenticar la solicitud");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail accesoDenegado() {
        return construir(HttpStatus.FORBIDDEN, "Acceso denegado", "No tienes permisos para esta operación");
    }

    @ExceptionHandler(ElementoNoEncontrado.class)
    public ProblemDetail elementoNoEncontrado(ElementoNoEncontrado e) {
        return construir(HttpStatus.NOT_FOUND, "Elemento no encontrado", e.getMessage());
    }

    @ExceptionHandler(RelacionNoEncontrada.class)
    public ProblemDetail relacionNoEncontrada(RelacionNoEncontrada e) {
        return construir(HttpStatus.NOT_FOUND, "Relación no encontrada", e.getMessage());
    }

    @ExceptionHandler(ElementoDuplicado.class)
    public ProblemDetail elementoDuplicado(ElementoDuplicado e) {
        return construir(HttpStatus.CONFLICT, "Elemento duplicado", e.getMessage());
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail reglaNegocio(ReglaNegocioException e) {
        return construir(HttpStatus.valueOf(422), "Regla de negocio no cumplida", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail erroresDTO(MethodArgumentNotValidException e) {
        Map<String, String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
        ProblemDetail problema = construir(HttpStatus.BAD_REQUEST, "Datos no válidos", "Revisa los campos indicados");
        problema.setProperty("errores", errores);
        return problema;
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail erroresParametros(HandlerMethodValidationException e) {
        Map<String, String> errores = new LinkedHashMap<>();
        for (var resultado : e.getParameterValidationResults()) {
            for (var error : resultado.getResolvableErrors()) {
                String campo = error instanceof FieldError errorCampo
                        ? errorCampo.getField() : resultado.getMethodParameter().getParameterName();
                errores.put(campo, error.getDefaultMessage());
            }
        }
        ProblemDetail problema = construir(HttpStatus.BAD_REQUEST, "Parámetros no válidos", "Revisa los campos indicados");
        problema.setProperty("errores", errores);
        return problema;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail cuerpoNoValido(HttpMessageNotReadableException e) {
        return construir(HttpStatus.BAD_REQUEST, "Cuerpo no válido",
                "Envía un objeto JSON válido con los tipos de datos esperados");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail tipoNoValido(MethodArgumentTypeMismatchException e) {
        return construir(HttpStatus.BAD_REQUEST, "Formato no válido",
                "El parámetro " + e.getName() + " tiene un formato o valor no válido");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail parametroAusente(MissingServletRequestParameterException e) {
        return construir(HttpStatus.BAD_REQUEST, "Falta un parámetro",
                "El parámetro " + e.getParameterName() + " es obligatorio");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail datosNoValidos(IllegalArgumentException e) {
        return construir(HttpStatus.BAD_REQUEST, "Datos no válidos", e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail estadoNoValido(IllegalStateException e) {
        return construir(HttpStatus.CONFLICT, "Conflicto con el estado actual", e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflictoDatos(DataIntegrityViolationException e) {
        return construir(HttpStatus.CONFLICT, "Conflicto de datos",
                "Los datos están duplicados o no cumplen las restricciones de la base de datos");
    }

    private ProblemDetail construir(HttpStatus estado, String titulo, String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setProperty("timestamp", LocalDateTime.now());
        return problema;
    }
}
