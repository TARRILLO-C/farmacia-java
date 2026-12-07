package com.sg.farmacia.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Pruebas de integración y de seguridad de la API (contexto Spring completo + H2 + MockMvc).
 * Cubren autenticación, autorización por rol, validación de entrada, encabezados de seguridad,
 * protección contra fuerza bruta, inyección SQL y endpoints de monitoreo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeguridadApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private String login(String usuario, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + usuario + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Matcher m = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(res.getResponse().getContentAsString());
        assertTrue(m.find(), "La respuesta de login debe incluir el token");
        return m.group(1);
    }

    // ------------------------------------------------------------------ Autenticación

    @Test
    @DisplayName("SEC-01: sin token la API responde 401 en JSON")
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/v1/productos"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("SEC-02: un token manipulado o inválido es rechazado con 401")
    void tokenInvalidoResponde401() throws Exception {
        mvc.perform(get("/api/v1/productos").header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.manipulado.firma"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SEC-03: credenciales incorrectas devuelven 401 sin revelar si el usuario existe")
    void credencialesIncorrectas() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"farmaceutico\",\"password\":\"incorrecta1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("Credenciales inválidas")));
    }

    @Test
    @DisplayName("SEC-04: login correcto entrega JWT y permite consumir la API")
    void loginCorrectoPermiteAcceso() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(get("/api/v1/productos").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("SEC-05: tras 3 intentos fallidos el usuario queda bloqueado (429 + Retry-After)")
    void bloqueoPorFuerzaBruta() throws Exception {
        String body = "{\"username\":\"usuario_atacado\",\"password\":\"clave_erronea1\"}";
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    // ------------------------------------------------------------------ Autorización (RBAC)

    @Test
    @DisplayName("SEC-06: un CAJERO no puede administrar usuarios (403)")
    void cajeroNoAccedeAUsuarios() throws Exception {
        String token = login("cajero", "cajero123");
        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("SEC-07: un CAJERO no puede anular ventas ni ejecutar jobs de mantenimiento")
    void cajeroNoAnulaNiEjecutaJobs() throws Exception {
        String token = login("cajero", "cajero123");
        mvc.perform(patch("/api/v1/ventas/1/anular").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Prueba de permisos\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/mantenimiento/jobs/alertas-inventario").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ Validación de entrada

    @Test
    @DisplayName("VAL-01: producto inválido devuelve 400 con el detalle por campo")
    void productoInvalidoDevuelve400() throws Exception {
        String token = login("admin", "admin123");
        String json = """
                {"codigoBarras":"A B<script>","nombre":"X","precioVenta":-5,"categoriaId":1,
                 "precioCompra":10,"stock":-1,"fechaCaducidad":"2020-01-01"}
                """;
        mvc.perform(post("/api/v1/productos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.codigoBarras").exists())
                .andExpect(jsonPath("$.data.nombre").exists())
                .andExpect(jsonPath("$.data.precioVenta").exists())
                .andExpect(jsonPath("$.data.stock").exists())
                .andExpect(jsonPath("$.data.fechaCaducidad").exists());
    }

    @Test
    @DisplayName("VAL-02: JSON malformado devuelve 400 sin traza interna")
    void jsonMalformado() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(post("/api/v1/categorias").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", not(containsString("Exception"))));
    }

    @Test
    @DisplayName("VAL-03: anular venta sin motivo devuelve 400")
    void anularSinMotivo() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(patch("/api/v1/ventas/1/anular").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.motivo").exists());
    }

    @Test
    @DisplayName("VAL-04: id de ruta con tipo incorrecto devuelve 400")
    void idConTipoIncorrecto() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(get("/api/v1/ventas/abc").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("SEC-08: un intento de inyección SQL en la búsqueda no rompe la consulta ni filtra datos")
    void inyeccionSqlEnBusqueda() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(get("/api/v1/clientes/buscar").param("term", "' OR '1'='1' --")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    // ------------------------------------------------------------------ Encabezados y monitoreo

    @Test
    @DisplayName("SEC-09: las respuestas incluyen encabezados de seguridad e ID de correlación")
    void encabezadosDeSeguridad() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Referrer-Policy"))
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    @DisplayName("MON-01: /actuator/health es público y reporta UP")
    void healthPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("MON-02: métricas y prometheus solo para ADMIN")
    void metricasProtegidas() throws Exception {
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        String token = login("admin", "admin123");
        mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/actuator/health").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.components.inventario.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));
    }

    @Test
    @DisplayName("MAN-01: un ADMIN puede ejecutar un job de mantenimiento y consultar su estado")
    void adminEjecutaJob() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(post("/api/v1/mantenimiento/jobs/alertas-inventario").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exitoso").value(true));
        mvc.perform(get("/api/v1/mantenimiento/estado").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ultimasEjecuciones['alertas-inventario']").exists());
        mvc.perform(post("/api/v1/mantenimiento/jobs/no-existe").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
