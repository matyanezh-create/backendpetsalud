package com.petsalud.backendpetsalud;

import com.petsalud.backendpetsalud.entity.*;
import com.petsalud.backendpetsalud.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:petsalud;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class SeguridadApiTest {
    private static final String CLAVE = "ClaveDePrueba!";
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired MascotaRepository mascotas;
    @Autowired ExpedienteMedicoRepository fichas;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper json;
    @Autowired ProductoRepository productos;
    @Autowired VentaRepository ventas;

    private Usuario veterinario;
    private Usuario cliente;
    private Mascota mascota;
    private String rutaFicha;

    @BeforeEach
    void prepararDatos() {
        cliente = cuenta("cliente@ejemplo.test", Rol.CLIENTE);
        veterinario = cuenta("vet@ejemplo.test", Rol.VETERINARIO);
        cuenta("admin@ejemplo.test", Rol.ADMIN);
        mascota = mascotas.save(Mascota.builder().nombre("Luna").propietario(cliente).build());
        ExpedienteMedico ficha = fichas.save(ExpedienteMedico.builder().mascota(mascota)
                .veterinario(veterinario).descripcion("Control").diagnostico("Sano").tratamiento("Control anual").build());
        rutaFicha = "/api/expedientes/" + ficha.getId();
    }

    private Usuario cuenta(String email, Rol rol) {
        return usuarios.save(Usuario.builder().email(email).password(encoder.encode(CLAVE)).rol(rol).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/citas/1", "/api/mascotas/1", "/api/expedientes/1", "/api/ventas", "/api/usuarios"})
    void peticionesAnonimasReciben401(String ruta) throws Exception {
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
    }

    @Test
    void contrasenaIncorrectaONombreDesconocidoReciben401() throws Exception {
        mvc.perform(get(rutaFicha).with(httpBasic("vet@ejemplo.test", "incorrecta")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(rutaFicha).with(httpBasic("desconocido@ejemplo.test", CLAVE)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultaClinicaPermiteVeterinarioYAdmin() throws Exception {
        for (String email : new String[]{"vet@ejemplo.test", "admin@ejemplo.test"}) {
            mvc.perform(get(rutaFicha).with(httpBasic(email, CLAVE))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.diagnostico").value("Sano"))
                    .andExpect(jsonPath("$.veterinario.password").doesNotExist());
        }
    }

    @Test
    void clienteNoTieneAccesoClinico() throws Exception {
        mvc.perform(get(rutaFicha).with(httpBasic("cliente@ejemplo.test", CLAVE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ventasYUsuariosRequierenAdministrador() throws Exception {
        for (String ruta : new String[]{"/api/ventas", "/api/usuarios"}) {
            for (String email : new String[]{"cliente@ejemplo.test", "vet@ejemplo.test"}) {
                mvc.perform(get(ruta).with(httpBasic(email, CLAVE))).andExpect(status().isForbidden());
            }
            mvc.perform(get(ruta).with(httpBasic("admin@ejemplo.test", CLAVE))).andExpect(status().isOk());
        }
    }

    @Test
    void soloAdministradorPuedeEliminarExpediente() throws Exception {
        mvc.perform(delete(rutaFicha).with(httpBasic("vet@ejemplo.test", CLAVE)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete(rutaFicha).with(httpBasic("admin@ejemplo.test", CLAVE)).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void clienteAgendaParaSuPropiaMascota() throws Exception {
        mvc.perform(post("/api/citas").with(httpBasic("cliente@ejemplo.test", CLAVE)).with(csrf())
                        .param("mascotaId", mascota.getId().toString())
                        .param("veterinarioId", veterinario.getId().toString())
                        .param("fechaHora", "2030-02-01T10:00").param("motivo", "Control"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("Agendada"))
                .andExpect(jsonPath("$.mascota.id").value(mascota.getId()));
    }

    @Test
    void registroPublicoCifraLaClaveYAsignaRolCliente() throws Exception {
        var respuesta = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        var token = json.readTree(respuesta.getResponse().getContentAsString());
        var sesion = (MockHttpSession) respuesta.getRequest().getSession(false);
        mvc.perform(post("/api/usuarios/registro").session(sesion)
                        .header(token.get("headerName").asText(), token.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nueva@ejemplo.test","password":"ClaveDePrueba!","nombre":"Ana"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
        Usuario usuario = usuarios.findByEmail("nueva@ejemplo.test").orElseThrow();
        assertNotEquals(CLAVE, usuario.getPassword());
        assertTrue(encoder.matches(CLAVE, usuario.getPassword()));
        mvc.perform(get("/api/productos").with(httpBasic(usuario.getEmail(), CLAVE)))
                .andExpect(status().isOk());
    }

    @Test
    void escrituraSinTokenCsrfEsRechazada() throws Exception {
        mvc.perform(delete(rutaFicha).with(httpBasic("admin@ejemplo.test", CLAVE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorRegistraVentaYDescuentaStockEnBase() throws Exception {
        Producto producto = productos.save(Producto.builder().nombre("Alimento")
                .precio(new BigDecimal("1500.00")).stock(1).build());
        mvc.perform(post("/api/ventas").with(httpBasic("admin@ejemplo.test", CLAVE)).with(csrf())
                        .param("usuarioId", cliente.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("[" + producto.getId() + "]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1500))
                .andExpect(jsonPath("$.productos[0].stock").value(0));
        assertEquals(0, productos.findById(producto.getId()).orElseThrow().getStock());
        assertEquals(1, ventas.findByUsuarioId(cliente.getId()).size());
    }

    @Test
    void consultaMascotaPermiteVeterinarioYRestringeCliente() throws Exception {
        String ruta = "/api/mascotas/" + mascota.getId();
        mvc.perform(get(ruta).with(httpBasic("vet@ejemplo.test", CLAVE)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Luna"));
        mvc.perform(get(ruta).with(httpBasic("cliente@ejemplo.test", CLAVE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void clienteRequiereVinculoDePropiedadParaAgendar() throws Exception {
        cuenta("otro@ejemplo.test", Rol.CLIENTE);
        mvc.perform(post("/api/citas").with(httpBasic("otro@ejemplo.test", CLAVE)).with(csrf())
                        .param("mascotaId", mascota.getId().toString())
                        .param("veterinarioId", veterinario.getId().toString())
                        .param("fechaHora", "2030-02-01T10:00").param("motivo", "Control"))
                .andExpect(status().isForbidden());
    }
}

