package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<Usuario> findByCondominioAndPerfilAndSituacao(Condominio condominio, Perfil perfil, SituacaoCadastro situacao);

    List<Usuario> findByCondominioAndSituacaoOrderByCriadoEm(Condominio condominio, SituacaoCadastro situacao);

    long countByCondominioAndSituacao(Condominio condominio, SituacaoCadastro situacao);

    List<Usuario> findAllByOrderByPerfilAscNomeAsc();

    List<Usuario> findByUnidadeAndSituacao(Unidade unidade, SituacaoCadastro situacao);
}