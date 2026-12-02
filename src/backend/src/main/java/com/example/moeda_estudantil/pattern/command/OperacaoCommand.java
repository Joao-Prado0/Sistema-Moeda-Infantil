package com.example.moeda_estudantil.pattern.command;

import com.example.moeda_estudantil.model.Transacao;

/**
 * Interface do padrão GoF Command para encapsular operações de negócio
 * (envio e resgate de moedas) permitindo registro, cancelamento e estorno
 * compensatório independente de quem as solicita.
 */
public interface OperacaoCommand {

    Transacao executar();

    Transacao estornar(String motivoEstorno);

    void cancelar(String motivoCancelamento);
}
