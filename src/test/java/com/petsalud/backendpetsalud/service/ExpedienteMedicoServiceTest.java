package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.*;
import com.petsalud.backendpetsalud.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpedienteMedicoServiceTest {
    @Mock ExpedienteMedicoRepository fichas;
    @Mock MascotaRepository mascotas;
    @Mock UsuarioRepository usuarios;
    @InjectMocks ExpedienteMedicoServiceImpl servicio;

    private final Mascota mascota = Mascota.builder().id(1L).build();
    private final ExpedienteMedico registro = ExpedienteMedico.builder()
            .descripcion("Control").diagnostico("Dermatitis").tratamiento("Seguimiento").build();

    @Test
    void guardaRegistroCompletoConFechaYMascota() {
        Usuario veterinario = Usuario.builder().rol(Rol.VETERINARIO).build();
        when(mascotas.findById(1L)).thenReturn(Optional.of(mascota));
        when(usuarios.findById(2L)).thenReturn(Optional.of(veterinario));
        when(fichas.save(registro)).thenReturn(registro);

        LocalDateTime antes = LocalDateTime.now();
        ExpedienteMedico guardado = servicio.agregarRegistro(1L, 2L, registro);
        LocalDateTime despues = LocalDateTime.now();

        assertAll(() -> assertSame(mascota, guardado.getMascota()),
                () -> assertSame(veterinario, guardado.getVeterinario()),
                () -> assertEquals("Control", guardado.getDescripcion()),
                () -> assertEquals("Dermatitis", guardado.getDiagnostico()),
                () -> assertEquals("Seguimiento", guardado.getTratamiento()),
                () -> assertFalse(guardado.getFecha().isBefore(antes)),
                () -> assertFalse(guardado.getFecha().isAfter(despues)));
    }

    @Test
    void rechazaCadaCampoClinicoAusenteAntesDePersistir() {
        for (ExpedienteMedico incompleto : List.of(
                ExpedienteMedico.builder().diagnostico("D").tratamiento("T").build(),
                ExpedienteMedico.builder().descripcion("C").diagnostico(" ").tratamiento("T").build(),
                ExpedienteMedico.builder().descripcion("C").diagnostico("D").build())) {
            assertThrows(IllegalArgumentException.class, () -> servicio.agregarRegistro(1L, 2L, incompleto));
        }
        verifyNoInteractions(fichas, mascotas, usuarios);
    }

    @Test
    void rechazaMascotaInexistente() {
        when(mascotas.findById(1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.agregarRegistro(1L, 2L, registro));
        verifyNoInteractions(fichas, usuarios);
    }

    @Test
    void rechazaVeterinarioInexistenteOConRolIncorrecto() {
        when(mascotas.findById(1L)).thenReturn(Optional.of(mascota));
        when(usuarios.findById(2L)).thenReturn(Optional.empty(),
                Optional.of(Usuario.builder().rol(Rol.CLIENTE).build()));
        assertThrows(IllegalArgumentException.class, () -> servicio.agregarRegistro(1L, 2L, registro));
        assertThrows(IllegalArgumentException.class, () -> servicio.agregarRegistro(1L, 2L, registro));
        verifyNoInteractions(fichas);
    }

    @Test
    void consultaYEliminaPorIdYListaPorMascota() {
        when(fichas.findById(3L)).thenReturn(Optional.of(registro));
        when(fichas.findByMascotaId(1L)).thenReturn(List.of(registro));
        assertSame(registro, servicio.obtenerRegistroPorId(3L).orElseThrow());
        assertEquals(List.of(registro), servicio.listarRegistrosPorMascota(1L));
        servicio.eliminarRegistro(3L);
        verify(fichas).deleteById(3L);
    }

}
