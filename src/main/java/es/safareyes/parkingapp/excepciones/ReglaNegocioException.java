package es.safareyes.parkingapp.excepciones;

public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String message) {
        super(message);
    }
}
