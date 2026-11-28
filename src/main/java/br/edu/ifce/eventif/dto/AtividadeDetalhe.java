package br.edu.ifce.eventif.dto;

import br.edu.ifce.eventif.model.Atividade;

/**
 * Uma atividade na página de detalhes do evento (RF10, tela 2), com o que a tela precisa para
 * decidir o botão: vagas restantes, se o usuário logado já está inscrito e se a atividade já começou.
 * Os valores são calculados no InscricaoService; o template só lê.
 */
public record AtividadeDetalhe(Atividade atividade, long vagasRestantes, boolean inscrito, boolean jaComecou) {

    public boolean esgotada() {
        return vagasRestantes <= 0;
    }
}
