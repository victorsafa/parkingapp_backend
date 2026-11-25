package es.safareyes.parkingapp.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface RecaudacionDiariaView {

    LocalDate getFecha();

    BigDecimal getTotal();
}