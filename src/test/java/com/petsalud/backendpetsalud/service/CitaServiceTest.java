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
class CitaServiceTest {
    @Mock CitaRepository citas;
    @Mock MascotaRepository mascotas;
    @Mock UsuarioRepository usuarios;
    @InjectMocks CitaServiceImpl servicio;

    private final LocalDateTime fecha = LocalDateTime.of(2030, 2, 1, 10, 0);
    private final Mascota mascota = Mascota.builder().id(1L).build();
    private final Usuario veterinario = Usuario.builder().id(2L).rol(Rol.VETERINARIO).build();

    private void prepararParticipantes(Usuario asignado) {
        when(mascotas.findById(1L)).thenReturn(Optional.of(mascota));
        when(usuarios.findById(2L)).thenReturn(Optional.of(asignado));
    }

    @Test
    void agendaConFechaMotivoMascotaYVeterinario() {
        prepararParticipantes(veterinario);
        when(citas.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Cita cita = servicio.agendarCita(1L, 2L, fecha, "Control");
        assertAll(() -> assertSame(mascota, cita.getMascota()),
                () -> assertSame(veterinario, cita.getVeterinario()),
                () -> assertEquals(fecha, cita.getFechaHora()),
                () -> assertEquals("Control", cita.getMotivo()),
                () -> assertEquals("Agendada", cita.getEstado()));
        verify(citas).save(cita);
    }

    @Test
    void mascotaInexistenteImpideAgendar() {
        when(mascotas.findById(1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.agendarCita(1L, 2L, fecha, "Control"));
        verifyNoInteractions(usuarios, citas);
    }

    @Test
    void veterinarioInexistenteImpideAgendar() {
        when(mascotas.findById(1L)).thenReturn(Optional.of(mascota));
        when(usuarios.findById(2L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.agendarCita(1L, 2L, fecha, "Control"));
        verifyNoInteractions(citas);
    }

    @Test
    void usuarioSinRolClinicoImpideAgendar() {
        prepararParticipantes(Usuario.builder().rol(Rol.CLIENTE).build());
        assertThrows(IllegalArgumentException.class, () -> servicio.agendarCita(1L, 2L, fecha, "Control"));
        verifyNoInteractions(citas);
    }

    @Test
    void motivoEnBlancoImpideAgendar() {
        prepararParticipantes(veterinario);
        assertThrows(IllegalArgumentException.class, () -> servicio.agendarCita(1L, 2L, fecha, " "));
        verifyNoInteractions(citas);
    }

    @Test
    void horarioOcupadoImpideAgendar() {
        prepararParticipantes(veterinario);
        when(citas.existsByVeterinarioIdAndFechaHoraAndEstadoNot(2L, fecha, "Cancelada")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> servicio.agendarCita(1L, 2L, fecha, "Control"));
        verify(citas, never()).save(any());
    }

    @Test
    void completaYCancelaGuardandoElEstado() {
        Cita cita = Cita.builder().id(4L).estado("Agendada").build();
        when(citas.findById(4L)).thenReturn(Optional.of(cita));
        when(citas.save(cita)).thenReturn(cita);
        assertEquals("Completada", servicio.actualizarEstadoCita(4L, "Completada").getEstado());
        cita.setEstado("Agendada");
        servicio.cancelarCita(4L);
        assertEquals("Cancelada", cita.getEstado());
        verify(citas, times(2)).save(cita);
        verify(citas, never()).deleteById(4L);
    }

    @Test
    void estadoDesconocidoOCitaInexistenteImpidenModificar() {
        assertThrows(IllegalArgumentException.class, () -> servicio.actualizarEstadoCita(4L, "Pendiente"));
        when(citas.findById(4L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.actualizarEstadoCita(4L, "Completada"));
        verify(citas, never()).save(any());
    }

    @Test
    void consultaPorIdMascotaVeterinarioYFechas() {
        Cita cita = Cita.builder().id(4L).build();
        List<Cita> resultado = List.of(cita);
        when(citas.findById(4L)).thenReturn(Optional.of(cita));
        when(citas.findByMascotaId(1L)).thenReturn(resultado);
        when(citas.findByVeterinarioId(2L)).thenReturn(resultado);
        when(citas.findByFechaHoraBetween(fecha, fecha.plusHours(1))).thenReturn(resultado);
        assertSame(cita, servicio.obtenerCitaPorId(4L).orElseThrow());
        assertEquals(resultado, servicio.listarCitasPorMascota(1L));
        assertEquals(resultado, servicio.listarCitasPorVeterinario(2L));
        assertEquals(resultado, servicio.listarCitasEntreFechas(fecha, fecha.plusHours(1)));
    }

}
