package com.utp.salonbarberiavargas;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CitaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "barbero", roles = {"BARBERO"})
    void listarCitasComoBarberoDebeRetornar200() throws Exception {
        mockMvc.perform(get("/citas").with(user("barbero").roles("BARBERO")))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "barbero", roles = {"BARBERO"})
    void guardarCitaConCsrfDebeRedirigir() throws Exception {
        mockMvc.perform(post("/citas/guardar")
            .with(csrf())
            .with(user("barbero").roles("BARBERO"))
            .param("fecha", "2026-12-01")
            .param("hora", "10:30"))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "barbero", roles = {"BARBERO"})
    void eliminarCitaComoBarberoDebeRetornar403() throws Exception {
        mockMvc.perform(get("/citas/eliminar/1").with(user("barbero").roles("BARBERO")))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void eliminarCitaComoAdminDebeRedirigir() throws Exception {
        mockMvc.perform(get("/citas/eliminar/1").with(user("admin").roles("ADMIN")))
            .andExpect(status().is3xxRedirection());
    }
}
