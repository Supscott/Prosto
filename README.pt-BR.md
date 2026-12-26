<div align="center">

[English](README.md) · [Русский](README.ru.md) · [Español](README.es.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · **Português (Brasil)** · [Türkçe](README.tr.md)

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, um navegador para Android: suas abas sempre à vista. Com uma mão, rápido e privado." width="100%"></picture>

# Prosto

**Um navegador para Android gratuito e de código aberto que mantém suas abas à vista, com interface Material 3.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="Baixar prosto.apk" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Obtenha no Obtainium" width="31%"></picture></a>
  <a href="https://prostobrowser.com/pt-br/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Participe do teste fechado no Google Play" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com/pt-br"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Site: prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Apoie no Ko-fi" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Relatar um problema" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Capturas de tela](#capturas-de-tela) · [Recursos](#recursos) · [Instalação](#instalação) · [Privacidade](#privacidade) · [Limitações conhecidas](#limitações-conhecidas) · [Compilar](#compilar-a-partir-do-código) · [Contribuir](#contribuir)

<sub>Se o Prosto for útil para você, uma ⭐ ajuda outras pessoas a encontrá-lo.</sub>

</div>

**O Prosto é para quem mantém muitas abas abertas.** A barra inferior (o dock) mostra todas, então você troca com um toque ou um deslize, com uma mão. Anúncios e rastreadores são bloqueados por um motor de verdade com listas de filtros padrão, e o app não envia telemetria. Não há recursos de IA.

❄️ **O tema de Ano-Novo fica ligado até 10 de janeiro.** Cai neve na página inicial e atrás do dock, um pisca-pisca fica pendurado sob a aba ativa e as outras abas viram enfeites. Toque no floco de neve na página inicial para desligá-lo ou ligá-lo de novo.

---

## Resumo

|                                          |                                                                               |
| :--------------------------------------- | :---------------------------------------------------------------------------- |
| **Plataforma**                           | Android 8.0+ (API 26), celulares                                              |
| **Motor**                                | Android System WebView                                                        |
| **Interface**                            | Jetpack Compose, Material 3, temas claro e escuro, cor por espaço de trabalho ou do papel de parede |
| **Bloqueio de anúncios e rastreadores**  | [adblock-rust](https://github.com/brave/adblock-rust) com as listas EasyList, EasyPrivacy, uBlock Origin e AdGuard, além de filtros para 30 idiomas |
| **Telemetria**                           | Nenhuma                                                                       |
| **IA**                                   | Nenhuma                                                                       |
| **Idiomas**                              | Inglês, russo, espanhol, alemão, francês, português (Brasil), turco           |
| **Preço e licença**                      | Gratuito, GPL-3.0                                                             |

---

## Capturas de tela

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Página inicial no tema claro: estatísticas de proteção, favoritos e o dock de abas" width="240" /><br/><sub>Tema claro</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Página inicial no tema escuro: estatísticas de proteção, favoritos e o dock de abas" width="240" /><br/><sub>Tema escuro</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Configurações: blocos de atalhos rápidos e a lista de categorias" width="240" /><br/><sub>Configurações</sub>
    </td>
  </tr>
</table>

---

## Recursos

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Suas abas sempre no dock</h4>
      Toque em uma aba para trocar e deslize o dock para cima para abrir o menu. Reordene arrastando, com física de mola, ou arraste uma aba para fora do dock para fechá-la, com opção de desfazer. O dock some quando você rola para baixo e volta com um leve gesto para cima.
    </td>
    <td valign="top" width="33%">
      <h4>Espaços de trabalho separam seus contextos</h4>
      Cada espaço tem suas abas, favoritos e histórico, com cookies e logins isolados. Escolha uma cor por espaço ou use as cores do papel de parede (Material You, Android 12+), e toda a interface acompanha. Puxe o dock para cima e solte para escolher um em um carrossel, como nos apps recentes do Android.
    </td>
    <td valign="top" width="33%">
      <h4>Pastas abrem no próprio lugar</h4>
      Agrupe abas em pastas no dock e na grade de abas. Na grade, a pasta abre ali mesmo, sem caixa de diálogo. Quando há três ou mais abas do mesmo site, o Prosto sugere agrupá-las.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Trocar, reordenar e fechar abas no dock" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Puxar o dock para cima e soltar para escolher um espaço no carrossel" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Abrir e fechar uma pasta na grade de abas" width="240" /></a>
    </td>
  </tr>
</table>

### Mais

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Seu dock onde está o polegar: os quatro layouts, com o endereço na aba, no topo, com o dock no topo e com o endereço embaixo" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Miniplayer no menu da aba: toque e segure uma aba com som para tocar, pausar e trocar de faixa" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Seus próprios scripts: adicione um script de usuário nas Configurações, digitado ou de um arquivo, e escolha onde ele roda" width="100%"></picture>
</p>

### E também

- **Página inicial:** um campo de pesquisa abaixo dos favoritos e até oito sites visitados com frequência. Cada espaço de trabalho pode ter até 10 papéis de parede, que as novas abas usam em sequência. Um download concluído e uma atualização do app aparecem ali como cartões. No máximo uma vez por dia, um cartão pode apontar um recurso que você ainda não usou; as dicas podem ser desativadas no próprio cartão ou nas Configurações.
- **Menu da aba:** toque e segure uma aba para fechá-la ou recarregá-la pela linha de cima, copiar ou compartilhar o link, procurar texto na página, adicioná-la aos favoritos ou à tela inicial do celular, congelá-la em segundo plano, mudar as configurações do site, colocá-la em uma pasta, movê-la para outro espaço ou silenciá-la. Quando uma aba toca som, aparece um botão ao lado do “+” no dock: ele abre um miniplayer com reproduzir, pausar, troca de faixa e barra de progresso.
- **Câmera, microfone e localização:** o Prosto pergunta antes de um site usá-los. Permita uma vez, sempre ou bloqueie, e revogue o acesso nas Configurações.
- **Histórico:** abra pelo menu do dock, por dia ou por site. Cada espaço guarda o seu.
- **Erros de certificado:** uma página com certificado inválido não é aberta. O Prosto explica por que ele foi recusado e quem o emitiu, oferece voltar e pode recarregar em outra rede ou levar você à configuração de DNS privado do Android.
- **Falhas:** se o processo de uma página travar, o navegador continua de pé. Se travar repetidas vezes, uma tela substitui o recarregamento sem fim.
- **Passkeys:** faça login com chaves de acesso pelo gerenciador do celular. Alguns pedem antes que você confie no navegador (o Bitwarden pede). O Gerenciador de senhas do Google ainda não aceita o Prosto.
- **Abas anônimas:** toque e segure o “+” e escolha uma aba anônima. Ela roda em um perfil separado, guarda cookies e dados à parte, não salva histórico, bloqueia capturas de tela e é apagada ao fechar. Um dock violeta e uma máscara mostram que você está nela.
- **Começo do zero:** ao voltar depois de 30 minutos fora, uma nova aba espera por você, com um aviso que leva de volta à última.
- **Carregamento instantâneo:** um motor pré-aquecido e a pré-conexão abrem as páginas na hora. O histórico da aba é restaurado, o cache de voltar/avançar torna o Voltar imediato e o quadro anterior fica na tela até a nova página ser desenhada, sem clarão branco.
- **Pesquisa:** deslize entre buscadores na barra de endereço ou troque enquanto digita com um prefixo (`g <busca>`, `d <busca>`, `k <busca>`). O preenchimento automático vem do seu histórico, com atalho para a aba que já tem a página aberta. Se você ativar, o buscador também traz sugestões. Você pode adicionar buscadores com seus próprios modelos de URL.
- **Bloqueio de anúncios e rastreadores:** as solicitações são filtradas pelo [adblock-rust](https://github.com/brave/adblock-rust), o motor do Brave, compilado dentro do app. Ele usa EasyList, EasyPrivacy, os filtros do uBlock Origin e as listas móvel e de rastreamento do AdGuard, atualizadas em segundo plano. Filtros para sites em outros 30 idiomas, como RU AdList e EasyList Germany, são baixados conforme o idioma do celular ou escolhidos nas Configurações. Você pode adicionar sua própria lista de filtros pelo endereço.
- **Filtragem cosmética e scriptlets:** os espaços de anúncio são ocultados sem pulos no layout, e os scriptlets do uBlock Origin rodam nos sites que precisam deles.
- **Pop-ups, avisos de cookies e exceções:** pop-ups e popunders são bloqueados, com “Permitir neste site” a um toque. Avisos de cookies são fechados recusando os de rastreamento (dá para desligar). Cada espaço tem sua lista de sites liberados, e a página inicial mostra ao vivo o que foi bloqueado.
- **Os sites continuam funcionando:** o bloqueio e os scripts injetados nunca mexem em logins nem nas verificações de segurança do Cloudflare.
- **Vídeo:** abra vídeos do YouTube no player limpo, sem distrações nem anúncios. Áudio e vídeo continuam com a tela desligada; a reprodução em segundo plano pode ser desligada nas Configurações. O vídeo em tela cheia continua em picture-in-picture quando você sai do app e vira para o modo paisagem sozinho.
- **Abrir no app:** links que têm um app (Telegram, Instagram e outros) oferecem abri-lo. Dá para desligar a oferta por site.
- **Atalhos e links de apps:** um atalho da tela inicial, ou um link de um app que pede uma aba interna, abre sem o dock.
- **Downloads:** um download iniciado por uma página espera sua confirmação. Pausar, retomar e cancelar. Transferências interrompidas continuam com HTTP `Range`. Pesquise e ordene a lista e escolha a pasta de destino. O Prosto pergunta antes de baixar um arquivo que você já tem, e um download que falha avisa dentro do app.
- **Layouts do dock:** escolha se o dock fica embaixo ou no topo, com a barra de endereço nele ou só uma fileira de círculos. Chaves nas Configurações mostram ou escondem o botão de pesquisa, o de fechar e o endereço. Você também pode adicionar um botão para a visão geral das abas e ligar as prévias: cartões das páginas sobre as abas enquanto o menu do dock está aberto.
- **Chaves por aba e por espaço:** ligue ou desligue o JavaScript e o User-Agent de computador para uma aba ou para um espaço inteiro.
- **Design Material 3:** tema claro, escuro ou do sistema, e a interface assume a cor do espaço atual. No Android 12 ou mais novo, pode ser a cor do papel de parede (Material You); uma instalação nova já começa assim.
- **Scripts de usuário:** adicione seus scripts em Configurações → Avançado, digitados ou de um arquivo `.js` ou `.txt`. Eles exigem um Android System WebView recente. Eles não são executados em sites de login nem em páginas que mostram um campo de senha ou de cartão.
- **Dados de sites e tamanho do texto:** limpe cookies, dados e cache de um espaço nas Configurações e ajuste o tamanho do texto das páginas com um controle deslizante.
- **Exportar e importar:** salve espaços, pastas, abas, favoritos, histórico, configurações e scripts em um único arquivo em Configurações → Avançado e traga tudo de volta depois de reinstalar ou em outro celular. Sem conta e sem servidor. O arquivo não é criptografado e não inclui abas anônimas nem logins.
- **Configurações e tour:** as configurações são agrupadas em categorias com telas próprias, além de blocos de atalho para o que você mais usa. A categoria Dicas tem uma chave para cada dica e uma geral. Um tour curto em formato de stories mostra os gestos; inicie pelo cartão na página inicial ou em Configurações → Sobre o Prosto.

---

## Instalação

| Origem          | Link                                                                                  | Observações                                                                                                                             |
| --------------- | ------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| Versão no GitHub | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk) | Android 8.0+ (API 26+). Todas as versões e somas de verificação estão na [página de versões](https://github.com/Supscott/Prosto/releases). |
| Obtainium       | [Adicionar ao Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Instala o Prosto e as atualizações a partir das versões do GitHub.                                                                      |
| Google Play     | Teste fechado, [participe abaixo](#participe-do-teste-fechado)                        | Ainda não é público.                                                                                                                    |
| Código-fonte    | [Compilar a partir do código](#compilar-a-partir-do-código)                           | Não precisa de Rust.                                                                                                                    |

### Participe do teste fechado

O Prosto está em teste fechado no Google Play, e o Google exige 12 testadores por 14 dias antes de ele poder ser público. Qualquer pessoa com Android 8.0+ pode entrar por conta própria:

1. Entre no [grupo prostotesters](https://groups.google.com/g/prostotesters).
2. Toque em **Seja testador** na [página de adesão](https://play.google.com/apps/testing/com.jestk.browser).
3. Instale o Prosto pelo Google Play e continue no teste por 14 dias.

Use a mesma conta Google nos três passos: a que está conectada ao Play no seu celular.

Os mesmos passos em uma página para compartilhar: [prostobrowser.com/pt-br/testers](https://prostobrowser.com/pt-br/testers).

---

## Privacidade

O Prosto não tem análise de uso, telemetria nem recursos de IA: as páginas que você lê não são enviadas a nenhum serviço de IA. Suas abas, histórico, favoritos e configurações ficam no seu celular. Estas são as solicitações de rede que o Prosto faz além de carregar as páginas que você abre:

| O quê            | Para onde                                                                                                                                                 | Quando                                                                                                                                                                                                                                            |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Listas de filtros | Para quem as publica: `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org`; para alguns idiomas também `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr`; e o endereço de qualquer lista que você adicionar | Cerca de uma vez por dia em rede sem limite de dados, em qualquer rede para listas não verificadas há 4 dias, ou quando você pede a atualização. As listas também vêm dentro do APK. |
| Ícones de sites  | O próprio site (`/apple-touch-icon.png` e depois `/favicon.ico`)                                                                                          | Quando uma página não fornece o ícone, por exemplo num favorito que você não abre há um tempo. A solicitação não leva cookies. O Google não é contatado: os ícones dos buscadores padrão vêm no app, e um site sem ícone recebe uma letra. Endereços locais (`localhost`, `192.168.x.x` e semelhantes) são ignorados. |
| Sugestões de pesquisa | O buscador escolhido (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Só se você ativar: o que você digita na página de pesquisa é enviado enquanto digita. Nunca a partir de abas anônimas nem para endereços, sem cookies. Buscadores adicionados por você não recebem nada. |

Também vale saber:

- O Prosto pede a lista de apps instalados apenas para achar um que abra um link (“Abrir no app”).
- Páginas HTTP sem criptografia são permitidas. O Prosto avisa quando a conexão não é criptografada.
- Abas anônimas não salvam histórico e são apagadas ao fechar. Os sites visitados ainda veem sua conexão, como em qualquer navegador.

---

## Limitações conhecidas

- **O motor é o Android WebView, não um Chromium próprio.** A compatibilidade e a velocidade das páginas seguem a versão do WebView do seu celular. Mantenha o Android System WebView atualizado.
- **Sem extensões.** O bloqueio de anúncios é integrado, com as listas padrão, e você pode adicionar seus próprios scripts. Complementos estão [planejados](#planos).
- **Sem sincronização.** Abas, favoritos e configurações ficam em um só celular. A sincronização entre aparelhos está [planejada](#planos).
- **Somente Android 8.0 (API 26) ou mais novo.** Não há versão para iOS nem para computador.
- **No Google Play, por enquanto é um teste fechado.** [Participe](#participe-do-teste-fechado) ou instale o APK pelo GitHub. O app não procura atualizações sozinho: use o Obtainium ou baixe o novo APK nas versões do GitHub.
- **O APK suporta três ABIs:** `arm64-v8a`, `armeabi-v7a` e `x86_64`. Aparelhos e emuladores `x86` de 32 bits não são suportados.
- **O bloqueio não é perfeito.** Um filtro pode quebrar um site ou deixar passar um anúncio. Use “Permitir neste site” quando uma página não funcionar.
- **O Prosto está na versão 0.x.** As coisas ainda mudam entre versões.

---

## Compilar a partir do código

Você precisa de:

- **JDK:** JDK 23, a versão fixada para o daemon do Gradle (o código mira Java 17)
- **Android SDK:** Compile SDK 36, Min SDK 26
- **Gradle:** o wrapper está incluído
- **Rust:** não é necessário. A biblioteca nativa de bloqueio já vem compilada para `arm64-v8a`, `armeabi-v7a` e `x86_64`; veja [`native/adblock-jni/README.md`](native/adblock-jni/README.md) para recompilar.

```bash
# APK de depuração
./gradlew assembleDebug

# APK de release otimizado (com minificação R8)
./gradlew assembleRelease

# Testes unitários e do Robolectric
./gradlew :app:testDebugUnitTest

# Verificar invariantes de arquitetura (domínio puro, discrição dos scripts, tamanho dos arquivos)
python3 tools/check_invariants.py
```

### Tecnologias

O Prosto segue os princípios de Clean Architecture com Jetpack Compose.

| Camada               | Escolha                                                                                                                                   |
| -------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| Interface            | Jetpack Compose com Material 3 (BOM `2025.12.00`)                                                                                         |
| Motor                | Android WebView (AndroidX WebKit) com um pool de WebViews pré-aquecido, perfis separados por espaço e para o modo anônimo e rolagem aninhada |
| Bloqueio de conteúdo | [adblock-rust](https://crates.io/crates/adblock) `0.13.9` por uma ponte JNI (`native/adblock-jni`)                                        |
| Banco de dados       | AndroidX Room 2.6                                                                                                                         |
| Rede                 | OkHttp 4.12 e Coil 2.7                                                                                                                    |
| Concorrência         | Kotlin Coroutines e `StateFlow`                                                                                                           |
| Domínio              | A camada `domain/` é Kotlin puro, sem dependências do framework Android                                                                   |

---

## Planos

- [ ] **Agrupamento inteligente de abas** _(feito em parte)_: o Prosto já sugere uma pasta para abas do mesmo site; o próximo passo é agrupar por assunto automaticamente.
- [ ] **Sincronização entre aparelhos:** sincronização segura na nuvem de abas, favoritos e configurações.
- [ ] **Plugins e mods:** complementos da comunidade sobre os scripts de usuário.

---

## Contribuir

Relatos de bugs, ideias e pull requests são bem-vindos. Não tem conta no GitHub? [Envie uma mensagem pelo site](https://prostobrowser.com/pt-br/feedback). Veja as [issues](https://github.com/Supscott/Prosto/issues) existentes ou abra uma nova. O [CONTRIBUTING.md](CONTRIBUTING.md) explica o ambiente de desenvolvimento, os testes, o estilo dos commits e como relatar um bug. Para um problema de segurança, siga o [SECURITY.md](SECURITY.md) em vez de abrir uma issue pública.

---

## Licença

O Prosto Browser é licenciado sob a [GNU General Public License v3.0 (GPL-3.0)](LICENSE).

A biblioteca nativa de bloqueio (`native/adblock-jni`) vincula estaticamente o [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software), licenciado sob a [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt). Seu código-fonte exato é a versão `adblock 0.13.9` do crates.io. As listas de filtros incluídas e suas licenças estão em [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md).
