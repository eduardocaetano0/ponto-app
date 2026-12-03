package br.com.ponto.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class JanelaCorrecaoTest {
    private val marcada = LocalTime.of(8, 0, 0)

    @Test fun dentroDoPrazo() = assertTrue(podeCorrigir(marcada, LocalTime.of(8, 10, 0)))

    @Test fun foraDoPrazo() = assertFalse(podeCorrigir(marcada, LocalTime.of(8, 10, 1)))

    @Test fun horaAntesDaMarcacao() = assertFalse(podeCorrigir(marcada, LocalTime.of(7, 59, 0)))
}
