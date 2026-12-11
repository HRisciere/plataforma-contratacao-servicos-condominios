package br.edu.faesa.condominio.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "condominio")
@Getter
@Setter
@NoArgsConstructor
public class Condominio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 14, unique = true)
    private String cnpj;

    @Column(length = 200)
    private String endereco;

    /** RN06: duração máxima de uma autorização de entrada. */
    @Column(name = "prazo_max_autorizacao_dias", nullable = false)
    private int prazoMaxAutorizacaoDias = 30;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sindico")
    private Usuario sindico;

    @OneToMany(mappedBy = "condominio", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("diaSemana, horaInicio")
    private List<HorarioPermitido> horarios = new ArrayList<>();

    public Condominio(String nome) {
        this.nome = nome;
    }

    /** RN06: verifica se o regimento permite serviços na data e no intervalo informados. */
    public boolean permiteHorario(LocalDate data, LocalTime inicio, LocalTime fim) {
        int dia = data.getDayOfWeek().getValue();
        return horarios.stream().anyMatch(h -> h.getDiaSemana() == dia
                && !inicio.isBefore(h.getHoraInicio()) && !fim.isAfter(h.getHoraFim()) && inicio.isBefore(fim));
    }

    public boolean permiteDia(LocalDate data) {
        int dia = data.getDayOfWeek().getValue();
        return horarios.stream().anyMatch(h -> h.getDiaSemana() == dia);
    }
}
