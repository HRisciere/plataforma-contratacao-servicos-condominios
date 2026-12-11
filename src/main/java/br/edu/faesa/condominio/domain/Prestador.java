package br.edu.faesa.condominio.domain;

import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Dados exclusivos do perfil prestador, em relação 1:1 com usuario. */
@Entity
@Table(name = "prestador")
@Getter
@Setter
@NoArgsConstructor
public class Prestador {

    /** RN03: abaixo deste número de avaliações o prestador é considerado "novo". */
    public static final int MINIMO_AVALIACOES = 3;
    /** RN03: avaliação média mínima para ser contratado. */
    public static final BigDecimal MEDIA_MINIMA = new BigDecimal("4.0");

    @Id
    @Column(name = "id_usuario")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;

    /** CPF ou CNPJ; exibido mascarado na portaria (RNF05). */
    @Column(nullable = false, length = 14)
    private String documento;

    @Column(name = "nome_fantasia", length = 80)
    private String nomeFantasia;

    @Column(length = 500)
    private String descricao;

    @Column(name = "media_avaliacao", precision = 2, scale = 1)
    private BigDecimal mediaAvaliacao;

    @Column(name = "total_avaliacoes", nullable = false)
    private int totalAvaliacoes;

    @Column(nullable = false)
    private boolean bloqueado;

    @Column(name = "motivo_bloqueio", length = 255)
    private String motivoBloqueio;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "prestador_categoria",
            joinColumns = @JoinColumn(name = "id_prestador"),
            inverseJoinColumns = @JoinColumn(name = "id_categoria"))
    @OrderBy("nome")
    private Set<Categoria> categorias = new LinkedHashSet<>();

    public boolean isNovo() {
        return totalAvaliacoes < MINIMO_AVALIACOES;
    }

    /**
     * RN02 e RN03: só pode ser contratado o prestador com cadastro aprovado, não bloqueado e com
     * média igual ou superior a 4,0; prestadores com menos de três avaliações são considerados aptos.
     */
    public boolean estaApto() {
        if (usuario.getSituacao() != SituacaoCadastro.ATIVO || bloqueado) {
            return false;
        }
        return isNovo() || (mediaAvaliacao != null && mediaAvaliacao.compareTo(MEDIA_MINIMA) >= 0);
    }

    public boolean atende(Categoria categoria) {
        return categorias.stream().anyMatch(c -> c.getId().equals(categoria.getId()));
    }

    /** RN12: recalcula a média a cada nova avaliação. */
    public void registrarAvaliacao(int nota) {
        BigDecimal soma = mediaAvaliacao == null ? BigDecimal.ZERO
                : mediaAvaliacao.multiply(BigDecimal.valueOf(totalAvaliacoes));
        totalAvaliacoes++;
        mediaAvaliacao = soma.add(BigDecimal.valueOf(nota))
                .divide(BigDecimal.valueOf(totalAvaliacoes), 1, RoundingMode.HALF_UP);
    }

    public String getNomeExibicao() {
        return nomeFantasia != null && !nomeFantasia.isBlank() ? nomeFantasia : usuario.getNome();
    }

    public String getNomesCategorias() {
        return categorias.stream().map(Categoria::getNome).collect(Collectors.joining(", "));
    }

    /** RNF05: documento mascarado para a portaria, ex.: ***.456.789-**. */
    public String getDocumentoMascarado() {
        String d = documento == null ? "" : documento.replaceAll("\\D", "");
        if (d.length() == 11) {
            return "***." + d.substring(3, 6) + "." + d.substring(6, 9) + "-**";
        }
        if (d.length() == 14) {
            return "**.***." + d.substring(5, 8) + "/" + d.substring(8, 12) + "-**";
        }
        return "***";
    }

    public String getMediaFormatada() {
        return mediaAvaliacao == null ? "-" : mediaAvaliacao.toPlainString().replace('.', ',');
    }
}
