package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Prestador;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PrestadorRepository extends JpaRepository<Prestador, Long> {
    @Query("select p from Prestador p join fetch p.usuario u where u.condominio = ?1 order by p.nomeFantasia")
    List<Prestador> listarDoCondominio(Condominio condominio);
}