import { Component, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import QRCode from 'qrcode';
import { Charge, PixService } from './pix.service';

@Component({
  selector: 'app-root',
  imports: [FormsModule],
  template: `
    <main>
      <h1>PIX Checkout</h1>
      <p class="sub">Cobranças PIX simuladas com payload BR Code — sem integração bancária real.</p>

      <section class="card">
        <h2>Nova cobrança</h2>
        <form (ngSubmit)="create()">
          <label for="pixKey">Chave PIX do recebedor</label>
          <input id="pixKey" name="pixKey" [(ngModel)]="form.pixKey" required
                 placeholder="email, telefone, CPF ou chave aleatória" />
          <label for="receiverName">Nome do recebedor</label>
          <input id="receiverName" name="receiverName" [(ngModel)]="form.receiverName" required />
          <label for="receiverCity">Cidade</label>
          <input id="receiverCity" name="receiverCity" [(ngModel)]="form.receiverCity" required />
          <label for="description">Descrição (opcional)</label>
          <input id="description" name="description" [(ngModel)]="form.description" />
          <label for="amount">Valor (R$)</label>
          <input id="amount" name="amount" type="number" min="0.01" step="0.01"
                 [(ngModel)]="form.amount" required />
          <button type="submit" [disabled]="loading()">
            {{ loading() ? 'Gerando…' : 'Gerar cobrança' }}
          </button>
          @if (error()) { <p class="error">{{ error() }}</p> }
        </form>
      </section>

      @if (current(); as charge) {
        <section class="card qr">
          <h2>{{ formatBrl(charge.amountCents) }} — {{ charge.status === 'PAID' ? 'Pago ✅' : 'Aguardando pagamento' }}</h2>
          @if (qrDataUrl()) { <img [src]="qrDataUrl()" alt="QR Code PIX" /> }
          <p class="payload">{{ charge.payload }}</p>
          <button class="secondary" (click)="copyPayload(charge)">
            {{ copied() ? 'Copiado!' : 'Copiar código PIX' }}
          </button>
          @if (charge.status === 'PENDING') {
            <button (click)="simulate(charge)">Simular pagamento</button>
          }
        </section>
      }

      <section class="card">
        <h2>Cobranças</h2>
        @if (charges().length === 0) {
          <p>Nenhuma cobrança ainda.</p>
        } @else {
          <table>
            <thead>
              <tr><th>Valor</th><th>Descrição</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              @for (charge of charges(); track charge.id) {
                <tr>
                  <td>{{ formatBrl(charge.amountCents) }}</td>
                  <td>{{ charge.description || '—' }}</td>
                  <td>
                    <span class="badge" [class.paid]="charge.status === 'PAID'"
                          [class.pending]="charge.status === 'PENDING'">
                      {{ charge.status === 'PAID' ? 'PAGO' : 'PENDENTE' }}
                    </span>
                  </td>
                  <td class="row-actions">
                    <button class="secondary" (click)="show(charge)">Ver QR</button>
                    @if (charge.status === 'PENDING') {
                      <button (click)="simulate(charge)">Simular pagamento</button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </section>
    </main>
  `,
})
export class App implements OnInit, OnDestroy {
  private readonly pix = inject(PixService);
  private poller?: ReturnType<typeof setInterval>;

  form = {
    pixKey: 'arthur@example.com',
    receiverName: 'Arthur Henrique',
    receiverCity: 'São Luís',
    description: '',
    amount: 25.0,
  };

  charges = signal<Charge[]>([]);
  current = signal<Charge | null>(null);
  qrDataUrl = signal<string>('');
  loading = signal(false);
  copied = signal(false);
  error = signal('');

  ngOnInit(): void {
    this.refresh();
    // Polling simples: reflete confirmações de pagamento sem recarregar a página.
    this.poller = setInterval(() => this.refresh(), 5000);
  }

  ngOnDestroy(): void {
    clearInterval(this.poller);
  }

  create(): void {
    this.loading.set(true);
    this.error.set('');
    this.pix.createCharge({
      pixKey: this.form.pixKey,
      receiverName: this.form.receiverName,
      receiverCity: this.form.receiverCity,
      description: this.form.description || undefined,
      amountCents: Math.round(this.form.amount * 100),
    }).subscribe({
      next: (charge) => {
        this.loading.set(false);
        this.show(charge);
        this.refresh();
      },
      error: () => {
        this.loading.set(false);
        this.error.set('Não foi possível gerar a cobrança. O backend está rodando em localhost:8080?');
      },
    });
  }

  show(charge: Charge): void {
    this.current.set(charge);
    this.copied.set(false);
    QRCode.toDataURL(charge.payload, { width: 480, margin: 1 })
      .then((url) => this.qrDataUrl.set(url))
      .catch(() => this.qrDataUrl.set(''));
  }

  copyPayload(charge: Charge): void {
    navigator.clipboard.writeText(charge.payload).then(() => this.copied.set(true));
  }

  simulate(charge: Charge): void {
    this.pix.simulatePayment(charge).subscribe({
      next: (updated) => {
        if (this.current()?.id === updated.id) this.current.set(updated);
        this.refresh();
      },
      error: () => this.error.set('Falha ao simular pagamento.'),
    });
  }

  private refresh(): void {
    this.pix.listCharges().subscribe({
      next: (list) => {
        this.charges.set(list);
        const current = this.current();
        if (current) {
          const fresh = list.find((c) => c.id === current.id);
          if (fresh && fresh.status !== current.status) this.current.set(fresh);
        }
      },
      error: () => undefined, // backend fora do ar: mantém a tela como está
    });
  }

  formatBrl(amountCents: number): string {
    return (amountCents / 100).toLocaleString('pt-BR', {
      style: 'currency',
      currency: 'BRL',
    });
  }
}
