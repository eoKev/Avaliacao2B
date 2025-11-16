/*
  Foi utilizado o padrão Strategy em conjunto com uma Factory com o objetivo de permitir
  a troca dinâmica dos algoritmos de cálculo de risco durante a execução do sistema.

  O padrão Strategy permite trocar os algoritmos de risco de forma simples e flexível
  durante a execução. A Factory ajuda a criar essas estratégias sem expor suas classes
  concretas, deixando o código mais organizado e mais fácil de
  evoluir conforme novas necessidades.

  Os princípios SOLID também foram aplicados:
  SRP: cada algoritmo possui uma única responsabilidade, focado em seu próprio cálculo;
  OCP: novos algoritmos podem ser adicionados sem modificar o código existente do Engine ou do cliente;
  LSP: todas as estratégias podem substituir a interface de forma segura, mantendo o comportamento esperado;
  DIP: o Engine depende apenas da abstração (interface RiskAlgorithm), e não das classes concretas,
       reduzindo acoplamento e aumentando a flexibilidade do sistema.
*/

public class Questao1 {

    // agrupa os dados usados pelos algoritmos
    public static class RiskContext {
        private final double portfolioValue;
        private final double volatility;
        private final double confidenceLevel;
        private final int horizonDays;
        private final String stressScenarioName;

        public RiskContext(double portfolioValue,
                           double volatility,
                           double confidenceLevel,
                           int horizonDays,
                           String stressScenarioName) {
            this.portfolioValue = portfolioValue;
            this.volatility = volatility;
            this.confidenceLevel = confidenceLevel;
            this.horizonDays = horizonDays;
            this.stressScenarioName = stressScenarioName;
        }

        public double getPortfolioValue() { return portfolioValue; }
        public double getVolatility() { return volatility; }
        public double getConfidenceLevel() { return confidenceLevel; }
        public int getHorizonDays() { return horizonDays; }
        public String getStressScenarioName() { return stressScenarioName; }
    }

    public interface RiskAlgorithm {
        String calculateRisk(RiskContext context);
    }

    // Implementação do algoritmo VaR
    public static class ValueAtRiskAlgorithm implements RiskAlgorithm {
        @Override
        public String calculateRisk(RiskContext context) {
            double dummyVar = context.getPortfolioValue()
                    * context.getVolatility()
                    * Math.sqrt(context.getHorizonDays())
                    * context.getConfidenceLevel();

            return String.format(
                    "VaR dummy calculado: %.2f (Portfólio=%.2f, Vol=%.2f, Conf=%.2f, Horizonte=%d)",
                    dummyVar,
                    context.getPortfolioValue(),
                    context.getVolatility(),
                    context.getConfidenceLevel(),
                    context.getHorizonDays()
            );
        }
    }

    public static class ExpectedShortfallAlgorithm implements RiskAlgorithm {
        @Override
        public String calculateRisk(RiskContext context) {
            double dummyEs = context.getPortfolioValue()
                    * context.getVolatility()
                    * 1.5
                    * context.getConfidenceLevel();

            return String.format(
                    "Expected Shortfall dummy calculado: %.2f (Portfólio=%.2f, Vol=%.2f, Conf=%.2f)",
                    dummyEs,
                    context.getPortfolioValue(),
                    context.getVolatility(),
                    context.getConfidenceLevel()
            );
        }
    }

    public static class StressTestingAlgorithm implements RiskAlgorithm {
        @Override
        public String calculateRisk(RiskContext context) {
            double stressedValue = context.getPortfolioValue() * 0.70;

            return String.format(
                    "Stress Test dummy aplicado (%s): Valor original=%.2f, Valor em stress=%.2f",
                    context.getStressScenarioName(),
                    context.getPortfolioValue(),
                    stressedValue
            );
        }
    }

    // Enum para facilitar a escolha do algoritmo sem conhecer classes concretas
    public enum RiskAlgorithmType {
        VAR,
        EXPECTED_SHORTFALL,
        STRESS_TESTING
    }

    // cria as estratégias sem expor os detalhes ao cliente
    public static class RiskAlgorithmFactory {
        public static RiskAlgorithm create(RiskAlgorithmType type) {
            switch (type) {
                case VAR:
                    return new ValueAtRiskAlgorithm();
                case EXPECTED_SHORTFALL:
                    return new ExpectedShortfallAlgorithm();
                case STRESS_TESTING:
                    return new StressTestingAlgorithm();
                default:
                    throw new IllegalArgumentException("Tipo de algoritmo não suportado: " + type);
            }
        }
    }

    // usa a estratégia atual e permite trocar em tempo de execução
    public static class RiskEngine {
        private RiskAlgorithm algorithm;
        private RiskContext context;

        public RiskEngine(RiskAlgorithm algorithm, RiskContext context) {
            this.algorithm = algorithm;
            this.context = context;
        }

        public void setAlgorithm(RiskAlgorithm algorithm) {
            this.algorithm = algorithm;
        }

        public void setContext(RiskContext context) {
            this.context = context;
        }

        public String calculate() {
            if (algorithm == null) {
                throw new IllegalStateException("Nenhum algoritmo de risco definido.");
            }
            return algorithm.calculateRisk(context);
        }
    }

    public static void main(String[] args) {

        RiskContext context = new RiskContext(
                1_000_000.00,
                0.25,
                0.99,
                10,
                "Crise de Liquidez Global"
        );

        // Cliente usa Factory para não lidar com classes concretas
        RiskAlgorithm initialAlgorithm = RiskAlgorithmFactory.create(RiskAlgorithmType.VAR);
        RiskEngine engine = new RiskEngine(initialAlgorithm, context);

        System.out.println("Cálculo usando Value at Risk");
        System.out.println(engine.calculate());

        engine.setAlgorithm(RiskAlgorithmFactory.create(RiskAlgorithmType.EXPECTED_SHORTFALL));
        System.out.println("\nCálculo usando Expected Shortfall");
        System.out.println(engine.calculate());

        engine.setAlgorithm(RiskAlgorithmFactory.create(RiskAlgorithmType.STRESS_TESTING));
        System.out.println("\nCálculo usando Stress Testing");
        System.out.println(engine.calculate());

        RiskContext newContext = new RiskContext(
                5_000_000.00,
                0.35,
                0.975,
                5,
                "Choque de Taxa de Juros"
        );

        engine.setContext(newContext);
        System.out.println("\nCálculo usando Stress Testing com novo contexto");
        System.out.println(engine.calculate());
    }
}
