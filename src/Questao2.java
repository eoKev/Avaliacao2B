/*
  Foi utilizado o padrão Adapter para integrar a interface moderna ProcessadorTransacoes
  com o sistema legado SistemaBancarioLegado.

  Campos obrigatórios do legado que não existem na interface moderna:
  - canal (preenchido com valor default "E_COMMERCE")
  - timestamp (gerado automaticamente com new Date())
  - origemSistema (preenchido com "SISTEMA_MODERNO")

  SOLID:
  - SRP: cada classe tem uma responsabilidade clara
  - OCP: podemos adicionar novos adapters sem alterar o cliente que usa ProcessadorTransacoes.
  - LSP: o adapter substitui ProcessadorTransacoes sem quebrar o cliente.
  - ISP: a interface moderna expõe apenas autorizar
  - DIP: o cliente depende da abstração ProcessadorTransacoes, e não diretamente do SistemaBancarioLegado.
*/

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class Questao2 {

    // Interface moderna usada pelo sistema novo
    public interface ProcessadorTransacoes {
        ResultadoTransacao autorizar(String cartao, double valor, String moeda);
    }

    // Modelo de resposta moderno
    public static class ResultadoTransacao {
        private final boolean autorizada;
        private final String codigoAutorizacao;
        private final String mensagem;

        public ResultadoTransacao(boolean autorizada, String codigoAutorizacao, String mensagem) {
            this.autorizada = autorizada;
            this.codigoAutorizacao = codigoAutorizacao;
            this.mensagem = mensagem;
        }

        public boolean isAutorizada() {
            return autorizada;
        }

        public String getCodigoAutorizacao() {
            return codigoAutorizacao;
        }

        public String getMensagem() {
            return mensagem;
        }

        @Override
        public String toString() {
            return String.format(
                    "ResultadoTransacao{autorizada=%s, codigo='%s', mensagem='%s'}",
                    autorizada, codigoAutorizacao, mensagem
            );
        }
    }

    // Sistema bancário legado com interface complexa
    public static class SistemaBancarioLegado {


        public Map<String, Object> processarTransacao(HashMap<String, Object> parametros) {
            Map<String, Object> resposta = new HashMap<>();

            if (!parametros.containsKey("numeroCartao") ||
                    !parametros.containsKey("valor") ||
                    !parametros.containsKey("moeda") ||
                    !parametros.containsKey("canal") ||
                    !parametros.containsKey("timestamp")) {

                resposta.put("status", "ERRO");
                resposta.put("codigoAutorizacao", null);
                resposta.put("mensagem", "Parâmetros obrigatórios ausentes no legado.");
                return resposta;
            }

            String numeroCartao = (String) parametros.get("numeroCartao");
            double valor = (Double) parametros.get("valor");
            String moeda = (String) parametros.get("moeda");

            if (valor <= 1000.0) {
                resposta.put("status", "APROVADA");
                resposta.put("codigoAutorizacao", "AUT-" + System.currentTimeMillis());
                resposta.put("mensagem", "Transação aprovada para o cartão " + numeroCartao +
                        " no valor de " + valor + " " + moeda + ".");
            } else {
                resposta.put("status", "NEGADA");
                resposta.put("codigoAutorizacao", null);
                resposta.put("mensagem", "Transação negada. Valor acima do limite permitido.");
            }

            return resposta;
        }
    }

    // converte entre a interface moderna e o sistema legado
    public static class ProcessadorTransacoesAdapter implements ProcessadorTransacoes {

        private final SistemaBancarioLegado sistemaLegado;

        public ProcessadorTransacoesAdapter(SistemaBancarioLegado sistemaLegado) {
            this.sistemaLegado = sistemaLegado;
        }

        @Override
        public ResultadoTransacao autorizar(String cartao, double valor, String moeda) {

            HashMap<String, Object> parametros = new HashMap<>();
            parametros.put("numeroCartao", cartao);
            parametros.put("valor", valor);
            parametros.put("moeda", moeda);

            // campos obrigatórios do legado não existentes na interface moderna
            parametros.put("canal", "E_COMMERCE");
            parametros.put("timestamp", new Date());
            parametros.put("origemSistema", "SISTEMA_MODERNO");


            Map<String, Object> respostaLegado = sistemaLegado.processarTransacao(parametros);

            String status = (String) respostaLegado.get("status");
            String codigo = (String) respostaLegado.get("codigoAutorizacao");
            String mensagem = (String) respostaLegado.get("mensagem");

            boolean autorizada = "APROVADA".equalsIgnoreCase(status);

            return new ResultadoTransacao(autorizada, codigo, mensagem);
        }
    }


    public static void main(String[] args) {
        SistemaBancarioLegado sistemaLegado = new SistemaBancarioLegado();

        ProcessadorTransacoes processador =
                new ProcessadorTransacoesAdapter(sistemaLegado);

        System.out.println("=== Transação 1: valor baixo (aprovada) ===");
        ResultadoTransacao r1 = processador.autorizar("4111111111111111", 500.0, "BRL");
        System.out.println(r1);

        System.out.println("\n=== Transação 2: valor alto (negada) ===");
        ResultadoTransacao r2 = processador.autorizar("5555444433332222", 5000.0, "USD");
        System.out.println(r2);
    }
}
