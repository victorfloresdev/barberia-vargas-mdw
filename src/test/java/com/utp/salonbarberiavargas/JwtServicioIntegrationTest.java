package com.utp.salonbarberiavargas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.utp.salonbarberiavargas.config.JwtProperties;
import com.utp.salonbarberiavargas.config.SecurityConfig;
import com.utp.salonbarberiavargas.controller.AuthController;
import com.utp.salonbarberiavargas.controller.ServicioRestController;
import com.utp.salonbarberiavargas.model.Servicio;
import com.utp.salonbarberiavargas.security.JwtAuthenticationFilter;
import com.utp.salonbarberiavargas.security.JwtService;
import com.utp.salonbarberiavargas.service.AuthService;
import com.utp.salonbarberiavargas.service.ServicioService;
import com.utp.salonbarberiavargas.service.UsuarioDetailsService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = { AuthController.class, ServicioRestController.class },
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@Import({ SecurityConfig.class, AuthService.class, JwtService.class, JwtProperties.class })
@EnableMethodSecurity
@TestPropertySource(properties = {
        "jwt.secret=QmFyYmVyaWFWYXJnYXNTZWNyZXRLZXlNdXlTZWd1cmEyMDI2VVRQ",
        "jwt.expiration=3600000"
})
class JwtServicioIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UsuarioDetailsService usuarioDetailsService;

    @MockitoBean
    private ServicioService servicioService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        when(usuarioDetailsService.loadUserByUsername("admin")).thenReturn(
                User.builder()
                        .username("admin")
                        .password(passwordEncoder.encode("admin123"))
                        .roles("ADMIN")
                        .build()
        );

        when(usuarioDetailsService.loadUserByUsername("barbero")).thenReturn(
                User.builder()
                        .username("barbero")
                        .password(passwordEncoder.encode("barbero123"))
                        .roles("BARBERO")
                        .build()
        );

        when(usuarioDetailsService.loadUserByUsername("inexistente"))
                .thenThrow(new UsernameNotFoundException("Usuario no encontrado"));
    }

    private String obtenerToken(String username, String password) throws Exception {
        String loginJson = String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("token").asText();
    }

    @Test
    @DisplayName("Caso 1: Generar Token Admin")
    void test1_GenerarTokenAdmin() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"admin123\"}";

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.type", is("Bearer")))
                .andExpect(jsonPath("$.role", is("ROLE_ADMIN")))
                .andExpect(jsonPath("$.expiresIn", is(3600000)))
                .andReturn();

        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
        assertEquals("admin", jwtService.extractUsername(token));
        assertEquals("ROLE_ADMIN", jwtService.extractClaim(token, claims -> claims.get("role", String.class)));
        assertNotNull(jwtService.extractClaim(token, Claims::getIssuedAt));
        assertNotNull(jwtService.extractClaim(token, Claims::getExpiration));
    }

    @Test
    @DisplayName("Caso 2: Login REST inválido")
    void test2_LoginInvalido() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"clave_incorrecta\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error", is("Usuario o contraseña incorrectos")));
    }

    @Test
    @DisplayName("Caso 3: API sin Token")
    void test3_ApiSinToken() throws Exception {
        mockMvc.perform(get("/api/servicios"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/servicios")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Caso 4: Permiso por Rol en API")
    void test4_PermisoPorRolEnApi() throws Exception {
        String tokenBarbero = obtenerToken("barbero", "barbero123");

        when(servicioService.listar()).thenReturn(List.of(
                new Servicio(1, "Corte Clásico", "Corte básico", 30, 25.0)
        ));

        // GET permitido para barbero (200 OK)
        mockMvc.perform(get("/api/servicios")
                        .header("Authorization", "Bearer " + tokenBarbero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreServicio", is("Corte Clásico")));

        // POST denegado para barbero (403 Forbidden)
        String nuevoServicio = """
            {
                "nombreServicio": "Corte Barbero Test",
                "descripcion": "Intento de creación por barbero",
                "duracionEstimada": 30,
                "precio": 25.0
            }
            """;

        mockMvc.perform(post("/api/servicios")
                        .header("Authorization", "Bearer " + tokenBarbero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoServicio))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/servicios/1")
                        .header("Authorization", "Bearer " + tokenBarbero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoServicio))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/servicios/1")
                        .header("Authorization", "Bearer " + tokenBarbero))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Caso 5: CRUD Servicios Admin")
    void test5_CrudServiciosAdmin() throws Exception {
        String tokenAdmin = obtenerToken("admin", "admin123");

        Servicio guardado = new Servicio(1, "Corte Ejecutivo VIP", "Corte ejecutivo con toalla y masaje", 45, 50.0);
        when(servicioService.guardar(any(Servicio.class))).thenReturn(guardado);

        // 5.1 POST válido con token Admin -> 201 Created
        String servicioValido = """
            {
                "nombreServicio": "Corte Ejecutivo VIP",
                "descripcion": "Corte ejecutivo con toalla y masaje",
                "duracionEstimada": 45,
                "precio": 50.0
            }
            """;

        mockMvc.perform(post("/api/servicios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(servicioValido))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idServicio", is(1)))
                .andExpect(jsonPath("$.nombreServicio", is("Corte Ejecutivo VIP")));

        // 5.2 POST inválido con token Admin -> 400 Bad Request
        String servicioInvalido = """
            {
                "nombreServicio": "",
                "descripcion": "",
                "duracionEstimada": -1,
                "precio": -10.0
            }
            """;

        mockMvc.perform(post("/api/servicios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(servicioInvalido))
                .andExpect(status().isBadRequest());

        when(servicioService.buscarPorId(1)).thenReturn(guardado);
        mockMvc.perform(put("/api/servicios/1")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(servicioValido))
                .andExpect(status().isOk());

        doNothing().when(servicioService).eliminar(1);
        mockMvc.perform(delete("/api/servicios/1")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());
    }
}
