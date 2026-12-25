(function () {
  document.addEventListener('submit', function (event) {
    var form = event.target.closest('form[data-confirm]');
    if (!form) return;
    if (!window.confirm(form.getAttribute('data-confirm'))) {
      event.preventDefault();
    }
  });

  document.addEventListener('click', function (event) {
    var button = event.target.closest('[data-copy-target]');
    if (!button) return;
    var el = document.getElementById(button.getAttribute('data-copy-target'));
    if (!el) return;
    var text = ('value' in el ? el.value : el.textContent) || '';
    var original = button.textContent;
    function done() {
      button.textContent = '已复制';
      window.setTimeout(function () { button.textContent = original; }, 1500);
    }
    if (navigator.clipboard && window.isSecureContext) {
      navigator.clipboard.writeText(text).then(done).catch(function () {
        window.alert('复制失败，请手动选择文本复制');
      });
    } else {
      var area = document.createElement('textarea');
      area.value = text;
      area.style.position = 'fixed';
      area.style.opacity = '0';
      document.body.appendChild(area);
      area.select();
      try { document.execCommand('copy'); done(); }
      catch (e) { window.alert('复制失败，请手动选择文本复制'); }
      document.body.removeChild(area);
    }
  });
})();
