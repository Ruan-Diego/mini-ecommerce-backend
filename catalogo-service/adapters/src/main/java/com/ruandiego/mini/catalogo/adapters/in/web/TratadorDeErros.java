package com.ruandiego.mini.catalogo.adapters.in.web;

import com.ruandiego.mini.catalogo.application.ConflitoException;
import com.ruandiego.mini.catalogo.application.NaoEncontradoException;
import com.ruandiego.mini.catalogo.domain.RegraDeNegocioException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Traduz as exceções do domínio e da application para HTTP, no formato RFC 7807 (application/problem+json).
 *
 * Essa tradução é papel do adapter: o domínio só diz "regra violada" ou "não existe", sem saber que
 * existe HTTP. Herdar de ResponseEntityExceptionHandler faz os erros do próprio Spring (JSON mal formado,
 * campo obrigatório faltando, tipo errado num parâmetro) saírem no mesmo formato.
 *
 * Extensões do problem+json: `campo` é o nome do campo do formulário a que o erro pertence (ausente quando não é de um
 * campo só); no corpo inválido, `erros` traz todos, porque a pessoa pode ter deixado vários em branco.
 */
@RestControllerAdvice
class TratadorDeErros extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RegraDeNegocioException.class)
    ProblemDetail regraDeNegocio(RegraDeNegocioException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Regra de negócio violada", e.getMessage(), e.campo());
    }

    @ExceptionHandler(NaoEncontradoException.class)
    ProblemDetail naoEncontrado(NaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Não encontrado", e.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException e) {
        return problema(HttpStatus.CONFLICT, "Conflito", e.getMessage(), e.campo());
    }

    @ExceptionHandler(RequisicaoInvalidaException.class)
    ProblemDetail requisicaoInvalida(RequisicaoInvalidaException e) {
        return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), e.campo());
    }

    /** Bean Validation do corpo. `imagens[0].url` vira `imagens`: a tela não tem um campo por imagem. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders cabecalhos,
                                                                  HttpStatusCode status, WebRequest requisicao) {
        List<Map<String, String>> erros = e.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField)) // a ordem da Bean Validation não é estável
                .map(erro -> Map.of("campo", erro.getField().split("[.\\[]")[0],
                        "mensagem", String.valueOf(erro.getDefaultMessage())))
                .toList();
        if (erros.isEmpty()) {
            return super.handleMethodArgumentNotValid(e, cabecalhos, status, requisicao);
        }
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Requisição inválida", erros.get(0).get("mensagem"),
                erros.get(0).get("campo"));
        problema.setProperty("erros", erros);
        return handleExceptionInternal(e, problema, cabecalhos, status, requisicao);
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        return problema(status, titulo, detalhe, null);
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe, String campo) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        if (campo != null) {
            problema.setProperty("campo", campo);
        }
        return problema;
    }
}
