package com.sg.farmacia.security;

import com.sg.farmacia.exception.TooManyRequestsException;
import io.micrometer.core.instrument.Metrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protección contra fuerza bruta en el login (OWASP A07: Identification and Authentication Failures).
 * <p>
 * Cuenta los intentos fallidos por usuario y por IP dentro de una ventana de tiempo. Al superar el
 * máximo, bloquea temporalmente ese usuario/IP y el login responde 429 con el encabezado Retry-After.
 * Es un almacenamiento en memoria: suficiente para una instancia; con varias réplicas se movería a Redis.
 */
@Slf4j
@Service
public class LoginAttemptService {

    private final int maxIntentos;
    private final int maxIntentosIp;
    private final Duration ventana;
    private final Duration bloqueo;
    private final Clock clock;

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(@Value("${app.security.login.max-intentos:5}") int maxIntentos,
                               @Value("${app.security.login.max-intentos-ip:20}") int maxIntentosIp,
                               @Value("${app.security.login.ventana-minutos:15}") long ventanaMinutos,
                               @Value("${app.security.login.bloqueo-minutos:15}") long bloqueoMinutos) {
        this(maxIntentos, maxIntentosIp, Duration.ofMinutes(ventanaMinutos), Duration.ofMinutes(bloqueoMinutos), Clock.systemUTC());
    }

    LoginAttemptService(int maxIntentos, int maxIntentosIp, Duration ventana, Duration bloqueo, Clock clock) {
        this.maxIntentos = maxIntentos;
        this.maxIntentosIp = maxIntentosIp;
        this.ventana = ventana;
        this.bloqueo = bloqueo;
        this.clock = clock;
    }

    /**
     * Lanza {@link TooManyRequestsException} si el usuario o la IP están bloqueados.
     */
    public void verificarNoBloqueado(String username, String ip) {
        for (String clave : claves(username, ip)) {
            Registro r = registros.get(clave);
            if (r != null && r.bloqueadoHasta != null) {
                long restantes = Duration.between(clock.instant(), r.bloqueadoHasta).getSeconds();
                if (restantes > 0) {
                    throw new TooManyRequestsException(
                            "Demasiados intentos fallidos. Intente nuevamente en " + Math.max(1, (restantes + 59) / 60) + " minuto(s).",
                            restantes);
                }
                registros.remove(clave);
            }
        }
    }

    public void registrarFallo(String username, String ip) {
        Instant ahora = clock.instant();
        Metrics.counter("farmacia.auth.login.fallidos").increment();
        for (String clave : claves(username, ip)) {
            registros.compute(clave, (k, r) -> {
                if (r == null || r.inicioVentana.plus(ventana).isBefore(ahora)) {
                    r = new Registro(ahora);
                }
                r.fallos++;
                // Umbral más alto por IP: varias cajas pueden compartir la misma IP pública (NAT)
                int limite = k.startsWith("ip:") ? maxIntentosIp : maxIntentos;
                if (r.fallos >= limite) {
                    r.bloqueadoHasta = ahora.plus(bloqueo);
                    log.warn("SEGURIDAD: bloqueo temporal de '{}' tras {} intentos fallidos de login", k, r.fallos);
                    Metrics.counter("farmacia.auth.login.bloqueos").increment();
                }
                return r;
            });
        }
    }

    /**
     * Un login correcto limpia el contador del usuario (no el de la IP, para que una cuenta válida
     * no sirva para reiniciar el contador de un ataque desde la misma IP).
     */
    public void registrarExito(String username, String ip) {
        registros.remove(claves(username, ip)[0]);
    }

    private static String[] claves(String username, String ip) {
        String u = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return new String[]{"usuario:" + u, "ip:" + (ip == null ? "desconocida" : ip)};
    }

    private static final class Registro {
        private final Instant inicioVentana;
        private int fallos;
        private Instant bloqueadoHasta;

        private Registro(Instant inicioVentana) {
            this.inicioVentana = inicioVentana;
        }
    }
}
