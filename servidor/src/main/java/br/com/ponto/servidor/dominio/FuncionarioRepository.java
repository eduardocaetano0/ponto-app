package br.com.ponto.servidor.dominio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FuncionarioRepository extends JpaRepository<Funcionario, Long> {

    Optional<Funcionario> findByMatricula(String matricula);

    List<Funcionario> findAllByOrderByNomeAsc();

    List<Funcionario> findByAtivoTrueOrderByNomeAsc();
}
