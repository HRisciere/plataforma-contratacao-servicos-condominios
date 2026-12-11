package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.service.RegraNegocioException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Exibe uma tela simples quando uma regra impede abrir uma página (ex.: solicitação de outro morador). */
@ControllerAdvice
public class TratamentoErros {

    @ExceptionHandler(RegraNegocioException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String regra(RegraNegocioException e, Model model) {
        model.addAttribute("mensagem", e.getMessage());
        return "erro";
    }
}
