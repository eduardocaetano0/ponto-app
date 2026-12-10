package br.com.ponto.servidor.dominio;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MarcacaoRepository extends JpaRepository<Marcacao, Long> {

    Optional<Marcacao> findByIdLocal(String idLocal);

    boolean existsByFuncionario(Funcionario funcionario);

    /** Todas as marcações do período, inclusive as corrigidas (histórico). */
    List<Marcacao> findByFuncionarioAndDataHoraBetweenOrderByDataHoraAsc(
            Funcionario funcionario, LocalDateTime inicio, LocalDateTime fim);

    /** Batidas que valem num dia, em ordem de hora. */
    default List<Marcacao> ativasDoDia(Funcionario f, LocalDate dia) {
        return findByFuncionarioAndSituacaoAndDataHoraBetweenOrderByDataHoraAsc(
                f, Marcacao.Situacao.ATIVA, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay().minusNanos(1));
    }

    List<Marcacao> findByFuncionarioAndSituacaoAndDataHoraBetweenOrderByDataHoraAsc(
            Funcionario funcionario, Marcacao.Situacao situacao, LocalDateTime inicio, LocalDateTime fim);

    @Query("select f.dados from Marcacao m join m.foto f where m.id = :id")
    Optional<byte[]> fotoDe(@Param("id") Long id);

    /** Ids das fotos de batidas recebidas antes do limite (retenção LGPD). */
    @Query("select m.foto.id from Marcacao m where m.foto is not null and m.recebidoEm < :limite order by m.foto.id")
    List<Long> fotosRecebidasAntesDe(@Param("limite") Instant limite, Pageable pagina);

    /** Solta as fotos das marcações; o hash continua como prova de que houve foto. */
    @Modifying
    @Query("update Marcacao m set m.foto = null where m.foto.id in :fotos")
    int soltarFotos(@Param("fotos") List<Long> fotos);
}
