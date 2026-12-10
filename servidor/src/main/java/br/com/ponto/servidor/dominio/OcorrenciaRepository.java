package br.com.ponto.servidor.dominio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OcorrenciaRepository extends JpaRepository<Ocorrencia, Long> {

    boolean existsByFuncionario(Funcionario funcionario);

    Optional<Ocorrencia> findByFuncionarioAndData(Funcionario funcionario, LocalDate data);

    List<Ocorrencia> findByFuncionarioAndDataBetweenOrderByDataAsc(Funcionario funcionario, LocalDate inicio, LocalDate fim);
}
