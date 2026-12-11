package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Condominio;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlocoRepository extends JpaRepository<Bloco, Long> {
    List<Bloco> findByCondominioOrderByNome(Condominio condominio);

    boolean existsByCondominioAndNomeIgnoreCase(Condominio condominio, String nome);
}