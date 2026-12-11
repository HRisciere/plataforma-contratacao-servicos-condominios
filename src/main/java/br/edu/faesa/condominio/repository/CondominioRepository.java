package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Condominio;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CondominioRepository extends JpaRepository<Condominio, Long> {
}