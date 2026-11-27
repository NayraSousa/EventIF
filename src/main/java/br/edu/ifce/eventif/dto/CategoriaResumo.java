package br.edu.ifce.eventif.dto;

/**
 * Linha da tabela de categorias (tela 10): a categoria e quantos eventos ela tem.
 * Montado direto na consulta (CategoriaRepository.listarComTotalDeEventos), sem carregar os eventos.
 */
public record CategoriaResumo(Long id, String nome, Long totalEventos) {
}
