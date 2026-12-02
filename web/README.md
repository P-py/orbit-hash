# web

Interface do OrbitHash: React + TypeScript + Vite + Mantine, com o universo desenhado em Canvas 2D. É compilada no estágio `web` do Dockerfile e servida pelos gateways.

```bash
npm ci              # uma vez, ou quando o package-lock.json mudar
npm run dev         # http://localhost:5173, repassa /api e /ws ao gateway (padrão localhost:8080)
npm run check       # tipos, lint e testes com cobertura (mínimo de 75% das linhas em src/lib)
npm run build       # gera dist/
```

`ORBITHASH_GATEWAY=localhost:8081 npm run dev` usa o segundo gateway. Requer Node.js 24.

## Organização

| Pasta | Conteúdo |
|-------|----------|
| `src/lib/` | Lógica pura e testada (câmera, interpolação, órbitas, estilingue, feed, grade, filtros), sem React nem DOM |
| `src/components/` | Componentes React |
| `src/canvas/` | Desenho do universo no Canvas 2D |
| `src/state/` | Estado da interface (Zustand) e estado vivo dos quadros, fora do React |
| `src/services/` | Conexão WebSocket, sessão (despacho das mensagens do gateway) e chamadas REST de injeção de falhas |
| `src/contract/` | Tipos das mensagens WebSocket e REST |
| `src/test/` | Dados de apoio dos testes |

O comportamento da interface está descrito em [docs/interface-web.md](../docs/interface-web.md).
