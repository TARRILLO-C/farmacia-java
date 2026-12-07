package com.sg.farmacia.security;

import com.sg.farmacia.exception.TooManyRequestsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

    /** Reloj controlable para simular el paso del tiempo sin esperar. */
    static class RelojMutable extends Clock {
        Instant ahora = Instant.parse("2026-12-01T10:00:00Z");

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
        void avanzar(Duration d) { ahora = ahora.plus(d); }
    }

    private RelojMutable reloj;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        reloj = new RelojMutable();
        service = new LoginAttemptService(3, 6, Duration.ofMinutes(15), Duration.ofMinutes(10), reloj);
    }

    @Test
    @DisplayName("Bloquea al usuario al alcanzar el máximo de fallos")
    void bloqueaTrasMaximo() {
        service.registrarFallo("admin", "10.0.0.1");
        service.registrarFallo("admin", "10.0.0.1");
        assertDoesNotThrow(() -> service.verificarNoBloqueado("admin", "10.0.0.1"));
        service.registrarFallo("admin", "10.0.0.1");
        TooManyRequestsException ex = assertThrows(TooManyRequestsException.class,
                () -> service.verificarNoBloqueado("ADMIN", "10.0.0.9"));
        assertTrue(ex.getRetryAfterSeconds() > 0);
    }

    @Test
    @DisplayName("El bloqueo expira tras el tiempo configurado")
    void bloqueoExpira() {
        for (int i = 0; i < 3; i++) service.registrarFallo("cajero", "10.0.0.2");
        assertThrows(TooManyRequestsException.class, () -> service.verificarNoBloqueado("cajero", "10.0.0.3"));
        reloj.avanzar(Duration.ofMinutes(11));
        assertDoesNotThrow(() -> service.verificarNoBloqueado("cajero", "10.0.0.3"));
    }

    @Test
    @DisplayName("Fallos fuera de la ventana no se acumulan")
    void ventanaSeReinicia() {
        service.registrarFallo("farma", "10.0.0.4");
        service.registrarFallo("farma", "10.0.0.4");
        reloj.avanzar(Duration.ofMinutes(16));
        service.registrarFallo("farma", "10.0.0.4");
        assertDoesNotThrow(() -> service.verificarNoBloqueado("farma", "10.0.0.5"));
    }

    @Test
    @DisplayName("Un login exitoso limpia el contador del usuario")
    void exitoLimpiaContador() {
        service.registrarFallo("ana", "10.0.0.6");
        service.registrarFallo("ana", "10.0.0.6");
        service.registrarExito("ana", "10.0.0.6");
        service.registrarFallo("ana", "10.0.0.6");
        assertDoesNotThrow(() -> service.verificarNoBloqueado("ana", "10.0.0.7"));
    }

    @Test
    @DisplayName("Una IP que prueba muchos usuarios distintos también es bloqueada")
    void bloqueaPorIp() {
        for (int i = 0; i < 6; i++) service.registrarFallo("usuario" + i, "200.1.1.1");
        assertThrows(TooManyRequestsException.class, () -> service.verificarNoBloqueado("otro", "200.1.1.1"));
        assertDoesNotThrow(() -> service.verificarNoBloqueado("otro", "200.1.1.2"));
    }
}
