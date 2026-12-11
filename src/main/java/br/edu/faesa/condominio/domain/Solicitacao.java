package br.edu.faesa.condominio.domain;

import br.edu.faesa.condominio.domain.Enums.Periodo;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Pedido de serviço feito pelo morador (RF08). As transições de situação ficam em SolicitacaoService. */
@Entity
@Table(name = "solicitacao")
@Getter
@Setter
@NoArgsConstructor
public class Solicitacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_morador", nullable = false)
    private Usuario morador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_unidade", nullable = false)
    private Unidade unidade;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_prestador", nullable = false)
    private Prestador prestador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_categoria", nullable = false)
    private Categoria categoria;

    @Column(nullable = false, length = 500)
    private String descricao;

    @Column(name = "data_desejada", nullable = false)
    private LocalDate dataDesejada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Periodo periodo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusSolicitacao status;

    @Column(name = "justificativa_recusa", length = 255)
    private String justificativaRecusa;

    @Column(name = "descricao_execucao", length = 500)
    private String descricaoExecucao;

    @Column(name = "valor_cobrado", precision = 10, scale = 2)
    private BigDecimal valorCobrado;

    @Column(name = "garantia_dias")
    private Integer garantiaDias;

    @Column(name = "foto_comprovante", length = 255)
    private String fotoComprovante;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    @Column(name = "concluida_em")
    private LocalDateTime concluidaEm;

    /** RN14: data até a qual o serviço está coberto pela garantia informada na conclusão. */
    public LocalDate getGarantiaAte() {
        if (concluidaEm == null || garantiaDias == null || garantiaDias <= 0) {
            return null;
        }
        return concluidaEm.toLocalDate().plusDays(garantiaDias);
    }

    public boolean emGarantia(LocalDate hoje) {
        LocalDate ate = getGarantiaAte();
        return ate != null && !ate.isBefore(hoje);
    }
}
