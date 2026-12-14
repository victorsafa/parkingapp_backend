import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.Arrays;
import java.util.Map;
import java.util.Properties;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.ObjectMapper;

/** Herramienta local: no inicia Spring ni se incorpora a la aplicación. */
class RestablecerClaves {
    private static final String[] EMAILS = {"javier@parkcontrol.es", "ana@parkcontrol.es"};
    private static final String[] ROLES = {"ADMIN", "OPERADOR"};
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    public static void main(String[] args) {
        try {
            String mode = args.length == 0 ? "--reset" : args[0];
            if (args.length > 1 || !Arrays.asList("--reset", "--check", "--verify-login").contains(mode)) {
                throw new IllegalArgumentException("Uso: scripts/restablecer-claves.sh [--check|--reset|--verify-login]");
            }
            if (mode.equals("--verify-login")) {
                verificarLogin();
                return;
            }
            Properties config = new Properties();
            try (var in = Files.newInputStream(Path.of("src/main/resources/application.properties"))) {
                config.load(in);
            }
            String url = config.getProperty("spring.datasource.url");
            // Destino habitual revisado. No aceptar accidentalmente una base de pruebas u otro servidor.
            if (!"jdbc:postgresql://localhost:5432/postgres?currentSchema=parkingapp".equals(url)) {
                throw new IllegalStateException("La conexión habitual ha cambiado; revisa el destino del procedimiento antes de ejecutarlo.");
            }
            try (Connection db = DriverManager.getConnection(url,
                    config.getProperty("spring.datasource.username"), config.getProperty("spring.datasource.password"))) {
                if (mode.equals("--check")) {
                    db.setReadOnly(true);
                    inspeccionar(db, false);
                    return;
                }
                // Recoger y confirmar las claves antes de bloquear filas. Nunca se envían en claro a PostgreSQL.
                String[] hashes = new String[2];
                for (int i = 0; i < EMAILS.length; i++) {
                    char[] clave = leerClave(EMAILS[i], true);
                    try { hashes[i] = ENCODER.encode(new String(clave)); }
                    finally { Arrays.fill(clave, '\0'); }
                }
                db.setAutoCommit(false);
                try {
                    long[] ids = inspeccionar(db, true);
                    try (var update = db.prepareStatement(
                            "UPDATE parkingapp.usuarios SET contrasena = ? WHERE id_usuario = ? AND email = ? AND rol = ?")) {
                        for (int i = 0; i < EMAILS.length; i++) {
                            update.setString(1, hashes[i]);
                            update.setLong(2, ids[i]);
                            update.setString(3, EMAILS[i]);
                            update.setString(4, ROLES[i]);
                            if (update.executeUpdate() != 1) throw new IllegalStateException("No se actualizó exactamente un usuario.");
                        }
                    }
                    db.commit();
                    System.out.println("Contraseñas actualizadas para los dos usuarios. Roles y demás datos conservados.");
                } catch (Exception e) {
                    db.rollback();
                    throw e;
                } finally { Arrays.fill(hashes, null); }
            }
        } catch (SQLException e) {
            // Los mensajes del servidor pueden contener parámetros: no imprimirlos.
            System.err.println("Error de base de datos (SQLSTATE " + e.getSQLState() + "). No se ha confirmado la operación.");
            System.exit(1);
        } catch (Exception e) {
            System.err.println(e instanceof IllegalArgumentException || e instanceof IllegalStateException
                    ? e.getMessage() : "No se pudo completar la operación. Comprueba la conexión y la aplicación.");
            System.exit(1);
        }
    }

    private static long[] inspeccionar(Connection db, boolean bloquear) throws SQLException {
        long[] ids = new long[2];
        try (var query = db.prepareStatement("SELECT id_usuario, email, rol, activo, contrasena FROM parkingapp.usuarios "
                + "WHERE lower(email) = lower(?)" + (bloquear ? " FOR UPDATE" : ""))) {
            for (int i = 0; i < EMAILS.length; i++) {
                query.setString(1, EMAILS[i]);
                try (var rows = query.executeQuery()) {
                    if (!rows.next()) throw new IllegalStateException("No existe " + EMAILS[i]);
                    ids[i] = rows.getLong("id_usuario");
                    if (!EMAILS[i].equals(rows.getString("email")) || !ROLES[i].equals(rows.getString("rol"))) {
                        throw new IllegalStateException("Email o rol inesperado para " + EMAILS[i] + "; no se cambia nada.");
                    }
                    if (!rows.getBoolean("activo")) throw new IllegalStateException(EMAILS[i] + " está inactivo; no se modifica su estado.");
                    String hash = rows.getString("contrasena");
                    boolean bcrypt = hash != null && hash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");
                    System.out.println(EMAILS[i] + " | " + ROLES[i] + " | activo | formato BCrypt: " + bcrypt);
                    if (rows.next()) throw new IllegalStateException("Email ambiguo; operación cancelada.");
                }
            }
        }
        return ids;
    }

    private static char[] leerClave(String email, boolean confirmar) {
        Console console = System.console();
        if (console == null) throw new IllegalStateException("Usa una terminal interactiva (Terminal de IntelliJ), no la consola Run.");
        char[] clave = console.readPassword("Contraseña %s: ", email);
        if (clave == null) throw new IllegalStateException("Entrada cancelada.");
        if (confirmar) {
            char[] repetida = console.readPassword("Repite la contraseña: ");
            boolean iguales = repetida != null && Arrays.equals(clave, repetida);
            if (repetida != null) Arrays.fill(repetida, '\0');
            String valor = new String(clave);
            if (!iguales || valor.isBlank() || valor.length() < 8 || valor.getBytes(StandardCharsets.UTF_8).length > 72) {
                Arrays.fill(clave, '\0');
                throw new IllegalArgumentException("Las claves deben coincidir, tener al menos 8 caracteres y ocupar como máximo 72 bytes UTF-8.");
            }
        }
        return clave;
    }

    private static void verificarLogin() throws Exception {
        var mapper = new ObjectMapper();
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        boolean correcto = true;
        for (String email : EMAILS) {
            char[] clave = leerClave(email, false);
            try {
                var request = HttpRequest.newBuilder(URI.create("http://localhost:8080/api/v1/auth/login"))
                        .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(
                                Map.of("email", email, "contrasena", new String(clave))))).build();
                // No imprimir ni conservar el JWT de la respuesta.
                int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                System.out.println(email + " | login HTTP " + status);
                correcto &= status == 200;
            } finally { Arrays.fill(clave, '\0'); }
        }
        if (!correcto) throw new IllegalStateException("Algún inicio de sesión ha fallado; revisa las claves y la instancia en localhost:8080.");
    }
}
