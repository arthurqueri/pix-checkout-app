# PIX Checkout App

**PT** — Checkout PIX full-stack: cria cobranças, gera o payload BR Code ("copia e cola") com CRC16, exibe QR Code no Angular e confirma pagamento via webhook idempotente. **PIX simulado** — sem integração bancária/PSP real; a confirmação é disparada por um endpoint de simulação.
**EN** — Full-stack PIX checkout: creates charges, generates the BR Code ("copy and paste") payload with CRC16, renders the QR Code in Angular and confirms payment through an idempotent webhook. **Simulated PIX** — no real bank/PSP integration; confirmation is triggered by a simulation endpoint.

Java 21 · Spring Boot 3 · PostgreSQL · Flyway · Angular · TypeScript · JUnit/MockMvc

## Como rodar · How to run

```bash
docker compose up -d                 # PostgreSQL :5432
cd backend && mvn spring-boot:run    # API :8080 — Swagger: /swagger-ui.html
cd frontend && npm install && npm start   # Angular :4200
```

Testes do backend (H2, sem Docker) / Backend tests: `cd backend && mvn test`

## API

| Método | Rota | PT | EN |
|---|---|---|---|
| `POST` | `/api/charges` | Cria cobrança e gera payload BR Code | Create charge, generate BR Code payload |
| `GET` | `/api/charges/{id}` | Consulta cobrança | Get charge |
| `GET` | `/api/charges` | Lista cobranças (recentes primeiro) | List charges (newest first) |
| `POST` | `/api/webhooks/pix` | Webhook simulado: confirma pagamento pelo `txid` | Simulated webhook: confirm payment by `txid` |

Valores em centavos / Amounts in cents: `amountCents`.

## Decisões técnicas · Technical decisions

- **BR Code/EMV gerado na mão** seguindo o manual do Banco Central: campos TLV, GUI `BR.GOV.BCB.PIX`, moeda 986, nome/cidade normalizados (sem acento, maiúsculas, truncados) e **CRC16-CCITT** — testado com implementação independente no teste de integração. / Hand-built BR Code/EMV per the Central Bank manual, with CRC16 verified by an independent implementation in tests.
- **Webhook idempotente:** PSPs reenviam confirmações; repetir o webhook da mesma cobrança devolve o estado atual sem duplicar. / Idempotent webhook: replays return current state without duplicating.
- **Dinheiro em centavos** (`long`), nunca ponto flutuante. Erros em Problem Details (RFC 9457): `404` cobrança inexistente, `400` validação. / Money in cents; RFC 9457 errors.
- **Angular standalone + signals**, polling de 5s para refletir confirmação sem reload, QR Code renderizado no cliente a partir do payload. / Standalone Angular with signals and 5s polling; QR rendered client-side from the payload.

## Roadmap

- [x] Cobrança + BR Code/CRC16 + QR Code / Charges + BR Code/CRC16 + QR Code
- [x] Webhook idempotente (simulado) / Idempotent webhook (simulated)
- [ ] Integração com PSP real (cobrança dinâmica, mTLS, assinatura de webhook) / Real PSP integration
- [ ] Autenticação e expiração de cobrança / Authentication and charge expiration
- [ ] Testcontainers com PostgreSQL real / Testcontainers

Arthur Henrique — [LinkedIn](https://www.linkedin.com/in/arthur-henrique-lopes/) · [arthurhenrique.tech](https://arthurhenrique.tech/)
