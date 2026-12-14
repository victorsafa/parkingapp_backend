package es.safareyes.parkingapp.soporte;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/** Impide heredar la conexión principal, incluso si hay variables SPRING_DATASOURCE_*. */
public class PostgreSqlTestInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String port = System.getenv("PARKINGAPP_TEST_PORT");
        if (port == null || !port.matches("[0-9]{4,5}") || port.equals("5432")) {
            throw new IllegalStateException("Ejecuta scripts/test.sh: se requiere PostgreSQL temporal en un puerto distinto de 5432");
        }
        TestPropertyValues.of(
                "spring.datasource.url=jdbc:postgresql://127.0.0.1:" + port + "/parkingapp_test?currentSchema=parkingapp",
                "spring.datasource.username=parkingapp_test",
                "spring.datasource.password=",
                "spring.datasource.driver-class-name=org.postgresql.Driver"
        ).applyTo(context);
    }
}
