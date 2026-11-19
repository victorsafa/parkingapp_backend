package es.safareyes.parkingapp.proyecciones;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface RecaudacionDiariaView {

    LocalDate getFecha();

    BigDecimal getTotal();
}