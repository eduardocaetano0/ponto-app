package br.com.ponto.servidor.dominio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EscalaRepository extends JpaRepository<Escala, Long> {

    List<Escala> findByDataBetween(LocalDate inicio, LocalDate fim);

    List<Escala> findByFuncionarioAndDataBetween(Funcionario funcionario, LocalDate inicio, LocalDate fim);

    Optional<Escala> findByFuncionarioAndData(Funcionario funcionario, LocalDate data);
}
