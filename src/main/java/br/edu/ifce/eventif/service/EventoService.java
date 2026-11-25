package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.EventoForm;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Atividade;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.model.Evento;
import br.edu.ifce.eventif.model.StatusEvento;
import br.edu.ifce.eventif.model.Usuario;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import br.edu.ifce.eventif.repository.EventoRepository;
import br.edu.ifce.eventif.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Eventos: vitrine pública (RF09) e área do organizador (RF05, RF06, RN02, RS05).
 *
 * Em todo método do organizador, o email vem da sessão (principal.getName() no controller),
 * nunca de um campo de formulário.
 */
@Service
public class EventoService {

    // Mensagens da seção 9 do DIVISAO.md (package-private para os testes conferirem o texto exato).
    static final String MSG_DATAS = "A data de fim não pode ser anterior à data de início.";
    static final String MSG_ATIVIDADES_FORA = "Existem atividades fora do novo período do evento.";
    static final String MSG_PUBLICAR = "Só é possível publicar um evento em rascunho.";
    static final String MSG_ENCERRAR = "Só é possível encerrar um evento publicado.";
    static final String MSG_EXCLUIR = "Só é possível excluir eventos em rascunho.";
    static final String MSG_CATEGORIA = "Categoria não encontrada.";
    static final String MSG_EDITAR_ENCERRADO = "Não é possível editar um evento encerrado.";
    static final String MSG_PUBLICAR_SEM_ATIVIDADE = "Cadastre pelo menos uma atividade antes de publicar o evento.";

    // "Meus eventos": mais recentes primeiro; o id desempata.
    private static final Sort ORDEM_ORGANIZADOR = Sort.by("dataInicio").descending().and(Sort.by("id"));

    private final EventoRepository eventoRepository;
    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;

    public EventoService(EventoRepository eventoRepository,
                         CategoriaRepository categoriaRepository,
                         UsuarioRepository usuarioRepository) {
        this.eventoRepository = eventoRepository;
        this.categoriaRepository = categoriaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // ---------- Vitrine pública (RF09) ----------

    /**
     * RF09: vitrine pública. Só eventos PUBLICADOS, paginados (RT02), com filtro opcional por categoria.
     * categoriaId nulo significa "todas as categorias".
     */
    @Transactional(readOnly = true)
    public Page<Evento> listarPublicados(Long categoriaId, Pageable pageable) {
        if (categoriaId == null) {
            return eventoRepository.findByStatus(StatusEvento.PUBLICADO, pageable);
        }
        return eventoRepository.findByStatusAndCategoriaId(StatusEvento.PUBLICADO, categoriaId, pageable);
    }

    /** Categorias em ordem alfabética: select do filtro da home e do formulário de evento. */
    @Transactional(readOnly = true)
    public List<Categoria> listarCategorias() {
        return categoriaRepository.findAll(Sort.by("nome"));
    }

    // ---------- Área do organizador (RF05, RF06) ----------

    /** Tela 6: só os eventos do organizador logado. */
    @Transactional(readOnly = true)
    public List<Evento> listarDoOrganizador(String email) {
        return eventoRepository.findByOrganizadorEmail(email, ORDEM_ORGANIZADOR);
    }

    /**
     * RS05: devolve o evento só se ele for do organizador logado.
     *
     * - id inexistente: 404 (RecursoNaoEncontradoException).
     * - evento de outro organizador: 403 (AccessDeniedException, que o Spring Security trata).
     *
     * Todo endpoint que recebe id de evento passa por aqui. J4 (atividades) e J5 (inscritos)
     * também devem usar este método, a partir do evento da atividade.
     */
    @Transactional(readOnly = true)
    public Evento buscarDoOrganizador(Long id, String email) {
        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        if (!evento.getOrganizador().getEmail().equals(email)) {
            throw new AccessDeniedException("Este evento pertence a outro organizador.");
        }
        return evento;
    }

    /**
     * Evento que o organizador pode editar: é dele (RS05) e não está ENCERRADO.
     * Evento encerrado fica congelado, porque os certificados (RN07) são gerados a partir dele.
     */
    @Transactional(readOnly = true)
    public Evento buscarParaEdicao(Long id, String email) {
        Evento evento = buscarDoOrganizador(id, email);
        if (evento.getStatus() == StatusEvento.ENCERRADO) {
            throw new BusinessException(MSG_EDITAR_ENCERRADO);
        }
        return evento;
    }

    /** RF05: o evento nasce em RASCUNHO (padrão da entidade) e o organizador vem da sessão. */
    @Transactional
    public Evento criar(EventoForm form, String email) {
        validarDatas(form.getDataInicio(), form.getDataFim());

        Usuario organizador = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Usuário logado não existe: " + email));

        Evento evento = new Evento(form.getTitulo().trim(), form.getDataInicio(), form.getDataFim(),
                buscarCategoria(form.getCategoriaId()), organizador);
        copiarTextos(form, evento);
        return eventoRepository.save(evento);
    }

    /** RF05: edita dados e datas (RASCUNHO ou PUBLICADO). Status e organizador não mudam aqui. */
    @Transactional
    public Evento atualizar(Long id, EventoForm form, String email) {
        Evento evento = buscarParaEdicao(id, email);

        validarDatas(form.getDataInicio(), form.getDataFim());
        validarAtividadesNoPeriodo(evento, form.getDataInicio(), form.getDataFim());

        evento.setTitulo(form.getTitulo().trim());
        evento.setDataInicio(form.getDataInicio());
        evento.setDataFim(form.getDataFim());
        evento.setCategoria(buscarCategoria(form.getCategoriaId()));
        copiarTextos(form, evento);
        return evento;   // entidade gerenciada: o UPDATE sai no fim da transação
    }

    /**
     * Só em RASCUNHO. Como inscrição exige evento PUBLICADO (RN03) e o status só anda para a frente,
     * um evento em rascunho nunca tem inscrições: excluir não apaga dado de participante.
     * As atividades saem junto (cascade da entidade).
     */
    @Transactional
    public void excluir(Long id, String email) {
        Evento evento = buscarDoOrganizador(id, email);
        if (evento.getStatus() != StatusEvento.RASCUNHO) {
            throw new BusinessException(MSG_EXCLUIR);
        }
        eventoRepository.delete(evento);
    }

    /**
     * RF06: RASCUNHO → PUBLICADO. Precisa de pelo menos uma atividade: sem ela, o evento
     * apareceria na home sem nada em que se inscrever.
     */
    @Transactional
    public void publicar(Long id, String email) {
        Evento evento = buscarDoOrganizador(id, email);
        if (evento.getStatus() != StatusEvento.RASCUNHO) {
            throw new BusinessException(MSG_PUBLICAR);
        }
        if (evento.getAtividades().isEmpty()) {
            throw new BusinessException(MSG_PUBLICAR_SEM_ATIVIDADE);
        }
        evento.setStatus(StatusEvento.PUBLICADO);
    }

    /** RF06: PUBLICADO → ENCERRADO. */
    @Transactional
    public void encerrar(Long id, String email) {
        Evento evento = buscarDoOrganizador(id, email);
        if (evento.getStatus() != StatusEvento.PUBLICADO) {
            throw new BusinessException(MSG_ENCERRAR);
        }
        evento.setStatus(StatusEvento.ENCERRADO);
    }

    // ---------- Regras auxiliares ----------

    /** RN02 (evento): dataFim pode ser igual a dataInicio (evento de um dia), mas não anterior. */
    private void validarDatas(LocalDate dataInicio, LocalDate dataFim) {
        if (dataFim.isBefore(dataInicio)) {
            throw new BusinessException(MSG_DATAS);
        }
    }

    /**
     * RN02 ao editar: as atividades já cadastradas precisam caber no novo período
     * (decisão 1 da seção 9: compara a data do início e a data do fim de cada atividade).
     */
    private void validarAtividadesNoPeriodo(Evento evento, LocalDate dataInicio, LocalDate dataFim) {
        for (Atividade atividade : evento.getAtividades()) {
            boolean comecaAntes = atividade.getInicio().toLocalDate().isBefore(dataInicio);
            boolean terminaDepois = atividade.getFim().toLocalDate().isAfter(dataFim);
            if (comecaAntes || terminaDepois) {
                throw new BusinessException(MSG_ATIVIDADES_FORA);
            }
        }
    }

    // Um id de categoria forjado no POST vira mensagem, não erro 500.
    private Categoria buscarCategoria(Long categoriaId) {
        return categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new BusinessException(MSG_CATEGORIA));
    }

    // Campos opcionais: texto em branco vira null, para não gravar "   " no banco.
    private void copiarTextos(EventoForm form, Evento evento) {
        evento.setDescricao(vazioParaNull(form.getDescricao()));
        evento.setLocal(vazioParaNull(form.getLocal()));
    }

    private static String vazioParaNull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
