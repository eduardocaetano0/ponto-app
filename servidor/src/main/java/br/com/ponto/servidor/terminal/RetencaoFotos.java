package br.com.ponto.servidor.terminal;

import br.com.ponto.servidor.dominio.MarcacaoRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * LGPD: a foto do rosto só fica guardada pelo prazo de retenção ({@code ponto.fotos.retencao-dias}).
 * Depois disso a imagem é apagada; a batida e o hash SHA-256 da foto continuam como registro.
 */
@Component
public class RetencaoFotos {

    private static final Logger log = LoggerFactory.getLogger(RetencaoFotos.class);

    private final MarcacaoRepository marcacoes;
    private final EntityManager em;
    private final Clock relogio;
    private final Duration prazo;

    public RetencaoFotos(MarcacaoRepository marcacoes, EntityManager em, Clock relogio,
                         @Value("${ponto.fotos.retencao-dias:365}") int dias) {
        this.marcacoes = marcacoes;
        this.em = em;
        this.relogio = relogio;
        this.prazo = Duration.ofDays(dias);
    }

    /** Todo dia às 3h (hora de Brasília). Devolve quantas fotos apagou. */
    @Scheduled(cron = "0 0 3 * * *", zone = "America/Sao_Paulo")
    @Transactional
    public int apagarAntigas() {
        Instant limite = relogio.instant().minus(prazo);
        int total = 0;
        List<Long> lote;
        while (!(lote = marcacoes.fotosRecebidasAntesDe(limite, PageRequest.of(0, 500))).isEmpty()) {
            marcacoes.soltarFotos(lote);
            em.createQuery("delete from Foto f where f.id in :ids").setParameter("ids", lote).executeUpdate();
            total += lote.size();
        }
        if (total > 0) log.info("Retenção: {} fotos com mais de {} dias apagadas", total, prazo.toDays());
        return total;
    }
}
