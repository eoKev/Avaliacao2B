import java.time.Duration;
import java.time.Instant;
/**
 Foi utilizado State Pattern pois cada estado encapsula suas regras de transição, evitando um "if/else gigante".
 Se surgirem novos estados, basta criar novas classes que implementem EstadoUsina.


 - SOLID:
 SRP: cada classe de estado cuida só do seu próprio comportamento e transições.
 OCP: para adicionar novos estados ou regras, não preciso alterar o controlador.
 LSP: qualquer implementação de EstadoUsina pode ser usada no ControladorUsina.
 ISP: a interface EstadoUsina é mínima (getNome, verificarTransicao).
 DIP: o ControladorUsina depende da abstração EstadoUsina, e não de estados concretos.

 */
public class Questao3 {


    public interface EstadoUsina {
        String getNome();


        EstadoUsina verificarTransicao(ParametrosOperacionais p);
    }


    public static class ParametrosOperacionais {
        public final double temperatura;
        public final double pressao;
        public final double radiacao;
        public final boolean falhaResfriamento;

        public ParametrosOperacionais(double temperatura, double pressao, double radiacao,
                                      boolean falhaResfriamento) {
            this.temperatura = temperatura;
            this.pressao = pressao;
            this.radiacao = radiacao;
            this.falhaResfriamento = falhaResfriamento;
        }
    }


    public static class Desligada implements EstadoUsina {
        @Override
        public String getNome() {
            return "DESLIGADA";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            // Sem temperatura, fica desligada
            if (p.temperatura <= 0) {
                return this;
            }

            // Se já liga com temperatura perigosamente alta
            if (p.temperatura > 400) {
                return new AlertaVermelho(Instant.now());
            }

            // Entre 300 e 400 -> já entra em alerta amarelo
            if (p.temperatura > 300) {
                return new AlertaAmarelo(Instant.now(), null);
            }

            // Caso normal: vai para operação normal
            return new OperacaoNormal();
        }
    }

    public static class OperacaoNormal implements EstadoUsina {
        @Override
        public String getNome() {
            return "OPERACAO_NORMAL";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            boolean temperaturaAlta = p.temperatura > 300;
            boolean pressaoAlta = p.pressao > 80;
            boolean radiacaoAlta = p.radiacao > 5;

            // qualquer desses parâmetros fora da faixa leva a ALERTA_AMARELO
            if (temperaturaAlta || pressaoAlta || radiacaoAlta) {
                // Em operação normal, ao ir para ALERTA_AMARELO,
                // ainda não temos tempo com temperatura > 400°C.
                return new AlertaAmarelo(Instant.now(), null);
            }

            return this;
        }
    }

    public static class AlertaAmarelo implements EstadoUsina {
        private final Instant inicioEstado;
        private final Instant inicioTempMaior400; // pode ser null

        public AlertaAmarelo(Instant inicioEstado, Instant inicioTempMaior400) {
            this.inicioEstado = inicioEstado;
            this.inicioTempMaior400 = inicioTempMaior400;
        }

        @Override
        public String getNome() {
            return "ALERTA_AMARELO";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            boolean temperaturaOk = p.temperatura <= 300;
            boolean pressaoOk = p.pressao <= 80;
            boolean radiacaoOk = p.radiacao <= 5;

            if (temperaturaOk && pressaoOk && radiacaoOk) {
                return new OperacaoNormal();
            }

            // Controle do tempo com temperatura > 400°C
            Instant agora = Instant.now();
            Instant novoInicioTempMaior400 = inicioTempMaior400;

            if (p.temperatura > 400) {
                if (novoInicioTempMaior400 == null) {
                    novoInicioTempMaior400 = agora;
                }
                long segundos = Duration.between(novoInicioTempMaior400, agora).getSeconds();
                if (segundos >= 30) {
                    return new AlertaVermelho(agora);
                }
            } else {
                // Se não está mais > 400 o contador é zerado
                novoInicioTempMaior400 = null;
            }

            // Permanece em alerta amarelo, mas atualiza o instante de início da condição >400
            return new AlertaAmarelo(inicioEstado, novoInicioTempMaior400);
        }
    }


    public static class AlertaVermelho implements EstadoUsina {
        private final Instant inicio;

        public AlertaVermelho(Instant inicio) {
            this.inicio = inicio;
        }

        @Override
        public String getNome() {
            return "ALERTA_VERMELHO";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            // ALERTA_VERMELHO → EMERGENCIA: se sistema de resfriamento falhar
            if (p.falhaResfriamento) {
                return new Emergencia(inicio);
            }


            boolean temperaturaSegura = p.temperatura < 300;
            boolean pressaoSegura = p.pressao <= 70;
            boolean radiacaoSegura = p.radiacao <= 3;

            if (temperaturaSegura && pressaoSegura && radiacaoSegura) {
                return new OperacaoNormal();
            }

            return this;
        }
    }


    public static class Emergencia implements EstadoUsina {
        private final Instant momentoInicio;

        public Emergencia(Instant momentoInicio) {
            this.momentoInicio = momentoInicio;
        }

        @Override
        public String getNome() {
            return "EMERGENCIA";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            return this;
        }
    }


    public static class EstadoManutencao implements EstadoUsina {
        private final EstadoUsina estadoOriginal;

        public EstadoManutencao(EstadoUsina estadoOriginal) {
            this.estadoOriginal = estadoOriginal;
        }

        @Override
        public String getNome() {
            return "MANUTENCAO(" + estadoOriginal.getNome() + ")";
        }

        @Override
        public EstadoUsina verificarTransicao(ParametrosOperacionais p) {
            return this;
        }

        public EstadoUsina sairManutencao() {
            return estadoOriginal;
        }
    }


    public static class ControladorUsina {

        private EstadoUsina estadoAtual = new Desligada();

        public void ativarManutencao() {
            estadoAtual = new EstadoManutencao(estadoAtual);
        }

        public void desativarManutencao() {
            if (estadoAtual instanceof EstadoManutencao) {
                EstadoManutencao m = (EstadoManutencao) estadoAtual;
                estadoAtual = m.sairManutencao();
            }
        }

        public void atualizar(ParametrosOperacionais p) {
            estadoAtual = estadoAtual.verificarTransicao(p);
        }

        public String getEstado() {
            return estadoAtual.getNome();
        }
    }


    public static void main(String[] args) throws InterruptedException {
        ControladorUsina usina = new ControladorUsina();

        System.out.println(usina.getEstado());

        usina.atualizar(new ParametrosOperacionais(310, 50, 2, false));
        System.out.println(usina.getEstado());

        usina.atualizar(new ParametrosOperacionais(410, 50, 2, false));
        System.out.println(usina.getEstado());
        System.out.println("Aguardando 30s em ALERTA_AMARELO com temperatura > 400°C...");
        Thread.sleep(30_000);

        usina.atualizar(new ParametrosOperacionais(410, 50, 2, false));
        System.out.println(usina.getEstado());
        usina.atualizar(new ParametrosOperacionais(410, 50, 2, true));
        System.out.println(usina.getEstado());
        usina.ativarManutencao();
        System.out.println(usina.getEstado());
        usina.atualizar(new ParametrosOperacionais(100, 20, 1, false));
        System.out.println(usina.getEstado());
        usina.desativarManutencao();
        System.out.println(usina.getEstado());
    }
}
