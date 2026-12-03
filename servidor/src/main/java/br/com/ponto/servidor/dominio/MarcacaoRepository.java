package br.com.ponto.servidor.dominio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MarcacaoRepository extends JpaRepository<Marcacao, Long> {

    Optional<Marcacao> findByIdLocal(String idLocal);

    /** Todas as marcações do período, inclusive as corrigidas (histórico). */
    List<Marcacao> findByFuncionarioAndDataHoraBetweenOrderByDataHoraAsc(
            Funcionario funcionario, LocalDateTime inicio, LocalDateTime fim);

    List<Marcacao> findByFuncionarioAndSituacaoAndDataHoraBetweenOrderByDataHoraAsc(
            Funcionario funcionario, Marcacao.Situacao situacao, LocalDateTime inicio, LocalDateTime fim);

    @Query("select f.dados from Marcacao m join m.foto f where m.id = :id")
    Optional<byte[]> fotoDe(@Param("id") Long id);
}
