package com.br.estudos.rejeitados.Service;

import com.br.estudos.rejeitados.Repository.RejeitadoJdbcRepository;
import com.br.estudos.rejeitados.model.FaseErro;
import com.br.estudos.rejeitados.model.RegistroRejeitados;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Único lugar que sabe como gravar rejeitados. Quem quiser gravar (listener) passa por ele.
 */
@Service
@RequiredArgsConstructor
public class RejeitadoService {


    private final MeterRegistry meterRegistry;
    private final RejeitadoJdbcRepository rejeitadoJdbcRepository;

    // transação própria: o rejeitado não some se o chunk do batch der rollback
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(String step, FaseErro faseErro,
                          String tipoRegistro, Long linha,
                          String bruto, Throwable throwable) {

        RegistroRejeitados registro = new RegistroRejeitados(
                step,
                faseErro,
                tipoRegistro,
                linha,
                truncar(bruto, 2000),
                truncar(throwable.getMessage(), 1000),
                throwable.getClass().getSimpleName(),
                LocalDateTime.now()
        );

        rejeitadoJdbcRepository.salvar(registro);

        Counter.builder("etl.registros.rejeitados") //nome da materica do datadog
                .description("Registros rejeitados pelo Etl")
                .tag("fase", faseErro.name())
                .tag("tipo", normalizarTipo(tipoRegistro))
                .tag("excecao", throwable.getClass().getSimpleName())
                .register(meterRegistry) //cria a metrica, ou reaproveita se já existe
                .increment();
    }

    // evita estourar o tamanho da coluna no Oracle
    private String truncar(String texto, int max) {
        if (texto == null) return null;
        return texto.length() <= max ? texto : texto.substring(0, max);
    }

    // arquivo (já apareceu "ITEN"); se virasse tag direto, cada variação criaria uma série nova
    // no Datadog ("alta cardinalidade" = custo maior). Qualquer coisa inesperada vira OUTRO.
    private String normalizarTipo(String tipo){
        if ("PEDIDO".equals(tipo)) return "PEDIDO";
        if ("ITEM".equals(tipo) || "ITEMS".equals(tipo)) return "ITEM";
        return "OUTRO";
    }
}