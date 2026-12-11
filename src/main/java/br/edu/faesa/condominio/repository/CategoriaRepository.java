package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Categoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    List<Categoria> findByAtivaTrueOrderByNome();

    List<Categoria> findAllByOrderByNome();

    boolean existsByNomeIgnoreCase(String nome);
}