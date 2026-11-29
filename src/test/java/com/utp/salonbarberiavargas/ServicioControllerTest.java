package com.utp.salonbarberiavargas;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.utp.salonbarberiavargas.config.SecurityConfig;
import com.utp.salonbarberiavargas.controller.ServicioController;
import com.utp.salonbarberiavargas.model.Servicio;
import com.utp.salonbarberiavargas.security.JwtAuthenticationFilter;
import com.utp.salonbarberiavargas.security.JwtService;
import com.utp.salonbarberiavargas.service.ServicioService;
import com.utp.salonbarberiavargas.service.UsuarioDetailsService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(
        controllers = ServicioController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@Import(SecurityConfig.class)
@EnableMethodSecurity
class ServicioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ServicioService servicioService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UsuarioDetailsService usuarioDetailsService;

    @Test
    void testMostrarServiciosWeb() throws Exception {
        Servicio srv = new Servicio(1, "Corte Fade", "Corte clásico", 30, 25.0);
        when(servicioService.listar()).thenReturn(List.of(srv));

        mockMvc.perform(get("/servicios")
                        .with(user("barbero").roles("BARBERO")))
                .andExpect(status().isOk())
                .andExpect(view().name("servicios/servicios"))
                .andExpect(model().attributeExists("servicios"))
                .andExpect(model().attributeExists("nuevoServicio"))
                .andExpect(content().string(not(containsString("id=\"modalAgregarServicio\""))))
                .andExpect(content().string(not(containsString("id=\"modalEditarServicio\""))))
                .andExpect(content().string(not(containsString("id=\"modalEliminarServicio\""))));
    }

    @Test
    void testVistaServiciosMuestraAccionesAdministrativasAAdmin() throws Exception {
        when(servicioService.listar()).thenReturn(List.of(new Servicio(1, "Corte Fade", "Corte clásico", 30, 25.0)));

        mockMvc.perform(get("/servicios")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"modalAgregarServicio\"")))
                .andExpect(content().string(containsString("id=\"modalEditarServicio\"")))
                .andExpect(content().string(containsString("id=\"modalEliminarServicio\"")))
                .andExpect(content().string(containsString("action=\"/servicios/eliminar/0\"")));
    }

    @Test
    void testAgregarServicioValido() throws Exception {
        when(servicioService.guardar(any(Servicio.class))).thenReturn(new Servicio());

        mockMvc.perform(post("/servicios/guardar")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .param("nombreServicio", "Barba Spa")
                .param("descripcion", "Perfilado de barba con aceites")
                .param("duracionEstimada", "25")
                .param("precio", "20.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/servicios"))
                .andExpect(flash().attributeExists("mensajeExito"));
    }

    @Test
    void testAgregarServicioInvalido() throws Exception {
        mockMvc.perform(post("/servicios/guardar")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .param("nombreServicio", "")
                .param("descripcion", "")
                .param("duracionEstimada", "-1")
                .param("precio", "-5.00"))
                .andExpect(status().isOk())
                .andExpect(view().name("servicios/servicios"))
                .andExpect(model().attribute("errorModal", "agregar"));
    }

    @Test
    void testAgregarServicioDenegadoParaBarbero() throws Exception {
        mockMvc.perform(post("/servicios/guardar")
                .with(user("barbero").roles("BARBERO"))
                .with(csrf())
                .param("nombreServicio", "Barba Spa")
                .param("descripcion", "Perfilado de barba con aceites")
                .param("duracionEstimada", "25")
                .param("precio", "20.00"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testEditarServicioValido() throws Exception {
        Servicio srv = new Servicio(1, "Corte Fade", "Corte clásico", 30, 25.0);
        when(servicioService.buscarPorId(1)).thenReturn(srv);
        when(servicioService.guardar(any(Servicio.class))).thenReturn(srv);

        mockMvc.perform(post("/servicios/editar")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .param("idServicio", "1")
                .param("nombreServicio", "Corte Fade Pro")
                .param("descripcion", "Corte degradado profesional")
                .param("duracionEstimada", "35")
                .param("precio", "30.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/servicios"))
                .andExpect(flash().attributeExists("mensajeExito"));
    }

    @Test
    void testEliminarServicioValido() throws Exception {
        Servicio srv = new Servicio(1, "Corte Fade", "Corte clásico", 30, 25.0);
        when(servicioService.buscarPorId(1)).thenReturn(srv);
        doNothing().when(servicioService).eliminar(1);

        mockMvc.perform(post("/servicios/eliminar/1")
                .with(user("admin").roles("ADMIN"))
                .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/servicios"))
                .andExpect(flash().attributeExists("mensajeExito"));
    }

    @Test
    void testEliminarServicioDenegadoParaBarbero() throws Exception {
        mockMvc.perform(post("/servicios/eliminar/1")
                .with(user("barbero").roles("BARBERO"))
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void testEditarServicioDenegadoParaBarbero() throws Exception {
        mockMvc.perform(post("/servicios/editar")
                .with(user("barbero").roles("BARBERO"))
                .with(csrf())
                .param("idServicio", "1")
                .param("nombreServicio", "Corte")
                .param("descripcion", "Corte clásico")
                .param("duracionEstimada", "30")
                .param("precio", "25.00"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testEliminarServicioSinCsrfDenegado() throws Exception {
        mockMvc.perform(post("/servicios/eliminar/1")
                .with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void testReservarServicioValido() throws Exception {
        Servicio srv = new Servicio(1, "Corte Fade", "Corte clásico", 30, 25.0);
        when(servicioService.buscarPorId(1)).thenReturn(srv);

        mockMvc.perform(post("/servicios/reservar")
                .with(user("barbero").roles("BARBERO"))
                .with(csrf())
                .param("idServicio", "1")
                .param("clienteNombre", "Pedro Castillo")
                .param("clienteTelefono", "987654321")
                .param("fechaCita", "2026-11-01T15:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/servicios"))
                .andExpect(flash().attributeExists("mensajeReserva"));
    }

    @Test
    void testEliminarServicioGetNoPermiteBorrado() throws Exception {
        mockMvc.perform(get("/servicios/eliminar/1")
                .with(user("admin").roles("ADMIN")))
                .andExpect(status().isMethodNotAllowed());
    }
}
