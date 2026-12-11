package br.edu.faesa.condominio.domain;

/** Grupo das enumerações do domínio (ver dicionário de dados, Anexo C do artigo). */
public final class Enums {
    private Enums() {
    }

    public enum Perfil {
        MORADOR("Morador"), SINDICO("Síndico"), PRESTADOR("Prestador"), PORTARIA("Portaria"), ADMIN("Administrador");

        private final String rotulo;

        Perfil(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    public enum SituacaoCadastro {
        PENDENTE("Pendente"), ATIVO("Ativo"), RECUSADO("Recusado"), INATIVO("Inativo");

        private final String rotulo;

        SituacaoCadastro(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    /** Situações da solicitação de serviço e a classe CSS do selo exibido nas telas. */
    public enum StatusSolicitacao {
        PENDENTE("Pendente", "st-pendente"),
        APROVADA("Aprovada", "st-aprovada"),
        RECUSADA("Recusada", "st-recusada"),
        RECUSADA_PRESTADOR("Recusada pelo prestador", "st-recusada"),
        ACEITA("Aceita", "st-aceita"),
        EM_EXECUCAO("Em execução", "st-execucao"),
        CONCLUIDA("Concluída", "st-concluida"),
        FINALIZADA("Finalizada", "st-finalizada"),
        CANCELADA("Cancelada", "st-cancelada");

        private final String rotulo;
        private final String css;

        StatusSolicitacao(String rotulo, String css) {
            this.rotulo = rotulo;
            this.css = css;
        }

        public String getRotulo() {
            return rotulo;
        }

        public String getCss() {
            return css;
        }

        public boolean emAndamento() {
            return this == PENDENTE || this == APROVADA || this == ACEITA || this == EM_EXECUCAO
                    || this == CONCLUIDA || this == RECUSADA_PRESTADOR;
        }
    }

    public enum Periodo {
        MANHA("Manhã"), TARDE("Tarde");

        private final String rotulo;

        Periodo(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    public enum SituacaoAutorizacao {
        AGUARDANDO_ACEITE("Aguardando aceite"), ATIVA("Ativa"), ENCERRADA("Encerrada"), CANCELADA("Cancelada");

        private final String rotulo;

        SituacaoAutorizacao(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    public enum TipoRegistro {
        ENTRADA("Entrada"), SAIDA("Saída"), NEGADO("Negado");

        private final String rotulo;

        TipoRegistro(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    public enum FormaPagamento {
        PIX("PIX"), DINHEIRO("Dinheiro"), CARTAO("Cartão"), TRANSFERENCIA("Transferência");

        private final String rotulo;

        FormaPagamento(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }
}
