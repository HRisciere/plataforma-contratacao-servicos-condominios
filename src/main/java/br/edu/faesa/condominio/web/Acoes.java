package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.service.RegraNegocioException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Executa uma ação e mostra o resultado na próxima tela (mensagem de sucesso ou da regra violada). */
final class Acoes {

    private Acoes() {
    }

    static String executar(RedirectAttributes ra, String destino, String sucesso, Runnable acao) {
        try {
            acao.run();
            if (sucesso != null) {
                ra.addFlashAttribute("sucesso", sucesso);
            }
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:" + destino;
    }
}
