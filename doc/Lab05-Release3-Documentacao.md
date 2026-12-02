# Laboratório 3 (Release 3) — Padrões de Projeto GoF e GRASP (`Lab05S01`)

Documento de especificação arquitetural referente às **3 funcionalidades avançadas** selecionadas do enunciado do Laboratório 3 para evolução do **Sistema de Moeda Estudantil**:

1. **2.1 — Gerenciamento centralizado das configurações do sistema** (**Singleton**)
2. **2.3 — Controle do ciclo de vida dos resgates** (**State**)
3. **2.6 — Histórico e reversão de operações** (**Command**)

---

## 1. Funcionalidade 2.1 — Gerenciamento Centralizado das Configurações do Sistema

### 1.1 Problema de Projeto
Diferentes módulos do sistema (`ProfessorService`, `VantagemService`, `AdminController`) dependiam de parâmetros globais críticos — como o valor do crédito semestral por professor (1.000 moedas), o prazo de validade dos cupons gerados, o limite de moedas por envio e o percentual máximo de benefício. Manter esses valores hardcoded em constantes isoladas gera risco de inconsistência quando um módulo é atualizado e outro continua utilizando valores antigos, além de impedir a administração dinâmica em tempo de execução.

### 1.2 Padrão GoF Escolhido: **Singleton**
- **Classe**: `com.example.moeda_estudantil.pattern.singleton.ConfiguracaoSistema`
- **Justificativa técnica**: O padrão Singleton (implementado com inicialização *thread-safe* via *Bill Pugh Holder* e métodos `synchronized` de atualização) garante que exista **uma única instância compartilhada** em toda a JVM, provendo ponto de acesso global (`ConfiguracaoSistema.getInstance()`) para consulta e atualização consistente pelos módulos `ProfessorService`, `VantagemService` e `AdminController`.

### 1.3 Padrões GRASP Envolvidos e Integração Arquitetural
- **Information Expert**: `ConfiguracaoSistema` detém e valida as regras de integridade dos parâmetros globais (rejeitando valores nulos/negativos).
- **Controller**: `AdminController` (`GET /api/admin/configuracoes` e `PUT /api/admin/configuracoes`) coordena as requisições administrativas protegidas pelo cabeçalho `X-Admin-Key`.
- **Low Coupling**: Os serviços de negócio consultam apenas a interface pública do Singleton sem depender de detalhes de persistência ou do controller.

---

## 2. Funcionalidade 2.3 — Controle do Ciclo de Vida dos Resgates (Cupons)

### 2.1 Problema de Projeto
Um cupom gerado no resgate de uma vantagem passa por diferentes situações: `SOLICITADO`, `AGUARDANDO_UTILIZACAO` (ou `GERADO`), `CONFIRMADO` (ou `UTILIZADO`), `CANCELADO` e `EXPIRADO`. Controlar transições válidas e inválidas (por exemplo, impedir que um cupom já confirmado volte a solicitado ou seja cancelado, e verificar expiração automaticamente) por meio de blocos `if/else` ou `switch` espalhados nos serviços gera código frágil, difícil de estender e com alto acoplamento.

### 2.2 Padrão GoF Escolhido: **State**
- **Pacote**: `com.example.moeda_estudantil.pattern.state`
  - Interface: `CupomState` (`disponibilizar`, `confirmar`, `cancelar`, `expirar`)
  - Estados concretos: `SolicitadoState`, `AguardandoUtilizacaoState`, `ConfirmadoState`, `CanceladoState`, `ExpiradoState`
  - Fábrica de resolução: `CupomStateFactory.from(cupom)`
- **Justificativa técnica**: Cada estado concreto encapsula exatamente as transições permitidas e lança `RegraNegocioException` para transições inválidas. A adição de um novo estado ou regra de transição exige apenas uma nova classe de estado, sem alterar `EmpresaVantagemService` ou `ResgatarVantagemCommand`.

### 2.3 Padrões GRASP Envolvidos e Integração Arquitetural
- **Polymorphism**: Todas as chamadas de transição (`confirmar`, `cancelar`, `expirar`) são despachadas polimorficamente pela interface `CupomState`, eliminando condicionais extensas em `EmpresaVantagemService.conferirCupom()`.
- **High Cohesion**: Cada classe de estado tem responsabilidade única sobre o comportamento de um único estado do cupom.
- **Creator**: `CupomStateFactory` instancia o objeto de estado apropriado a partir do `StatusCupom` persistido na entidade `Cupom`.

### 2.4 Diagrama de Estados — Ciclo de Vida do Cupom

```mermaid
stateDiagram-v2
    [*] --> SOLICITADO : "Aluno solicita resgate"
    SOLICITADO --> AGUARDANDO_UTILIZACAO : "disponibilizar() / Cupom gerado"
    SOLICITADO --> CANCELADO : "cancelar() / Cancelamento antes da emissão"

    AGUARDANDO_UTILIZACAO --> UTILIZADO : "confirmar() [dentro da validade]"
    AGUARDANDO_UTILIZACAO --> EXPIRADO : "confirmar() ou expirar() [dataExpiracao < agora]"
    AGUARDANDO_UTILIZACAO --> CANCELADO : "cancelar() / Estorno do resgate"

    UTILIZADO --> [*] : "Estado final (bloqueia retorno/cancelamento)"
    CANCELADO --> [*] : "Estado final"
    EXPIRADO --> [*] : "Estado final"
```

### 2.5 Diagrama de Visão Geral — Fluxo de Resgate e Conferência

```mermaid
flowchart TD
    A["Aluno seleciona vantagem"] --> B{"Saldo >= custoMoedas?"}
    B -- "Não" --> B1["Lança RegraNegocioException (400)"]
    B -- "Sim" --> C["Debita saldo e cria Transacao (EFETIVADA)"]
    C --> D["Consulta ConfiguracaoSistema (Singleton) para prazo de validade"]
    D --> E["Gera Cupom com dataExpiracao e envia e-mails"]
    E --> F["Empresa informa código do cupom"]
    F --> G["CupomStateFactory.from(cupom).confirmar(cupom)"]
    G --> H{"Estado permite e não expirou?"}
    H -- "Expirado" --> H1["Muda para EXPIRADO e rejeita conferência"]
    H -- "Já utilizado/cancelado" --> H2["Rejeita transição com mensagem de erro"]
    H -- "Válido" --> I["Transiciona para UTILIZADO e grava dataConfirmacao"]
```

---

## 3. Funcionalidade 2.6 — Histórico e Reversão de Operações

### 3.1 Problema de Projeto
As operações financeiras (envio de moedas de professor para aluno e resgate de vantagens) precisam ser auditáveis, permitindo consultar o histórico completo, cancelar operações ainda pendentes e realizar **estorno administrativo** sem apagar a transação original do histórico financeiro. Se a lógica de reversão ficar acoplada diretamente aos controllers ou espalhada em métodos procedurais, perde-se rastreabilidade e uniformidade entre diferentes tipos de operação.

### 3.2 Padrão GoF Escolhido: **Command**
- **Pacote**: `com.example.moeda_estudantil.pattern.command`
  - Interface: `OperacaoCommand` (`executar()`, `estornar(motivo)`, `cancelar(motivo)`)
  - Comandos concretos: `EnviarMoedasCommand`, `ResgatarVantagemCommand`
  - Invoker / Serviço: `OperacaoHistoricoService`
- **Justificativa técnica**: Encapsular cada operação de negócio como um objeto `Command` permite que o `OperacaoHistoricoService` execute, cancele ou estorne transações de forma uniforme e desacoplada de quem solicitou. No estorno, a transação original é marcada como `ESTORNADA` e uma **nova transação compensatória** (`TipoTransacao.ESTORNO`, referenciando `transacaoOrigemId`) é gravada no banco, preservando integralmente a trilha de auditoria.

### 3.3 Padrões GRASP Envolvidos e Integração Arquitetural
- **Pure Fabrication**: `OperacaoHistoricoService` e as classes `Command` atuam como fabricação pura para coordenar transações, saldos e estornos sem sobrecarregar as entidades de domínio (`Aluno`, `Professor`, `Transacao`).
- **Controller**: `AdminController` expõe `GET /api/admin/operacoes`, `POST /api/admin/operacoes/{id}/cancelar` e `POST /api/admin/operacoes/{id}/estorno`.
- **Low Coupling / Indirection**: `ResgatarVantagemCommand` delega o cancelamento do cupom vinculado para `CupomStateFactory` (integrando os padrões Command e State).

### 3.4 Diagrama de Estados — Ciclo de Vida da Operação (`Transacao`)

```mermaid
stateDiagram-v2
    [*] --> PENDENTE : "Operação registrada aguardando efetivação"
    [*] --> EFETIVADA : "Operação executada imediatamente"
    PENDENTE --> EFETIVADA : "executar()"
    PENDENTE --> CANCELADA : "cancelar() / Cancelamento antes da efetivação"
    EFETIVADA --> ESTORNADA : "estornar() / Gera nova Transacao ESTORNO com transacaoOrigemId"
    CANCELADA --> [*]
    ESTORNADA --> [*]
```

### 3.5 Diagrama de Visão Geral — Fluxo de Histórico e Estorno Administrativo

```mermaid
flowchart TD
    A["Administrador acessa Painel (/admin) com X-Admin-Key"] --> B["GET /api/admin/operacoes"]
    B --> C["OperacaoHistoricoService lista transações ordenadas"]
    C --> D["Admin solicita Estorno de transação #ID"]
    D --> E{"Tipo de Transacao?"}
    E -- "BONIFICACAO / ENVIO" --> F["Instancia EnviarMoedasCommand"]
    E -- "RESGATE_VANTAGEM" --> G["Instancia ResgatarVantagemCommand"]
    E -- "CREDITO_SEMESTRAL / ESTORNO" --> H["Rejeita: tipo não estornável"]
    F --> I{"Aluno possui saldo suficiente?"}
    I -- "Não" --> I1["Lança RegraNegocioException"]
    I -- "Sim" --> J["Debita aluno, devolve saldo ao professor"]
    G --> K["Cancela Cupom via State e devolve moedas ao aluno"]
    J --> L["Marca original como ESTORNADA + cria Transacao ESTORNO (transacaoOrigemId)"]
    K --> L
```
