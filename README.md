# Não durma no ponto — APK Nativo via Capacitor + GitHub Actions

Este projeto empacota o HTML/CSS/JS (`v1.0.1`, OpenStreetMap escuro) diretamente dentro de um **APK Android real** usando **Capacitor** compilado nos servidores gratuitos do **GitHub Actions** — sem instalar Android Studio nem Node.js no seu PC.

## Como gerar o APK
1. Crie um repositório novo no GitHub (pode ser privado ou público).
2. Suba **todos os arquivos e pastas** deste `.zip` para a raiz do repositório (incluindo a pasta oculta `.github/`!).
   - Dica: se o upload pelo navegador do GitHub não subir a pasta `.github/`, use o GitHub Desktop, Git CLI, ou crie manualmente o arquivo `.github/workflows/build-apk.yml` clicando em *Add file → Create new file* e colando o conteúdo dele.
3. No GitHub, abra a aba **Actions**.
4. Clique no workflow **Build Android APK** (ele roda automaticamente no push para `main`, ou você pode clicar em **Run workflow**).
5. Aguarde cerca de 2 a 4 minutos até ficar verde.
6. Clique na execução concluída, role até **Artifacts** e baixe **`nao-durma-no-ponto-apk`** (um `.zip` com o `app-debug.apk` dentro).
7. Extraia e instale o `app-debug.apk` no seu celular.

## Permissões já incluídas automaticamente no `AndroidManifest.xml`
- `INTERNET` (carregar os tiles do OpenStreetMap e Leaflet)
- `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` (GPS nativo)
- `VIBRATE`, `WAKE_LOCK` e `POST_NOTIFICATIONS` (alarme e tela ligada)

## Como atualizar no futuro
Substitua os arquivos dentro de `www/` (ex.: `www/index.html`) e faça commit na branch `main`. O GitHub Actions gera automaticamente um novo APK com o seu ícone.
