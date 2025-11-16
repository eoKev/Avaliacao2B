/*
  Foi utilizado o padrão Chain of Responsibility para permitir encadear validadores
  independentes, tornando o fluxo flexível e fácil de evoluir conforme novas regras
  forem adicionadas ao sistema.

  O fluxo interno do processo é organizado pelo Template Method, que define a
  sequência padronizada de execução, mantendo cada classe focada apenas na sua lógica.

  O mecanismo de circuit breaker evita desperdício de processamento interrompendo
  a cadeia após três falhas consecutivas. Se algum validador modificar o estado,
  como no caso do banco de dados, um rollback automático é executado caso etapas
  posteriores falhem.

  Os princípios SOLID foram seguidos:
  SRP: cada validador possui sua responsabilidade isolada;
  OCP: novos validadores podem ser adicionados sem alterar os existentes;
  LSP: qualquer validador substitui a abstração sem alterar o comportamento esperado;
  DIP: o fluxo depende apenas da abstração Validador, não das implementações concretas.
*/

import java.util.concurrent.*;

public class Questao4 {

    // Documento NF-e simplificado para efeitos de validação
    public static class Documento {
        public boolean schemaOk;
        public boolean certificadoOk;
        public boolean regrasFiscaisOk;
        public boolean bdInserido;
        public boolean sefazOk;
    }

    // Contexto compartilhado que acompanha toda a cadeia
    public static class Contexto {
        public int falhas = 0;
        public boolean rollbackPendentes = false;
        public Validador validadorRollback;
        public boolean podeExecutarRegrasFiscais = false;
        public boolean podeExecutarSEFAZ = false;
    }

    // Classe base comum a todos os validadores
    public static abstract class Validador {
        private Validador proximo;
        private final int timeoutSegundos;

        public Validador(int timeoutSegundos) {
            this.timeoutSegundos = timeoutSegundos;
        }

        // Encadeia o próximo validador
        public Validador encadear(Validador v) {
            this.proximo = v;
            return v;
        }

        // Fluxo padrão da validação
        public final boolean validar(Documento doc, Contexto ctx) {

            if (ctx.falhas >= 3) return false; // circuit breaker ativo

            if (!deveExecutar(ctx))            // validação condicional
                return proximo == null || proximo.validar(doc, ctx);

            boolean ok = executarComTimeout(doc); // execução com timeout

            if (!ok) {
                ctx.falhas++;

                if (ctx.rollbackPendentes && ctx.validadorRollback != null) {
                    ctx.validadorRollback.realizarRollback(doc); // rollback automático
                }

                ctx.rollbackPendentes = false;
                ctx.validadorRollback = null;
                return false;
            }

            if (!aposSucesso(doc, ctx)) return true; // lógica pós-sucesso

            return proximo == null || proximo.validar(doc, ctx); // chama o próximo
        }

        // Executor com timeout para evitar travamentos
        private boolean executarComTimeout(Documento doc) {
            ExecutorService ex = Executors.newSingleThreadExecutor();
            Future<Boolean> f = ex.submit(() -> executar(doc));
            try {
                return f.get(timeoutSegundos, TimeUnit.SECONDS);
            } catch (Exception e) {
                return false;
            } finally {
                ex.shutdownNow();
            }
        }

        protected abstract boolean executar(Documento doc);
        protected boolean deveExecutar(Contexto ctx) { return true; }
        protected boolean aposSucesso(Documento doc, Contexto ctx) { return true; }
        protected void realizarRollback(Documento doc) {}
    }

    public static class ValidadorSchema extends Validador {
        public ValidadorSchema() { super(3); }

        @Override protected boolean executar(Documento doc) {
            doc.schemaOk = true;
            return true;
        }
        @Override protected boolean aposSucesso(Documento doc, Contexto ctx) {
            ctx.podeExecutarRegrasFiscais = true; // libera regras fiscais
            return true;
        }
    }

    public static class ValidadorCertificado extends Validador {
        public ValidadorCertificado() { super(3); }

        @Override protected boolean executar(Documento doc) {
            doc.certificadoOk = true;
            return true;
        }
        @Override protected boolean aposSucesso(Documento doc, Contexto ctx) {
            ctx.podeExecutarSEFAZ = true;
            return true;
        }
    }

    // Regras fiscais
    public static class ValidadorRegrasFiscais extends Validador {
        public ValidadorRegrasFiscais() { super(5); }

        @Override protected boolean deveExecutar(Contexto ctx) {
            return ctx.podeExecutarRegrasFiscais;
        }

        @Override protected boolean executar(Documento doc) {
            if (!doc.schemaOk || !doc.certificadoOk) return false;
            doc.regrasFiscaisOk = true;
            return true;
        }
    }

    public static class ValidadorBancoDados extends Validador {
        public ValidadorBancoDados() { super(4); }

        @Override protected boolean executar(Documento doc) {
            doc.bdInserido = true; // simula inserção no banco
            return true;
        }

        @Override protected boolean aposSucesso(Documento doc, Contexto ctx) {
            ctx.rollbackPendentes = true;
            ctx.validadorRollback = this;
            return true;
        }

        @Override protected void realizarRollback(Documento doc) {
            doc.bdInserido = false; // desfaz inserção
        }
    }

    // Simulação de consulta online ao serviço SEFAZ
    public static class ValidadorSEFAZ extends Validador {
        public ValidadorSEFAZ() { super(6); }

        @Override protected boolean deveExecutar(Contexto ctx) {
            return ctx.podeExecutarSEFAZ;
        }

        @Override protected boolean executar(Documento doc) {
            if (!doc.schemaOk || !doc.certificadoOk || !doc.regrasFiscaisOk) return false;
            doc.sefazOk = true;
            return true;
        }

        @Override protected boolean aposSucesso(Documento doc, Contexto ctx) {
            ctx.rollbackPendentes = false; // sem necessidade de rollback após SEFAZ
            ctx.validadorRollback = null;
            return true;
        }
    }

    public static void main(String[] args) {
        Documento doc = new Documento();
        Contexto ctx = new Contexto();

        Validador v1 = new ValidadorSchema();
        Validador v2 = new ValidadorCertificado();
        Validador v3 = new ValidadorRegrasFiscais();
        Validador v4 = new ValidadorBancoDados();
        Validador v5 = new ValidadorSEFAZ();

        v1.encadear(v2).encadear(v3).encadear(v4).encadear(v5);

        boolean resultado = v1.validar(doc, ctx);

        System.out.println("VALIDAÇÃO: " + (resultado ? "OK" : "FALHOU"));
        System.out.println("Falhas: " + ctx.falhas);
        System.out.println("Schema: " + doc.schemaOk);
        System.out.println("Certificado: " + doc.certificadoOk);
        System.out.println("Regras fiscais: " + doc.regrasFiscaisOk);
        System.out.println("BD inserido: " + doc.bdInserido);
        System.out.println("SEFAZ: " + doc.sefazOk);
    }
}
