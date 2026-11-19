package es.safareyes.parkingapp;

import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

@SpringBootTest
public class RepositoriosTests {

    @Autowired
    private ITarifaRepository tarifaRepository;

    @Test
    void probarTarifaVigente() {

        tarifaRepository
                .findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(LocalDate.now())
                .ifPresentOrElse(
                        tarifa -> System.out.println(
                                "Tarifa vigente: "
                                        + tarifa.getPrecioPorMinuto()
                                        + " €/min"
                        ),
                        () -> System.out.println("No hay tarifa vigente")
                );
    }
}