# Diretrizes Permanentes do Jogo — CombatRoad

Este arquivo define as regras obrigatórias para **todas** as próximas atualizações, correções e expansões deste projeto.

## 1. Código Completo e Anti-Preguiça
- Nunca resuma código, não omita trechos e não deixe funções incompletas (`// TODO`, `// FIXME` ou stubs vazios).
- Todo recurso implementado deve ser entregue funcional de ponta a ponta.
- Otimize a renderização com **culling de distância** e reaproveitamento de recursos gráficos para manter fluidez e desempenho estável no Android.
- Serviços externos (como Firebase/Google Auth) devem funcionar de forma segura tanto configurados quanto em modo offline/sem `google-services.json`, sem quebrar a compilação ou fechar o aplicativo.

## 2. Física, Articulações e Movimento Realista
- Veículos, pilotos, personagens e NPCs devem possuir física e articulações realistas, **nunca** blocos rígidos.
- Carros devem reagir com suspensão dinâmica, transferência de peso (mergulho ao frear, empinada ao acelerar), inclinação lateral em curvas e amortecimento em impactos.
- Pilotos, personagens e animais/NPCs devem exibir movimentos articulados coerentes ao acelerar, frear, abaixar, levantar, esterçar e colidir.

## 3. Cenários Vivos e Horizonte Fechado
- Pistas, cidades e ambientes devem ter escala ampla, profundidade atmosférica e elementos interativos.
- O horizonte deve estar sempre fechado por barreiras orgânicas e coerentes (montanhas, rochas, florestas densas, guard-rails, edifícios ou litoral) — **nunca** terminando no vazio.

## 4. Responsividade Total (UI/UX Mobile)
- Toda a interface (HUD, velocímetro, avisos, menus e controles virtuais) e a câmera devem utilizar medidas proporcionais (`dp`, `sp`, porcentagens e `weight`/`BoxWithConstraints`), evitando dimensões fixas que causem cortes.
- Respeite sempre os `WindowInsets` (`safeDrawingPadding`, `statusBarsPadding`, entalhes de câmera e barras do sistema) para funcionar perfeitamente em qualquer proporção de tela Android (celulares compactos, ultrawide, dobráveis e tablets).
- Controles interativos devem manter área mínima de toque acessível de `48.dp x 48.dp`.

## 5. Versionamento Semântico Automático (`X.Y.Z`)
- A cada atualização, incremente obrigatoriamente:
  - `versionName` no `app/build.gradle.kts`;
  - `versionCode` em `+1` no `app/build.gradle.kts`;
  - A versão exibida na tela inicial (`APP_VERSION_LABEL` em `app/src/main/java/com/example/ui/menus/BootScreensOverlay.kt`).
- Critério de incremento:
  - **`0.0.X`** (Patch): correção de bugs, ajustes técnicos e estabilidade.
  - **`0.X.0`** (Minor): novidades, novos conteúdos, modos ou melhorias relevantes.
  - **`X.0.0`** (Major): grandes expansões ou reformulações completas.

---

**Versão atual:** `0.4.0` (`versionCode = 19`, rótulo na tela inicial: `BETA 0.4.0`).
