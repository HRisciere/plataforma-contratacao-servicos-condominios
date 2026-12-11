package br.edu.faesa.condominio.domain;

import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Autorização emitida pelo síndico ao aprovar uma solicitação (RF12, RN06). */
@Entity
@Table(name = "autorizacao_entrada")
@Getter
@Setter
@NoArgsConstructor
public class AutorizacaoEntrada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitacao", nullable = false)
    private Solicitacao solicitacao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_sindico", nullable = false)
    private Usuario sindico;

    /** Código apresentado na portaria, ex.: PF-7K3Q. */
    @Column(nullable = false, unique = true, length = 7)
    private String codigo;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim", nullable = false)
    private LocalDate dataFim;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoAutorizacao situacao;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    /** RN07: a entrada só é válida se a autorização estiver ativa e dentro do período e do horário. */
    public boolean estaValida(LocalDateTime momento) {
        LocalDate dia = momento.toLocalDate();
        LocalTime hora = momento.toLocalTime();
        return situacao == SituacaoAutorizacao.ATIVA
                && !dia.isBefore(dataInicio) && !dia.isAfter(dataFim)
                && !hora.isBefore(horaInicio) && !hora.isAfter(horaFim);
    }

    public boolean vigenteEm(LocalDate dia) {
        return !dia.isBefore(dataInicio) && !dia.isAfter(dataFim);
    }
}
