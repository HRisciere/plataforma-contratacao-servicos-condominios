package br.edu.faesa.condominio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.Locale;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Horários do regimento interno em que serviços são permitidos (RF06, RN06). */
@Entity
@Table(name = "horario_permitido")
@Getter
@Setter
@NoArgsConstructor
public class HorarioPermitido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_condominio", nullable = false)
    private Condominio condominio;

    /** 1 = segunda-feira ... 7 = domingo. */
    @Column(name = "dia_semana", nullable = false)
    private int diaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    public HorarioPermitido(Condominio condominio, int diaSemana, LocalTime horaInicio, LocalTime horaFim) {
        this.condominio = condominio;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFim = horaFim;
    }

    public String getNomeDia() {
        String nome = DayOfWeek.of(diaSemana).getDisplayName(TextStyle.FULL, Locale.of("pt", "BR"));
        return Character.toUpperCase(nome.charAt(0)) + nome.substring(1);
    }
}
