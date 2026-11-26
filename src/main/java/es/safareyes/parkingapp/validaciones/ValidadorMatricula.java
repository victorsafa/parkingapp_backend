package es.safareyes.parkingapp.validaciones;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Locale;
import java.util.regex.Pattern;

public class ValidadorMatricula implements ConstraintValidator<MatriculaValida, String> {

    private static final Pattern FORMATO = Pattern.compile("[0-9]{4}[BCDFGHJKLMNPRSTVWXYZ]{3}",
            Pattern.CASE_INSENSITIVE);

    @Override
    public boolean isValid(String matricula, ConstraintValidatorContext contexto) {
        return matricula == null || cumpleFormato(matricula);
    }

    public static String normalizar(String matricula) {
        if (matricula == null || !cumpleFormato(matricula)) {
            throw new IllegalArgumentException(MatriculaValida.MENSAJE);
        }
        return matricula.toUpperCase(Locale.ROOT);
    }

    private static boolean cumpleFormato(String matricula) {
        return FORMATO.matcher(matricula).matches();
    }
}
