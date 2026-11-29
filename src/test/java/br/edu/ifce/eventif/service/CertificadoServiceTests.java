package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.Certificado;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.Inscricao;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.TipoAtividade;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.InscricaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * EX04 (J8): testes de unidade do CertificadoService (RN07) com JUnit e Mockito, sem Spring e sem banco.
 */
@ExtendWith(MockitoExtension.class)
class CertificadoServiceTests {

    private static final String LIA = "lia@teste.com";

    @Mock private EventoRepository eventoRepository;
    @Mock private InscricaoRepository inscricaoRepository;

    @InjectMocks private CertificadoService certificadoService;

    private Evento evento;
    private Usuario lia;

    @BeforeEach
    void preparar() {
        evento = new Evento("Congresso de Computação", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                new Categoria("Congresso"), new Usuario("Ana Organizadora", "ana@teste.com", "hash"));
        lia = new Usuario("Lia Souza", LIA, "hash");
        // lenient: o teste do evento inexistente usa outro id e não passa por aqui.
        lenient().when(eventoRepository.findById(10L)).thenReturn(Optional.of(evento));
    }

    @Test
    void rn07EventoEncerradoSemPresencaLancaBusinessException() {
        evento.setStatus(StatusEvento.ENCERRADO);
        when(inscricaoRepository.findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc(10L, LIA))
                .thenReturn(List.of());

        assertThatThrownBy(() -> certificadoService.gerar(LIA, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CertificadoService.MSG_SEM_PRESENCA);
    }

    @Test
    void rn07EventoPublicadoLancaBusinessExceptionSemConsultarPresenca() {
        evento.setStatus(StatusEvento.PUBLICADO);

        assertThatThrownBy(() -> certificadoService.gerar(LIA, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CertificadoService.MSG_NAO_ENCERRADO);
        verifyNoInteractions(inscricaoRepository);
    }

    @Test
    void rn07EventoEmRascunhoLancaBusinessException() {
        evento.setStatus(StatusEvento.RASCUNHO);

        assertThatThrownBy(() -> certificadoService.gerar(LIA, 10L))
                .hasMessage(CertificadoService.MSG_NAO_ENCERRADO);
    }

    @Test
    void eventoInexistenteLancaRecursoNaoEncontrado() {
        when(eventoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> certificadoService.gerar(LIA, 99L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void certificadoTemSoAsAtividadesComPresencaEASomaDaCargaHoraria() {
        evento.setStatus(StatusEvento.ENCERRADO);
        // O repository já devolve só as presenças (presente = true), em ordem de início.
        when(inscricaoRepository.findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc(10L, LIA))
                .thenReturn(List.of(presenca("Palestra de abertura", 10, 2), presenca("Oficina de Spring", 11, 4)));

        Certificado certificado = certificadoService.gerar(LIA, 10L);

        assertThat(certificado.participante()).isEqualTo("Lia Souza");
        assertThat(certificado.evento()).isEqualTo("Congresso de Computação");
        assertThat(certificado.organizador()).isEqualTo("Ana Organizadora");
        assertThat(certificado.atividades()).extracting(Certificado.Item::titulo)
                .containsExactly("Palestra de abertura", "Oficina de Spring");
        assertThat(certificado.totalHoras()).isEqualTo(6);
    }

    private Inscricao presenca(String titulo, int dia, int cargaHoraria) {
        Atividade atividade = new Atividade(titulo, "Prof. X", TipoAtividade.PALESTRA,
                LocalDateTime.of(2026, 12, dia, 9, 0), LocalDateTime.of(2026, 12, dia, 11, 0), 30, cargaHoraria);
        evento.adicionarAtividade(atividade);
        Inscricao inscricao = new Inscricao(lia, atividade);
        inscricao.setPresente(true);
        return inscricao;
    }
}
