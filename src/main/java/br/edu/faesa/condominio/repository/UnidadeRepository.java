package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Unidade;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {
    @Query("select u from Unidade u join fetch u.bloco b where b.condominio = ?1 order by b.nome, u.numero")
    List<Unidade> listarDoCondominio(Condominio condominio);

    List<Unidade> findByBlocoOrderByNumero(Bloco bloco);

    Optional<Unidade> findByBlocoAndNumero(Bloco bloco, String numero);

    long countByBlocoCondominio(Condominio condominio);
}