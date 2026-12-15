# ADR-0006: Disponibilidade no catálogo por evento

- Status: aceito
- Data: 2026-12-15
- Vale para: catalogo-service, estoque-service e a Listagem do mfe-catalogo

## Contexto

A Listagem tem o filtro "Só disponíveis". A busca (texto, categoria, preço, ordem, página) é do catálogo, mas o saldo é do estoque-service, que tem o próprio schema (ADR-0003). Filtrar no navegador depois de paginar quebra a contagem: uma página de 24 poderia mostrar 3 produtos. Perguntar ao estoque dentro da busca obrigaria a trazer todos os ids antes de paginar e derrubaria a vitrine junto com o estoque.

## Decisão

1. O estoque-service publica `estoque.disponibilidade-alterada` (`produtoId`, `emEstoque`, `ocorridoEm`) só quando o produto esgota ou volta a ter saldo. Quem decide é o agregado `ItemEstoque`.
2. O catálogo guarda a última resposta em `disponibilidade_produto`, pelo port `Disponibilidades`, fora do agregado `Produto`. A busca filtra com `EXISTS` nessa tabela.
3. O aviso mais novo vence, pelo `ocorridoEm`: mensagem repetida ou atrasada não muda nada. Produto sem aviso conta como indisponível.
4. O selo do card ("Últimas unidades", "Esgotado") não usa essa cópia: o MFE lê o saldo atual em lote (`GET /estoque?ids=`).

## Consequências

- A busca continua numa consulta só e funciona com o estoque fora do ar.
- A cópia é eventual: por alguns instantes depois da última venda, o produto ainda aparece no filtro. Não há risco de vender a mais, porque a reserva confere o saldo com trava.
- Se a fila do catálogo não existir quando o estoque publicar (primeira subida, com o estoque antes do catálogo), o RabbitMQ descarta o aviso. Nesse caso, um ajuste que zere e devolva o saldo publica de novo.
