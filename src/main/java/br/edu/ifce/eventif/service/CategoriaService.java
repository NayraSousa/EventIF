package br.edu.ifce.eventif.service;

import br.edu.ifce.eventif.dto.CategoriaResumo;
import br.edu.ifce.eventif.exception.BusinessException;
import br.edu.ifce.eventif.exception.RecursoNaoEncontradoException;
import br.edu.ifce.eventif.model.Categoria;
import br.edu.ifce.eventif.repository.CategoriaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * RF03: CRUD de categorias pelo administrador (tela 10).
 * O acesso a /admin/** já exige ROLE_ADMIN (SecurityConfig); aqui ficam só as regras.
 */
@Service
public class CategoriaService {

    // Mensagens da seção 9 do DIVISAO.md (package-private para os testes conferirem o texto exato).
    static final String MSG_NOME_REPETIDO = "Já existe uma categoria com este nome.";
    static final String MSG_COM_EVENTOS = "Não é possível excluir uma categoria que possui eventos.";

    private final CategoriaRepository categoriaRepository;

    public CategoriaService(CategoriaRepository categoriaRepository) {
        this.categoriaRepository = categoriaRepository;
    }

    /** Tabela da tela 10: categorias em ordem alfabética, com o total de eventos de cada uma. */
    @Transactional(readOnly = true)
    public List<CategoriaResumo> listar() {
        return categoriaRepository.listarComTotalDeEventos();
    }

    /** id inexistente (por exemplo, trocado na URL) dá 404. */
    @Transactional(readOnly = true)
    public Categoria buscar(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada."));
    }

    @Transactional
    public Categoria criar(String nome) {
        String nomeLimpo = nome.trim();
        if (categoriaRepository.existsByNomeIgnoreCase(nomeLimpo)) {
            throw new BusinessException(MSG_NOME_REPETIDO);
        }
        return categoriaRepository.save(new Categoria(nomeLimpo));
    }

    @Transactional
    public Categoria atualizar(Long id, String nome) {
        Categoria categoria = buscar(id);
        String nomeLimpo = nome.trim();
        if (categoriaRepository.existsByNomeIgnoreCaseAndIdNot(nomeLimpo, id)) {
            throw new BusinessException(MSG_NOME_REPETIDO);
        }
        categoria.setNome(nomeLimpo);
        return categoria;   // entidade gerenciada: o UPDATE sai no fim da transação
    }

    /**
     * Regra auxiliar da seção 9: categoria com eventos não pode ser excluída. Sem esta checagem,
     * a chave estrangeira de Evento barraria o DELETE e a tela mostraria erro 500.
     */
    @Transactional
    public void excluir(Long id) {
        Categoria categoria = buscar(id);
        if (categoriaRepository.contarEventos(id) > 0) {
            throw new BusinessException(MSG_COM_EVENTOS);
        }
        try {
            categoriaRepository.delete(categoria);
            // flush manda o DELETE agora, para a chave estrangeira falhar aqui dentro.
            categoriaRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // Caso raro: um organizador criou um evento na categoria entre a contagem e o DELETE.
            throw new BusinessException(MSG_COM_EVENTOS);
        }
    }
}
