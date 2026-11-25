package es.safareyes.parkingapp.excepciones;

public class ElementoDuplicado extends RuntimeException {

    public ElementoDuplicado(String message) {
        super(message);
    }
}
