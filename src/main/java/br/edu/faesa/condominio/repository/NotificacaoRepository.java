package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Notificacao;
import br.edu.faesa.condominio.domain.Usuario;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long> {
    List<Notificacao> findByUsuarioOrderByCriadaEmDescIdDesc(Usuario usuario, Limit limite);

    long countByUsuarioAndLidaFalse(Usuario usuario);

    @Modifying
    @Query("update Notificacao n set n.lida = true where n.usuario = ?1 and n.lida = false")
    int marcarTodasComoLidas(Usuario usuario);
}