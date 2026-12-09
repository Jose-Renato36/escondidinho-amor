(function () {
    var CHAVE = 'diarios-tema';
    var raiz = document.documentElement;

    function guardado() {
        try { return localStorage.getItem(CHAVE); } catch (e) { return null; }
    }
    if (guardado()) {
        raiz.setAttribute('data-theme', guardado());
    }

    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('[data-envia]').forEach(function (campo) {
            campo.addEventListener('change', function () {
                campo.form.submit();
            });
        });
        document.querySelectorAll('[data-tema]').forEach(function (botao) {
            botao.addEventListener('click', function () {
                var escuroDoSistema = window.matchMedia('(prefers-color-scheme: dark)').matches;
                var atual = raiz.getAttribute('data-theme') || (escuroDoSistema ? 'dark' : 'light');
                var novo = atual === 'dark' ? 'light' : 'dark';
                raiz.setAttribute('data-theme', novo);
                try { localStorage.setItem(CHAVE, novo); } catch (e) {  }
            });
        });
        var escolhido = document.querySelector('.lista tr.escolhido');
        var lista = document.querySelector('.lista');
        if (escolhido && lista && lista.scrollHeight > lista.clientHeight) {
            lista.scrollTop = Math.max(0, escolhido.offsetTop - lista.clientHeight / 3);
        }
    });
}());
