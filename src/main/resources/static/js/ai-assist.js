(function () {
  function csrfOf(form) {
    const input = form ? form.querySelector('input[name="_csrf"]') : null;
    return input ? input.value : '';
  }

  function collectContext(form, skipName) {
    const context = {};
    form.querySelectorAll('input[name], textarea[name]').forEach(function (el) {
      if (el.type === 'hidden' || el.classList.contains('ai-hint')) return;
      if (skipName && el.name === skipName) return;
      if (el.name === 'apiKey') return;
      context[el.name] = el.value;
    });
    return context;
  }

  async function postJson(url, payload, form) {
    const headers = {'Content-Type': 'application/json'};
    const token = csrfOf(form);
    if (token) headers['X-CSRF-TOKEN'] = token;
    const response = await fetch(url, {
      method: 'POST',
      headers: headers,
      body: JSON.stringify(payload)
    });
    let data = {};
    try {
      data = await response.json();
    } catch (e) {
      data = {ok: false, error: '服务器返回异常'};
    }
    if (!response.ok || data.ok === false) {
      throw new Error(data.error || '请求失败');
    }
    return data;
  }

  document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('.ai-assist').forEach(function (box) {
      const form = box.closest('form');
      const field = box.dataset.field;
      const target = form ? form.querySelector('[name="' + field + '"]') : null;
      const button = box.querySelector('.ai-btn');
      const hint = box.querySelector('.ai-hint');
      const status = box.querySelector('.ai-status');
      if (!form || !field || !target || !button) return;

      function show() {
        document.querySelectorAll('.ai-assist.show').forEach(function (other) {
          if (other !== box) other.classList.remove('show');
        });
        box.classList.add('show');
      }
      function hide() {
        box.classList.remove('show');
      }
      function hideUnlessInside() {
        window.setTimeout(function () {
          if (!box.contains(document.activeElement) && document.activeElement !== target) {
            hide();
          }
        }, 160);
      }

      target.addEventListener('focus', show);
      target.addEventListener('blur', hideUnlessInside);
      box.addEventListener('focusin', show);
      box.addEventListener('focusout', hideUnlessInside);
      box.addEventListener('mousedown', function (e) {
        if (document.activeElement !== target && !box.contains(document.activeElement)) {
          hideUnlessInside();
        }
      });
      if (document.activeElement === target) show();

      button.addEventListener('click', async function () {
        const original = button.textContent;
        button.disabled = true;
        button.textContent = '生成中...';
        status.className = 'ai-status muted';
        status.textContent = '正在根据上下文生成，请稍候';
        try {
          const data = await postJson('/api/ai/assist', {
            field: field,
            hint: hint ? hint.value : '',
            context: collectContext(form, field),
            projectId: form.dataset.projectId || null,
            specId: form.dataset.specId || null
          }, form);
          target.value = data.content || '';
          status.textContent = '已生成，请检查后保存';
          status.className = 'ai-status ok';
        } catch (e) {
          status.textContent = e.message || 'AI调用失败';
          status.className = 'ai-status error';
        } finally {
          button.disabled = false;
          button.textContent = original;
        }
      });
    });

    const testBtn = document.getElementById('testConnectionBtn');
    const settingsForm = document.getElementById('aiSettingsForm');
    if (testBtn && settingsForm) {
      const result = document.getElementById('testResult');
      testBtn.addEventListener('click', async function () {
        const original = testBtn.textContent;
        testBtn.disabled = true;
        testBtn.textContent = '测试中...';
        result.className = 'ai-status muted';
        result.textContent = '正在测试连通性，请稍候';
        try {
          const data = await postJson('/api/ai/test-connection', {
            baseUrl: settingsForm.querySelector('[name="baseUrl"]').value,
            model: settingsForm.querySelector('[name="model"]').value,
            apiKey: settingsForm.querySelector('[name="apiKey"]').value
          }, settingsForm);
          result.textContent = data.message || '连接成功';
          result.className = 'ai-status ok';
        } catch (e) {
          result.textContent = e.message || '连接失败';
          result.className = 'ai-status error';
        } finally {
          testBtn.disabled = false;
          testBtn.textContent = original;
        }
      });
    }
  });
})();
