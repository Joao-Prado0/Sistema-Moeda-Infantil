import { useState } from 'react';
import { Link } from 'react-router-dom';
import { History, KeyRound, RotateCcw, Save, Settings, ShieldCheck } from 'lucide-react';
import { adminApi } from '../../services/api';
import { useToast } from '../../contexts/ToastContext';
import { formatarMoedas } from '../../utils/formatters';

export default function AdminDashboardPage() {
  const toast = useToast();
  const [adminKey, setAdminKey] = useState('admin-secret-key');
  const [autenticado, setAutenticado] = useState(false);
  const [carregando, setCarregando] = useState(false);

  const [config, setConfig] = useState({
    creditoSemestralProfessor: 1000,
    prazoValidadeCupomDias: 30,
    limiteMoedasPorEnvio: 1000,
    percentualMaximoBeneficio: 100,
  });

  const [operacoes, setOperacoes] = useState([]);
  const [motivoEstorno, setMotivoEstorno] = useState('');

  async function carregarPainel(chave = adminKey) {
    setCarregando(true);
    try {
      const [cfg, ops] = await Promise.all([
        adminApi.obterConfiguracoes(chave),
        adminApi.listarOperacoes(chave),
      ]);
      setConfig(cfg);
      setOperacoes(ops || []);
      setAutenticado(true);
    } catch (err) {
      toast.erro(err.message || 'Falha ao autenticar no painel administrativo.');
      setAutenticado(false);
    } finally {
      setCarregando(false);
    }
  }

  async function handleSalvarConfig(e) {
    e.preventDefault();
    setCarregando(true);
    try {
      const atualizada = await adminApi.atualizarConfiguracoes(adminKey, {
        creditoSemestralProfessor: Number(config.creditoSemestralProfessor),
        prazoValidadeCupomDias: Number(config.prazoValidadeCupomDias),
        limiteMoedasPorEnvio: Number(config.limiteMoedasPorEnvio),
        percentualMaximoBeneficio: Number(config.percentualMaximoBeneficio),
      });
      setConfig(atualizada);
      toast.sucesso('Configurações globais atualizadas com sucesso (Singleton)!');
    } catch (err) {
      toast.erro(err.message);
    } finally {
      setCarregando(false);
    }
  }

  async function handleEstornar(id) {
    const motivo = motivoEstorno.trim() || 'Estorno administrativo';
    if (!window.confirm(`Confirmar estorno compensatório da operação #${id}?`)) return;

    setCarregando(true);
    try {
      await adminApi.estornarOperacao(adminKey, id, motivo);
      toast.sucesso(`Estorno compensatório da operação #${id} realizado!`);
      setMotivoEstorno('');
      await carregarPainel();
    } catch (err) {
      toast.erro(err.message);
    } finally {
      setCarregando(false);
    }
  }

  return (
    <div className="app-shell" style={{ maxWidth: '1100px', margin: '0 auto', padding: '28px 20px' }}>
      <header style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '24px' }}>
        <div>
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '10px', margin: 0 }}>
            <ShieldCheck size={26} /> Painel Administrativo
          </h1>
          <p className="muted" style={{ marginTop: '4px' }}>
            Configurações centralizadas (Singleton) e histórico/estorno de operações (Command).
          </p>
        </div>
        <Link to="/login" className="btn btn-secondary btn-sm">
          Voltar ao Login
        </Link>
      </header>

      <article className="card" style={{ marginBottom: '20px' }}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            carregarPainel(adminKey);
          }}
          style={{ display: 'flex', gap: '12px', alignItems: 'flex-end', flexWrap: 'wrap' }}
        >
          <div style={{ flex: '1 1 260px' }}>
            <label htmlFor="adminKey" style={{ display: 'block', fontWeight: 600, marginBottom: '6px' }}>
              <KeyRound size={14} /> Chave Administrativa (X-Admin-Key)
            </label>
            <input
              id="adminKey"
              type="password"
              className="input"
              value={adminKey}
              onChange={(e) => setAdminKey(e.target.value)}
              placeholder="admin-secret-key"
              required
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={carregando}>
            {autenticado ? 'Recarregar Painel' : 'Acessar Painel'}
          </button>
        </form>
      </article>

      {autenticado && (
        <>
          <article className="card" style={{ marginBottom: '24px' }}>
            <h2 className="card-title" style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '16px' }}>
              <Settings size={18} /> Configurações Globais do Sistema (Singleton)
            </h2>
            <form onSubmit={handleSalvarConfig} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '16px' }}>
              <div>
                <label className="muted" style={{ display: 'block', marginBottom: '4px' }}>Crédito Semestral (moedas)</label>
                <input
                  type="number"
                  className="input"
                  value={config.creditoSemestralProfessor}
                  onChange={(e) => setConfig({ ...config, creditoSemestralProfessor: e.target.value })}
                  min="1"
                  required
                />
              </div>
              <div>
                <label className="muted" style={{ display: 'block', marginBottom: '4px' }}>Validade do Cupom (dias)</label>
                <input
                  type="number"
                  className="input"
                  value={config.prazoValidadeCupomDias}
                  onChange={(e) => setConfig({ ...config, prazoValidadeCupomDias: e.target.value })}
                  min="1"
                  required
                />
              </div>
              <div>
                <label className="muted" style={{ display: 'block', marginBottom: '4px' }}>Limite por Envio (moedas)</label>
                <input
                  type="number"
                  className="input"
                  value={config.limiteMoedasPorEnvio}
                  onChange={(e) => setConfig({ ...config, limiteMoedasPorEnvio: e.target.value })}
                  min="1"
                  required
                />
              </div>
              <div>
                <label className="muted" style={{ display: 'block', marginBottom: '4px' }}>Limite Benefício (%)</label>
                <input
                  type="number"
                  className="input"
                  value={config.percentualMaximoBeneficio}
                  onChange={(e) => setConfig({ ...config, percentualMaximoBeneficio: e.target.value })}
                  min="1"
                  max="100"
                  required
                />
              </div>
              <div style={{ gridColumn: '1 / -1', display: 'flex', justifyContent: 'flex-end' }}>
                <button type="submit" className="btn btn-primary" disabled={carregando}>
                  <Save size={16} /> Salvar Configurações
                </button>
              </div>
            </form>
          </article>

          <article className="card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '16px' }}>
              <h2 className="card-title" style={{ display: 'flex', alignItems: 'center', gap: '8px', margin: 0 }}>
                <History size={18} /> Histórico e Reversão de Operações (Command)
              </h2>
              <input
                type="text"
                className="input"
                style={{ maxWidth: '300px' }}
                placeholder="Motivo para próximo estorno (opcional)"
                value={motivoEstorno}
                onChange={(e) => setMotivoEstorno(e.target.value)}
              />
            </div>

            <div className="data-table-container">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Tipo</th>
                    <th>Status</th>
                    <th>Valor</th>
                    <th>Participantes</th>
                    <th>Motivo</th>
                    <th>Ação</th>
                  </tr>
                </thead>
                <tbody>
                  {operacoes.length === 0 ? (
                    <tr>
                      <td colSpan="7" style={{ textAlign: 'center', padding: '24px' }}>
                        Nenhuma operação registrada.
                      </td>
                    </tr>
                  ) : (
                    operacoes.map((op) => {
                      const podeEstornar =
                        op.status === 'EFETIVADA' &&
                        (op.tipo === 'BONIFICACAO' || op.tipo === 'ENVIO' || op.tipo === 'RESGATE_VANTAGEM');
                      return (
                        <tr key={op.id}>
                          <td>#{op.id}</td>
                          <td>{op.tipo}</td>
                          <td>
                            <span className={`table-badge ${op.status === 'ESTORNADA' ? 'badge-cancelado' : 'badge-gerado'}`}>
                              {op.status}
                            </span>
                          </td>
                          <td>{formatarMoedas(op.quantidadeMoedas)}</td>
                          <td>
                            {[op.professorNome, op.alunoNome].filter(Boolean).join(' → ') || '—'}
                          </td>
                          <td>
                            {op.motivo}
                            {op.transacaoOrigemId && (
                              <small style={{ display: 'block', color: 'var(--text-muted)' }}>
                                Origem: #{op.transacaoOrigemId}
                              </small>
                            )}
                          </td>
                          <td>
                            {podeEstornar ? (
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                onClick={() => handleEstornar(op.id)}
                                disabled={carregando}
                              >
                                <RotateCcw size={14} /> Estornar
                              </button>
                            ) : (
                              <span className="muted">—</span>
                            )}
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </article>
        </>
      )}
    </div>
  );
}
