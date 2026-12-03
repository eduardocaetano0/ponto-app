package br.com.ponto.servidor.dominio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TurnoRepository extends JpaRepository<Turno, Long> {

    List<Turno> findAllByOrderByAtivoDescEntradaAsc();

    List<Turno> findByAtivoTrueOrderByEntradaAsc();
}
