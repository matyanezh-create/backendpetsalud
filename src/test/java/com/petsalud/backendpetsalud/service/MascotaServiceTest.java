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
class MascotaServiceTest {
    @Mock MascotaRepository mascotas;
    @Mock UsuarioRepository usuarios;
    @InjectMocks MascotaServiceImpl servicio;

    private final Usuario propietario = Usuario.builder().id(1L).rol(Rol.CLIENTE).build();
    private final Mascota mascota = Mascota.builder().id(2L).nombre("Luna").build();

    @Test
    void registraVariasMascotasParaElMismoPropietario() {
        Mascota segunda = Mascota.builder().nombre("Milo").build();
        when(usuarios.findById(1L)).thenReturn(Optional.of(propietario));
        when(mascotas.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertSame(propietario, servicio.registrarMascota(mascota, 1L).getPropietario());
        assertSame(propietario, servicio.registrarMascota(segunda, 1L).getPropietario());
        verify(mascotas).save(mascota);
        verify(mascotas).save(segunda);
    }

    @Test
    void rechazaPropietarioInexistente() {
        when(usuarios.findById(1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.registrarMascota(mascota, 1L));
        verifyNoInteractions(mascotas);
    }

    @Test
    void actualizaPerfilSinModificarPropietarioCitasNiFichas() {
        mascota.setPropietario(propietario);
        Cita cita = Cita.builder().mascota(mascota).build();
        ExpedienteMedico ficha = ExpedienteMedico.builder().mascota(mascota).build();
        mascota.setCitas(List.of(cita));
        mascota.setExpedientesMedicos(List.of(ficha));
        LocalDate nacimiento = LocalDate.of(2022, 9, 7);
        Mascota cambios = Mascota.builder().nombre("Luna María").especie("Canina").raza("Mestiza")
                .sexo("Hembra").fechaNacimiento(nacimiento).propietario(new Usuario()).build();
        when(mascotas.findById(2L)).thenReturn(Optional.of(mascota));
        when(mascotas.save(mascota)).thenReturn(mascota);
        Mascota actualizada = servicio.actualizarMascota(2L, cambios);
        assertAll(() -> assertEquals("Luna María", actualizada.getNombre()),
                () -> assertEquals("Canina", actualizada.getEspecie()),
                () -> assertEquals("Mestiza", actualizada.getRaza()),
                () -> assertEquals("Hembra", actualizada.getSexo()),
                () -> assertEquals(nacimiento, actualizada.getFechaNacimiento()),
                () -> assertSame(propietario, actualizada.getPropietario()),
                () -> assertSame(cita, actualizada.getCitas().get(0)),
                () -> assertSame(ficha, actualizada.getExpedientesMedicos().get(0)),
                () -> assertSame(actualizada, cita.getMascota()),
                () -> assertSame(actualizada, ficha.getMascota()));
    }

    @Test
    void actualizarMascotaInexistenteNoPersisteCambios() {
        when(mascotas.findById(2L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.actualizarMascota(2L, mascota));
        verify(mascotas, never()).save(any());
    }

    @Test
    void consultaYEliminaPorIdYListaPorPropietario() {
        when(mascotas.findById(2L)).thenReturn(Optional.of(mascota));
        when(mascotas.findByPropietarioId(1L)).thenReturn(List.of(mascota));
        assertSame(mascota, servicio.obtenerMascotaPorId(2L).orElseThrow());
        assertEquals(List.of(mascota), servicio.listarMascotasPorPropietario(1L));
        servicio.eliminarMascota(2L);
        verify(mascotas).deleteById(2L);
    }

}
