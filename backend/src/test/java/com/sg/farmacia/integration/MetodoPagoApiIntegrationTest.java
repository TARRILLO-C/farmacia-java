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
 * Pruebas de integración del CRUD de métodos de pago (API + seguridad + validación).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MetodoPagoApiIntegrationTest {

    private static final String URL = "/api/v1/metodos-pago";

    @Autowired
    private MockMvc mvc;

    private String login(String usuario, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + usuario + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Matcher m = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(res.getResponse().getContentAsString());
        assertTrue(m.find());
        return "Bearer " + m.group(1);
    }

    @Test
    @DisplayName("MP-01: el CAJERO lista los métodos activos pero no puede crear (403)")
    void cajeroSoloConsulta() throws Exception {
        String cajero = login("cajero", "cajero123");
        mvc.perform(get(URL).param("soloActivos", "true").header("Authorization", cajero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].nombre", hasItem("Efectivo")))
                .andExpect(jsonPath("$.data[*].activo", everyItem(is(true))));
        mvc.perform(post(URL).header("Authorization", cajero).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Pago Cajero\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("MP-02: el ADMIN registra, edita y desactiva un método; los duplicados se rechazan")
    void cicloCompletoAdmin() throws Exception {
        String admin = login("admin", "admin123");

        MvcResult creado = mvc.perform(post(URL).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Billetera BIM\",\"descripcion\":\"Pago con BIM\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.nombre").value("Billetera BIM"))
                .andExpect(jsonPath("$.data.descripcion").value("Pago con BIM"))
                .andExpect(jsonPath("$.data.activo").value(true))
                .andReturn();
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(creado.getResponse().getContentAsString());
        assertTrue(m.find());
        String id = m.group(1);

        mvc.perform(post(URL).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"billetera bim\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Ya existe")));

        mvc.perform(put(URL + "/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Billetera BIM\",\"descripcion\":\"Banco de la Nación\",\"activo\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.descripcion").value("Banco de la Nación"));

        mvc.perform(delete(URL + "/" + id).header("Authorization", admin))
                .andExpect(status().isOk());

        mvc.perform(get(URL).param("soloActivos", "true").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].nombre", not(hasItem("Billetera BIM"))));
    }

    @Test
    @DisplayName("MP-03: nombre con caracteres no permitidos o descripción muy larga devuelve 400 por campo")
    void validacionDeCampos() throws Exception {
        String admin = login("admin", "admin123");
        mvc.perform(post(URL).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"<script>\",\"descripcion\":\"" + "x".repeat(151) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.nombre").exists())
                .andExpect(jsonPath("$.data.descripcion").exists());
        mvc.perform(post(URL).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.nombre").exists());
    }
}
