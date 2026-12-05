(() => {
  'use strict';
  const byId = id => document.getElementById(id);
  const steps = Array.from(document.querySelectorAll('[data-step]'));
  const labels = ['Verificando dispositivo', 'Preparando terminal', 'Instalando componentes', 'Validando ambiente'];
  window.renderSetup = state => {
    if (!state || typeof state !== 'object') return;
    const stage = Math.max(0, Math.min(3, Number(state.stage) || 0));
    const progress = Math.max(0, Math.min(100, Number(state.progress) || 0));
    const error = typeof state.error === 'string' ? state.error : '';
    const ready = state.ready === true && progress === 100 && !error;
    steps.forEach((step, index) => {
      const status = ready || index < stage ? 'done' : index === stage ? (error ? 'failed' : 'active') : '';
      step.className = status;
      step.querySelector('.status').textContent = status === 'done' ? 'Concluído' : status === 'active' ? 'Em curso' : status === 'failed' ? 'Falhou' : '';
      if (index === stage && !ready) step.setAttribute('aria-current', 'step');
      else step.removeAttribute('aria-current');
    });
    byId('abi').textContent = state.abi || 'Verificando';
    byId('operation').textContent = ready ? 'Ambiente preparado' : labels[stage];
    byId('detail').textContent = state.detail || '';
    byId('percent').textContent = `${Math.floor(progress)}%`;
    byId('fill').style.width = `${progress}%`;
    document.querySelector('[role="progressbar"]').setAttribute('aria-valuenow', String(progress));
    byId('counter').textContent = ready ? 'Configuração concluída' : `Etapa ${stage + 1} de 4`;
    byId('metric').textContent = state.metric || '';
    byId('failure').hidden = !error;
    byId('error').textContent = error;
  };
  window.renderSetup({stage:0, progress:0, detail:'Preparando a configuração'});
})();
