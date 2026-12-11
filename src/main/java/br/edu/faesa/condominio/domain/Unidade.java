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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "unidade", uniqueConstraints = @UniqueConstraint(columnNames = {"id_bloco", "numero"}))
@Getter
@Setter
@NoArgsConstructor
public class Unidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_bloco", nullable = false)
    private Bloco bloco;

    @Column(nullable = false, length = 10)
    private String numero;

    public Unidade(Bloco bloco, String numero) {
        this.bloco = bloco;
        this.numero = numero;
    }

    /** Ex.: "A-101". */
    public String getRotulo() {
        return bloco.getNome() + "-" + numero;
    }

    /** Ex.: "Bloco A, apto 101". */
    public String getDescricao() {
        return "Bloco " + bloco.getNome() + ", apto " + numero;
    }
}
