package br.edu.faesa.condominio.domain;

import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * Entrada, saída ou tentativa negada (RF16, RF17, RN07). A tabela aceita apenas inclusões:
 * {@code @Immutable} impede que o Hibernate altere um registro já gravado (RN08, RNF04).
 */
@Entity
@Immutable
@Table(name = "registro_acesso")
@Getter
@NoArgsConstructor
public class RegistroAcesso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_autorizacao", nullable = false)
    private AutorizacaoEntrada autorizacao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_porteiro", nullable = false)
    private Usuario porteiro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoRegistro tipo;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Column(length = 255)
    private String observacao;

    public RegistroAcesso(AutorizacaoEntrada autorizacao, Usuario porteiro, TipoRegistro tipo,
                          LocalDateTime dataHora, String observacao) {
        this.autorizacao = autorizacao;
        this.porteiro = porteiro;
        this.tipo = tipo;
        this.dataHora = dataHora;
        this.observacao = observacao;
    }
}
