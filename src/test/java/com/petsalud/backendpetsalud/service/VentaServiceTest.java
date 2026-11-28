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
class VentaServiceTest {
    @Mock VentaRepository ventas;
    @Mock ProductoRepository productos;
    @Mock UsuarioRepository usuarios;
    @InjectMocks VentaServiceImpl servicio;

    private final Usuario cliente = Usuario.builder().id(1L).rol(Rol.CLIENTE).build();
    private final List<Long> ids = List.of(2L, 3L);
    private final Producto alimento = Producto.builder().id(2L).nombre("Alimento")
            .stock(1).precio(new BigDecimal("2500.50")).build();
    private final Producto correa = Producto.builder().id(3L).nombre("Correa")
            .stock(4).precio(new BigDecimal("1999.50")).build();

    @Test
    void calculaTotalVinculaProductosYDescuentaUltimaUnidad() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        when(productos.buscarParaVenta(ids)).thenReturn(List.of(alimento, correa));
        when(ventas.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Venta venta = servicio.realizarVenta(1L, ids);
        assertAll(() -> assertSame(cliente, venta.getUsuario()),
                () -> assertEquals(List.of(alimento, correa), venta.getProductos()),
                () -> assertEquals(new BigDecimal("4500.00"), venta.getTotal()),
                () -> assertNotNull(venta.getFecha()),
                () -> assertEquals(0, alimento.getStock()),
                () -> assertEquals(3, correa.getStock()));
        verify(productos).save(alimento);
        verify(productos).save(correa);
        verify(ventas).save(venta);
    }

    @Test
    void segundoProductoSinStockNoGeneraDescuentoParcial() {
        correa.setStock(0);
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        when(productos.buscarParaVenta(ids)).thenReturn(List.of(alimento, correa));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, ids));
        assertEquals(1, alimento.getStock());
        verify(productos, never()).save(any());
        verifyNoInteractions(ventas);
    }

    @Test
    void precioNegativoONuloImpideVenta() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        when(productos.buscarParaVenta(ids)).thenReturn(List.of(alimento, correa));
        correa.setPrecio(BigDecimal.valueOf(-1));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, ids));
        correa.setPrecio(null);
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, ids));
        assertEquals(1, alimento.getStock());
        verify(productos, never()).save(any());
        verifyNoInteractions(ventas);
    }

    @Test
    void rechazaListaNulaVaciaConNulosORepetidos() {
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, null));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, List.of()));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, Arrays.asList(2L, null)));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, List.of(2L, 2L)));
        verifyNoInteractions(usuarios, productos, ventas);
    }

    @Test
    void rechazaVentaConUsuarioInexistente() {
        when(usuarios.findById(1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, ids));
        verifyNoInteractions(productos, ventas);
    }

    @Test
    void rechazaVentaConProductoInexistente() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(cliente));
        when(productos.buscarParaVenta(ids)).thenReturn(List.of(alimento));
        assertThrows(IllegalArgumentException.class, () -> servicio.realizarVenta(1L, ids));
        verify(productos, never()).save(any());
        verifyNoInteractions(ventas);
    }

    @Test
    void consultaPorIdUsuarioYListadoGeneral() {
        Venta venta = Venta.builder().id(6L).usuario(cliente).build();
        when(ventas.findById(6L)).thenReturn(Optional.of(venta));
        when(ventas.findByUsuarioId(1L)).thenReturn(List.of(venta));
        when(ventas.findAll()).thenReturn(List.of(venta));
        assertSame(venta, servicio.obtenerVentaPorId(6L).orElseThrow());
        assertEquals(List.of(venta), servicio.listarVentasPorUsuario(1L));
        assertEquals(List.of(venta), servicio.listarTodasLasVentas());
    }

}
